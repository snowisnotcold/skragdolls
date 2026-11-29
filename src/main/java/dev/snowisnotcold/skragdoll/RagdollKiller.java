package dev.snowisnotcold.skragdoll;

import com.jme3.bullet.objects.PhysicsRigidBody;
import com.jme3.math.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/** Entry point for Skript effects that act on a stored ragdoll handle. */
public final class RagdollKiller {

    private RagdollKiller() {
    }

    public static boolean kill(Object handle) {
        if (!(handle instanceof Ragdoll ragdoll)) {
            return false;
        }
        ragdoll.remove();
        return true;
    }

    public static boolean launch(Object handle, double x, double y, double z) {
        if (!(handle instanceof Ragdoll ragdoll)) {
            return false;
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (PhysicsRigidBody b : ragdoll.bodies) {
            if (b != null) {
                b.setLinearVelocity(new Vector3f((float) x, (float) y, (float) z));
                b.setAngularVelocity(new Vector3f(rnd.nextFloat(-4f, 4f), rnd.nextFloat(-4f, 4f), rnd.nextFloat(-4f, 4f)));
                b.activate(true);
            }
        }
        return true;
    }
}
