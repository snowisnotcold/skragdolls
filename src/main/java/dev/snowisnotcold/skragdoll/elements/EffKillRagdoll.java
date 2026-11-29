package dev.snowisnotcold.skragdoll.elements;

import ch.njol.skript.Skript;
import ch.njol.skript.lang.Effect;
import ch.njol.skript.lang.Expression;
import ch.njol.skript.lang.SkriptParser.ParseResult;
import ch.njol.util.Kleenean;
import dev.snowisnotcold.skragdoll.RagdollKiller;
import org.bukkit.event.Event;

public class EffKillRagdoll extends Effect {

    static {
        Skript.registerEffect(EffKillRagdoll.class, "(kill|despawn) ragdoll %object%");
    }

    private Expression<Object> target;

    @Override
    public boolean init(Expression<?>[] exprs, int matchedPattern, Kleenean isDelayed, ParseResult parseResult) {
        target = (Expression<Object>) exprs[0];
        return true;
    }

    @Override
    protected void execute(Event event) {
        RagdollKiller.kill(target.getSingle(event));
    }

    @Override
    public String toString(Event event, boolean debug) {
        return "kill ragdoll " + target.toString(event, debug);
    }
}
