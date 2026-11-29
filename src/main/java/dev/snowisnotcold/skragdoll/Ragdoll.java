package dev.snowisnotcold.skragdoll;

import com.jme3.bullet.PhysicsSpace;
import com.jme3.bullet.collision.shapes.BoxCollisionShape;
import com.jme3.bullet.joints.ConeJoint;
import com.jme3.bullet.objects.PhysicsRigidBody;
import com.jme3.math.Matrix3f;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A six-box, cone-jointed ragdoll (torso, head, two arms, two legs). The head renders the
 * owner's real skin on a player-head item display; every other part renders a MineSkin-fabricated
 * head texture of that limb's skin region the same way (see SkinCache/SkinFaces), falling back to
 * the block nearest to the owner's skin color until that texture exists, unless a resource-pack
 * model for that part is packed (see SkinModels) - no resource pack required either way.
 */
public final class Ragdoll {

    private static final int HEAD = 1;

    // cx, cy, sx, sy, sz - box half span per axis, centered at local (cx, cy, 0) above the feet.
    private static final float[][] PARTS = {
        {0.0f, 1.125f, 0.5f, 0.75f, 0.25f},
        {0.0f, 1.75f, 0.5f, 0.5f, 0.5f},
        {0.38f, 1.125f, 0.25f, 0.75f, 0.25f},
        {-0.38f, 1.125f, 0.25f, 0.75f, 0.25f},
        {0.125f, 0.375f, 0.24f, 0.75f, 0.24f},
        {-0.125f, 0.375f, 0.24f, 0.75f, 0.24f},
    };

    // childIndex, pivotX, pivotY, frameSign, swing1, swing2, twist - every joint connects to the
    // torso (index 0). The swing/twist limits (kept tight vs. anatomical max, so the ragdoll
    // settles into a body-like pose rather than flailing) are configurable - see load() below.
    private static float[][] JOINTS = {
        {1, 0.0f, 1.5f, 1, 0.5f, 0.35f, 0.4f},
        {2, 0.38f, 1.5f, 0, 1.1f, 0.7f, 0.4f},
        {3, -0.38f, 1.5f, 0, 1.1f, 0.7f, 0.4f},
        {4, 0.125f, 0.75f, 0, 0.7f, 0.4f, 0.2f},
        {5, -0.125f, 0.75f, 0, 0.7f, 0.4f, 0.2f},
    };

    // Entity-level stretch applied to a player-head item display, per part (head or limb texture).
    // shortcut: the player-head special model does not render correctly under a NON-uniform
    // Transformation scale (confirmed: it degrades to a flat card) - every axis here must stay
    // equal, so each part renders as a uniform cube sized off the average of its PARTS box
    // dimensions (times the 1.5 scale-units-per-block ratio empirically confirmed on the head)
    // rather than the precise rectangular box. Upgrade path: stack multiple smaller (closer to
    // cubic) segments per limb instead of one stretched one, if more accurate proportions matter.
    private static final float[][] SCALE = {
        {1.5f, 1.5f, 1.5f},
        {1.5f, 1.5f, 1.5f},
        {1.25f, 1.25f, 1.25f},
        {1.25f, 1.25f, 1.25f},
        {1.23f, 1.23f, 1.23f},
        {1.23f, 1.23f, 1.23f},
    };

    // Which of the 3 matched blocks (torso, arm, leg) each part index uses.
    private static final int[] PART_BLOCK = {0, 0, 1, 1, 2, 2};

    // Visual-only bump for the block/packed-model path (PARTS stays tight for stable physics).
    // Configurable - see load() below.
    private static float BLOCK_VISUAL_SCALE = 1.15f;

    // The head item display has zero translation (unlike every other part, which recenters
    // itself), so it renders anchored at the model's own pivot rather than centered on the
    // physics box - at SCALE 1.5 that pivot sits visibly above the neck. Pull it back down.
    // Configurable - see load() below.
    private static float HEAD_Y_OFFSET = -0.25f;

