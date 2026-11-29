package dev.snowisnotcold.skragdoll.elements;

import ch.njol.skript.Skript;
import ch.njol.skript.classes.Changer.ChangeMode;
import ch.njol.skript.doc.Description;
import ch.njol.skript.doc.Examples;
import ch.njol.skript.doc.Name;
import ch.njol.skript.lang.Expression;
import ch.njol.skript.lang.SkriptParser.ParseResult;
import ch.njol.skript.util.AsyncEffect;
import ch.njol.util.Kleenean;
import dev.snowisnotcold.skragdoll.Ragdoll;
import dev.snowisnotcold.skragdoll.SkRagdollPlugin;
import dev.snowisnotcold.skragdoll.SkinCache;
import dev.snowisnotcold.skragdoll.SkinColors;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.Event;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.logging.Level;

@Name("Summon Ragdoll")
@Description({"Spawns a physics ragdoll at a location, optionally wearing a player's skin. The ragdoll can be stored in a variable and removed later with 'delete'."})
@Examples({"summon ragdoll at player's location with skin of player as {_ragdoll}", "spawn persistent ragdoll at {_loc}", "delete {_ragdoll}"})
public class EffSummonRagdoll extends AsyncEffect {

    static {
        Skript.registerEffect(EffSummonRagdoll.class,
            "(summon|spawn) [a] [persistent:persistent] ragdoll at %location% [(with|using) [the] skin of %-offlineplayer%] [as %-object%]");
    }

    private Expression<Location> location;
    @Nullable
    private Expression<OfflinePlayer> skin;
    @Nullable
    private Expression<Object> handle;
    private boolean persistent;

    @Override
    public boolean init(Expression<?>[] exprs, int matchedPattern, Kleenean isDelayed, ParseResult parseResult) {
        location = (Expression<Location>) exprs[0];
        skin = (Expression<OfflinePlayer>) exprs[1];
        handle = (Expression<Object>) exprs[2];
        persistent = parseResult.hasTag("persistent");
        if (handle != null && handle.acceptChange(ChangeMode.SET) == null) {
            Skript.error("'as " + handle + "' can't store a ragdoll - use a variable, e.g. 'as {_ragdoll}'");
            return false;
        }
        return true;
    }

    @Override
    protected void execute(Event event) {
        // AsyncEffect already runs this off the main thread, so resolving here (Mojang lookup,
        // with retries on a 429) blocks this background thread, not the server. Spawning the
        // ragdoll itself has to happen back on the main thread, since it touches the world/entities.
        Location loc = location.getSingle(event);
        if (loc == null || loc.getWorld() == null) {
            return;
        }
        OfflinePlayer who = skin != null ? skin.getSingle(event) : null;
        SkinCache.Resolved resolved = resolve(who);
        String playerName = who != null ? who.getName() : null;

        try {
            Bukkit.getScheduler().callSyncMethod(JavaPlugin.getPlugin(SkRagdollPlugin.class), () -> {
                Ragdoll ragdoll = JavaPlugin.getPlugin(SkRagdollPlugin.class).manager()
                    .summon(loc, resolved.skinUrl(), playerName, persistent, resolved.blocks());
                if (handle != null) {
                    handle.change(event, new Object[]{ragdoll}, ChangeMode.SET);
                }
                return ragdoll;
            }).get();
        } catch (Exception e) {
            Bukkit.getLogger().log(Level.WARNING, "Failed to spawn ragdoll", e);
        }
    }

    private static SkinCache.Resolved resolve(@Nullable OfflinePlayer who) {
        if (who == null) {
            return new SkinCache.Resolved(null, SkinColors.defaults());
        }
        return SkinCache.resolve(who);
    }

    @Override
    public String toString(@Nullable Event event, boolean debug) {
        return (persistent ? "summon persistent ragdoll at " : "summon ragdoll at ") + location.toString(event, debug)
            + (skin != null ? " with skin of " + skin.toString(event, debug) : "")
            + (handle != null ? " as " + handle.toString(event, debug) : "");
    }
}
