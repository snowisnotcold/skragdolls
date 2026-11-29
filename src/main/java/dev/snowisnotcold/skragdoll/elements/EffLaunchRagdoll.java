package dev.snowisnotcold.skragdoll.elements;

import ch.njol.skript.Skript;
import ch.njol.skript.lang.Effect;
import ch.njol.skript.lang.Expression;
import ch.njol.skript.lang.SkriptParser.ParseResult;
import ch.njol.util.Kleenean;
import dev.snowisnotcold.skragdoll.RagdollKiller;
import org.bukkit.event.Event;
import org.bukkit.util.Vector;

public class EffLaunchRagdoll extends Effect {

    static {
        Skript.registerEffect(EffLaunchRagdoll.class, "launch ragdoll %object% with velocity %vector%");
    }

    private Expression<Object> target;
    private Expression<Vector> velocity;

    @Override
    public boolean init(Expression<?>[] exprs, int matchedPattern, Kleenean isDelayed, ParseResult parseResult) {
        target = (Expression<Object>) exprs[0];
        velocity = (Expression<Vector>) exprs[1];
        return true;
    }

    @Override
    protected void execute(Event event) {
        Object handle = target.getSingle(event);
        Vector v = velocity.getSingle(event);
        if (handle == null || v == null) {
            return;
        }
        RagdollKiller.launch(handle, v.getX(), v.getY(), v.getZ());
    }

    @Override
    public String toString(Event event, boolean debug) {
        return "launch ragdoll " + target.toString(event, debug) + " with velocity " + velocity.toString(event, debug);
    }
}