    /** Reloads the tunable constants above from config.yml - call once at plugin startup. */
    public static void load(ConfigurationSection cfg) {
        if (cfg == null) {
            return;
        }
        BLOCK_VISUAL_SCALE = (float) cfg.getDouble("limb-visual-scale", BLOCK_VISUAL_SCALE);
        HEAD_Y_OFFSET = (float) cfg.getDouble("head-y-offset", HEAD_Y_OFFSET);
        float[] head = limits(cfg, "head", JOINTS[0][4], JOINTS[0][5], JOINTS[0][6]);
        float[] arm = limits(cfg, "arm", JOINTS[1][4], JOINTS[1][5], JOINTS[1][6]);
        float[] leg = limits(cfg, "leg", JOINTS[3][4], JOINTS[3][5], JOINTS[3][6]);
        JOINTS = new float[][]{
            {1, 0.0f, 1.5f, 1, head[0], head[1], head[2]},
            {2, 0.38f, 1.5f, 0, arm[0], arm[1], arm[2]},
            {3, -0.38f, 1.5f, 0, arm[0], arm[1], arm[2]},
            {4, 0.125f, 0.75f, 0, leg[0], leg[1], leg[2]},
            {5, -0.125f, 0.75f, 0, leg[0], leg[1], leg[2]},
        };
    }

    private static float[] limits(ConfigurationSection cfg, String joint,
                                   float swing1, float swing2, float twist) {
        ConfigurationSection s = cfg.getConfigurationSection("joints." + joint);
        if (s == null) {
            return new float[]{swing1, swing2, twist};
        }
        return new float[]{
            (float) s.getDouble("swing1", swing1),
            (float) s.getDouble("swing2", swing2),
            (float) s.getDouble("twist", twist)
        };
    }

    private static final float DENSITY = 2.8f;
    private static final int GROUND_RADIUS = 4;
    private static final int GROUND_DOWN = 4;
    private static final int GROUND_UP = 3;
    private static final Matrix3f DOWN = new Quaternion().fromAngleNormalAxis((float) (-Math.PI / 2), Vector3f.UNIT_Z).toRotationMatrix();
    private static final Matrix3f UP = new Quaternion().fromAngleNormalAxis((float) (Math.PI / 2), Vector3f.UNIT_Z).toRotationMatrix();

    final PhysicsSpace space;
    final World world;
    final long spawnTick;
    long lifeTicks = 2400; // 2 minutes at 20 tps

    final PhysicsRigidBody[] bodies = new PhysicsRigidBody[6];
    final Display[] displays = new Display[6];
    // Non-null only for a packed limb's block backup - see PackVisibility/SkinModels.
    final Display[] fallbackDisplays = new Display[6];
    final boolean[] skinStyle = new boolean[6];
    final List<ConeJoint> joints = new ArrayList<>();
    final List<PhysicsRigidBody> ground = new ArrayList<>();

    private Ragdoll(PhysicsSpace space, World world, long spawnTick) {
        this.space = space;
        this.world = world;
        this.spawnTick = spawnTick;
    }

