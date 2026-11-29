package dev.snowisnotcold.skragdoll;

import com.jme3.bullet.collision.shapes.BoxCollisionShape;
import com.jme3.bullet.objects.PhysicsRigidBody;
import com.jme3.math.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/** Keeps a moving ragdoll's ground colliders following it, loading/unloading as it crosses column boundaries. */
final class GroundStreamer {

    private static final Map<Ragdoll, Map<Long, PhysicsRigidBody>> MAPS = new WeakHashMap<>();
    private static BoxCollisionShape shape;

    private GroundStreamer() {
    }

    static void stream(Ragdoll ragdoll) {
        if (shape == null) {
            shape = new BoxCollisionShape(0.5f, 0.5f, 0.5f);
        }

        boolean anyActive = false;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        float fallSpeed = 0f;
        Vector3f v = new Vector3f();

        for (PhysicsRigidBody b : ragdoll.bodies) {
            if (b == null) {
                return;
            }
            if (b.isActive()) {
                anyActive = true;
            }
            b.getPhysicsLocation(v);
            minX = Math.min(minX, v.x);
            maxX = Math.max(maxX, v.x);
            minY = Math.min(minY, v.y);
            maxY = Math.max(maxY, v.y);
            minZ = Math.min(minZ, v.z);
            maxZ = Math.max(maxZ, v.z);
            b.getLinearVelocity(v);
            fallSpeed = Math.max(fallSpeed, -v.y);
        }
        if (!anyActive) {
            return;
        }

        int downPad = 3 + (int) Math.ceil(fallSpeed * 0.2f);
        int x0 = (int) Math.floor(minX) - 2;
        int x1 = (int) Math.floor(maxX) + 2;
        int z0 = (int) Math.floor(minZ) - 2;
        int z1 = (int) Math.floor(maxZ) + 2;
        int y0 = (int) Math.floor(minY) - downPad;
        int y1 = (int) Math.floor(maxY) + 2;

        Map<Long, PhysicsRigidBody> existing = MAPS.computeIfAbsent(ragdoll, k -> new HashMap<>());
        HashSet<Long> wanted = new HashSet<>();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!ragdoll.world.isChunkLoaded(x >> 4, z >> 4)) {
                    continue;
                }
                for (int y = y0; y <= y1; y++) {
                    if (!ragdoll.world.getBlockAt(x, y, z).getType().isSolid()) {
                        continue;
                    }
                    long key = (((long) x + 33554432) & 67108863) << 38
                        | (((long) z + 33554432) & 67108863) << 12
                        | (((long) y + 2048) & 4095);
                    wanted.add(key);
                    if (!existing.containsKey(key)) {
                        PhysicsRigidBody body = new PhysicsRigidBody(shape, 0f);
                        body.setPhysicsLocation(new Vector3f(x + 0.5f, y + 0.5f, z + 0.5f));
                        body.setFriction(0.8f);
                        ragdoll.space.addCollisionObject(body);
                        existing.put(key, body);
                        ragdoll.ground.add(body);
                    }
                }
            }
        }

        Iterator<Map.Entry<Long, PhysicsRigidBody>> it = existing.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, PhysicsRigidBody> e = it.next();
            if (!wanted.contains(e.getKey())) {
                ragdoll.space.removeCollisionObject(e.getValue());
                ragdoll.ground.remove(e.getValue());
                it.remove();
            }
        }
    }
}
