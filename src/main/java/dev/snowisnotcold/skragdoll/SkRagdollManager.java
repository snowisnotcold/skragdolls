package dev.snowisnotcold.skragdoll;

import com.jme3.bullet.PhysicsSpace;
import com.jme3.bullet.PhysicsSpace.BroadphaseType;
import com.jme3.math.Vector3f;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Owns one physics space per world and ticks every live ragdoll. */
public final class SkRagdollManager {

    private static final int MAX_RAGDOLLS = 60;

    private final Map<UUID, PhysicsSpace> spaces = new HashMap<>();
    private final List<Ragdoll> active = new ArrayList<>();
    private long tick;

    public Ragdoll summon(Location feet, String skinUrl, String playerName, boolean persistent) {
        return summon(feet, skinUrl, playerName, persistent, SkinColors.defaults());
    }

    public Ragdoll summon(Location feet, String skinUrl, String playerName, boolean persistent, Material[] blocks) {
        if (active.size() >= MAX_RAGDOLLS) {
            active.remove(0).remove();
        }
        PhysicsSpace space = spaces.computeIfAbsent(feet.getWorld().getUID(), k -> newSpace());
        Ragdoll r = Ragdoll.spawn(space, feet, skinUrl, playerName, blocks, tick);
        if (persistent) {
            r.lifeTicks = Long.MAX_VALUE;
        }
        active.add(r);
        return r;
    }

    void tick() {
        tick++;
        for (PhysicsSpace space : spaces.values()) {
            space.update(1f / 20f);
        }
        Iterator<Ragdoll> it = active.iterator();
        while (it.hasNext()) {
            Ragdoll r = it.next();
            if (!r.isValid() || tick - r.spawnTick >= r.lifeTicks) {
                r.remove();
                it.remove();
            } else {
                r.sync();
            }
        }
    }

    /** Called when a ragdoll is deleted directly (e.g. via Skript's "delete {var}"), to stop tracking it too. */
    void forget(Ragdoll r) {
        active.remove(r);
    }

    /** Every currently spawned ragdoll - used by PackVisibility to refresh per-player limb visibility. */
    List<Ragdoll> active() {
        return Collections.unmodifiableList(active);
    }

    public void shutdown() {
        for (Ragdoll r : active) {
            r.remove();
        }
        active.clear();
    }

    private static PhysicsSpace newSpace() {
        PhysicsSpace ps = new PhysicsSpace(BroadphaseType.DBVT);
        ps.setGravity(new Vector3f(0f, -9.81f, 0f));
        ps.setAccuracy(0.00625f);
        ps.setMaxSubSteps(8);
        ps.getSolverInfo().setSplitImpulseEnabled(true);
        return ps;
    }
}