    static Ragdoll spawn(PhysicsSpace space, Location feet, String skinUrl, String playerName,
                         Material[] blocks, long tick) {
        World world = feet.getWorld();
        Ragdoll r = new Ragdoll(space, world, tick);
        r.buildGround(feet);

        Quaternion q = yawQ(Math.toRadians(feet.getYaw()));
        Quaternion inv = q.inverse();
        Vector3f o = new Vector3f((float) feet.getX(), (float) feet.getY(), (float) feet.getZ());

        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Vector3f spin = new Vector3f(rnd.nextFloat(-2.5f, 2.5f), rnd.nextFloat(-1.5f, 1.5f), rnd.nextFloat(-2.5f, 2.5f));

        ItemStack headItem = skinUrl != null ? SkinModels.headItem(skinUrl) : new ItemStack(Material.PLAYER_HEAD);

        for (int i = 0; i < 6; i++) {
            float[] p = PARTS[i];
            PhysicsRigidBody b = new PhysicsRigidBody(
                new BoxCollisionShape(new Vector3f(p[2] / 2f, p[3] / 2f, p[4] / 2f)),
                p[2] * p[3] * p[4] * DENSITY
            );
            b.setPhysicsLocation(o.add(rot(q, new Vector3f(p[0], p[1], 0f))));
            b.setPhysicsRotation(q);
            b.setFriction(0.7f);
            b.setRestitution(0.05f);
            b.setDamping(0.05f, 0.15f);
            b.setCcdMotionThreshold(0.05f);
            b.setCcdSweptSphereRadius(Math.min(p[2], p[4]) * 0.4f);
            b.setAngularVelocity(new Vector3f(spin.x, spin.y, spin.z));
            space.addCollisionObject(b);
            r.bodies[i] = b;

            int partIndex = i;
            if (i == HEAD) {
                r.displays[i] = world.spawn(toLoc(world, b), ItemDisplay.class, e -> {
                    e.setItemStack(headItem.clone());
                    e.setItemDisplayTransform(ItemDisplayTransform.THIRDPERSON_RIGHTHAND);
                    prepare(e, partIndex);
                });
                r.skinStyle[i] = true;
            } else {
                SkinModels.Spawned spawned = SkinModels.spawnPart(
                    world, toLoc(world, b), partIndex, playerName, blocks[PART_BLOCK[i]]);
                r.displays[i] = spawned.display();
                r.fallbackDisplays[i] = spawned.fallbackDisplay();
                r.skinStyle[i] = spawned.skinStyle();
            }
            r.show(i);
        }

        r.bodies[0].applyImpulse(new Vector3f(spin.z, 0f, -spin.x).mult(r.bodies[0].getMass() * 0.35f), new Vector3f(0f, 0.5f, 0f));
        for (PhysicsRigidBody b : r.bodies) {
            b.activate(true);
        }

        for (float[] j : JOINTS) {
            PhysicsRigidBody a = r.bodies[0];
            PhysicsRigidBody c = r.bodies[(int) j[0]];
            Vector3f w = o.add(rot(q, new Vector3f(j[1], j[2], 0f)));
            Matrix3f fr = j[3] > 0f ? UP : DOWN;
            ConeJoint cj = new ConeJoint(
                a, c,
                rot(inv, w.subtract(a.getPhysicsLocation(null))),
                rot(inv, w.subtract(c.getPhysicsLocation(null))),
                fr, fr
            );
            cj.setLimit(j[4], j[5], j[6]);
            cj.setCollisionBetweenLinkedBodies(false);
            space.addJoint(cj);
            r.joints.add(cj);
        }

        return r;
    }

    private void buildGround(Location feet) {
        int cx = feet.getBlockX();
        int cz = feet.getBlockZ();
        int cy = feet.getBlockY();
        for (int x = cx - GROUND_RADIUS; x <= cx + GROUND_RADIUS; x++) {
            for (int z = cz - GROUND_RADIUS; z <= cz + GROUND_RADIUS; z++) {
                // Only the topmost solid block per column matters - nothing can fall past it
                // to reach whatever is buried underneath, so skip adding colliders for that.
                for (int y = cy + GROUND_UP; y >= cy - GROUND_DOWN; y--) {
                    Block block = world.getBlockAt(x, y, z);
                    if (!block.getType().isSolid()) {
                        continue;
                    }
                    PhysicsRigidBody body = new PhysicsRigidBody(new BoxCollisionShape(0.5f, 0.5f, 0.5f), 0f);
                    body.setPhysicsLocation(new Vector3f(x + 0.5f, y + 0.5f, z + 0.5f));
                    body.setFriction(0.8f);
                    space.addCollisionObject(body);
                    ground.add(body);
                    break;
                }
            }
        }
    }

    void sync() {
        GroundStreamer.stream(this);
        for (int i = 0; i < 6; i++) {
            if (bodies[i].isActive()) {
                show(i);
            }
        }
    }

    static void prepare(Display e, int partIndex) {
        e.setPersistent(false);
        e.setTeleportDuration(1);
        e.setInterpolationDuration(1);
        e.setViewRange(1.5f);
        e.setShadowRadius(partIndex == 0 ? 0.45f : 0f);
        e.addScoreboardTag("skragdoll_part");
    }

