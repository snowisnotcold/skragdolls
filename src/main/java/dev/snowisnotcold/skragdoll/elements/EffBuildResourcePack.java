package dev.snowisnotcold.skragdoll.elements;

import ch.njol.skript.Skript;
import ch.njol.skript.lang.Expression;
import ch.njol.skript.lang.SkriptParser.ParseResult;
import ch.njol.skript.util.AsyncEffect;
import ch.njol.util.Kleenean;
import dev.snowisnotcold.skragdoll.ResourcePack;
import dev.snowisnotcold.skragdoll.SkRagdollPlugin;
import dev.snowisnotcold.skragdoll.SkinCache;
import org.bukkit.event.Event;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Admin tool: resolves each name's real skin from Mojang and generates the resource pack's custom
 * limb models for it (see ResourcePack/SkinFaces), then zips the result - run once whenever the
 * roster of names changes, not from the throw path. Example:
 * {@code build skragdoll resourcepack from "{@literal @}usernames"}
 */
public class EffBuildResourcePack extends AsyncEffect {

    static {
        Skript.registerEffect(EffBuildResourcePack.class, "build skragdoll resourcepack from %string%");
    }

    private Expression<String> names;

    @Override
    public boolean init(Expression<?>[] exprs, int matchedPattern, Kleenean isDelayed, ParseResult parseResult) {
        names = (Expression<String>) exprs[0];
        return true;
    }

    @Override
    protected void execute(Event event) {
        String raw = names.getSingle(event);
        if (raw == null) {
            return;
        }
        JavaPlugin plugin = JavaPlugin.getPlugin(SkRagdollPlugin.class);
        Logger logger = plugin.getLogger();
        String[] split = raw.split(",\\s*");
        int ok = 0;
        for (String name : split) {
            name = name.trim();
            if (name.isEmpty()) {
                continue;
            }
            try {
                BufferedImage skin = SkinCache.resolveSkinImage(name);
                if (skin == null) {
                    logger.warning("Skipping " + name + ": could not resolve a real skin from Mojang");
                    continue;
                }
                ResourcePack.addPlayer(plugin, name, skin);
                ok++;
                logger.info("Packed " + name + " (" + ok + "/" + split.length + ")");
            } catch (Exception e) {
                logger.log(Level.WARNING, "Failed to pack " + name, e);
            }
        }
        try {
            File zip = ResourcePack.build(plugin);
            logger.info("Resource pack built: " + zip.getAbsolutePath() + " (" + ok + " of " + split.length + " names packed)");
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to zip resource pack", e);
        }
    }

    @Override
    public String toString(@Nullable Event event, boolean debug) {
        return "build skragdoll resourcepack from " + names.toString(event, debug);
    }
}