    private void show(int i) {
        PhysicsRigidBody b = bodies[i];
        Quaternion q = b.getPhysicsRotation(null);
        Display d = displays[i];
        Display fallback = fallbackDisplays[i];
        Location loc = toLoc(world, b);
        d.teleport(loc);
        if (fallback != null) {
            fallback.teleport(loc);
        }
        Quaternionf rot = new Quaternionf(q.getX(), q.getY(), q.getZ(), q.getW());
        if (skinStyle[i]) {
            // Player-head item display: the vanilla model is already centered on the entity, so
            // just stretch it per part with no extra translation. The 180-degree correction must
            // go in the RIGHT rotation slot, applied to the model before scale - baking it into
            // the left (physics) rotation instead would scale in the wrong frame and badly warp
            // any part with non-uniform SCALE values (everything except the head).
            float[] sc = SCALE[i];
            org.joml.Vector3f translate = i == HEAD
                ? new org.joml.Vector3f(0f, HEAD_Y_OFFSET, 0f).rotate(rot)
                : new org.joml.Vector3f(0f, 0f, 0f);
            d.setTransformation(new Transformation(
                translate,
                rot,
                new org.joml.Vector3f(sc[0], sc[1], sc[2]),
                new Quaternionf().rotateY((float) Math.PI)
            ));
        } else {
            // Block (or packed resource-pack model): anchored at its own corner, so recenter it on
            // the box. Scaled up slightly beyond the physics box (BLOCK_VISUAL_SCALE) since the
            // collision-tight size looked a bit small once real skin textures replaced solid blocks.
            float[] p = PARTS[i];
            float sx = p[2] * BLOCK_VISUAL_SCALE, sy = p[3] * BLOCK_VISUAL_SCALE, sz = p[4] * BLOCK_VISUAL_SCALE;
            org.joml.Vector3f half = new org.joml.Vector3f(-sx / 2f, -sy / 2f, -sz / 2f).rotate(rot);
            Transformation t = new Transformation(
                half,
                rot,
                new org.joml.Vector3f(sx, sy, sz),
                new Quaternionf()
            );
            d.setTransformation(t);
            if (fallback != null) {
                fallback.setTransformation(t);
            }
        }
        d.setInterpolationDelay(0);
        if (fallback != null) {
            fallback.setInterpolationDelay(0);
        }
    }

    boolean isValid() {
        for (Display d : displays) {
            if (!d.isValid()) {
                return false;
            }
        }
        return true;
    }

    private boolean removed;

    void remove() {
        if (removed) {
            return;
        }
        removed = true;
        for (ConeJoint j : joints) {
            space.removeJoint(j);
        }
        for (PhysicsRigidBody b : bodies) {
            space.removeCollisionObject(b);
        }
        for (PhysicsRigidBody g : ground) {
            space.removeCollisionObject(g);
        }
        for (Display d : displays) {
            if (d.isValid()) {
                d.remove();
            }
        }
        for (Display d : fallbackDisplays) {
            if (d != null && d.isValid()) {
                d.remove();
            }
        }
    }

    private static Location toLoc(World world, PhysicsRigidBody b) {
        Vector3f p = b.getPhysicsLocation(null);
        return new Location(world, p.x, p.y, p.z);
    }

    private static Quaternion yawQ(double yaw) {
        return new Quaternion().fromAngleNormalAxis((float) (-yaw), Vector3f.UNIT_Y);
    }

    private static Vector3f rot(Quaternion q, Vector3f v) {
        float x = q.getX();
        float y = q.getY();
        float z = q.getZ();
        float w = q.getW();
        float tx = 2.0f * (y * v.z - z * v.y);
        float ty = 2.0f * (z * v.x - x * v.z);
        float tz = 2.0f * (x * v.y - y * v.x);
        return new Vector3f(v.x + w * tx + y * tz - z * ty, v.y + w * ty + z * tx - x * tz, v.z + w * tz + x * ty - y * tx);
    }
}
