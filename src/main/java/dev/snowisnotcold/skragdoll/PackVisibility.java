package dev.snowisnotcold.skragdoll;

import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players actually have the skragdoll resource pack applied, so packed limbs (see
 * SkinModels) can show their custom model only to those players and the block fallback to
 * everyone else - rather than a broken missing-texture model to anyone who declined/never
 * accepted it. Unconfirmed players default to "no pack" (block fallback) until a
 * SUCCESSFULLY_LOADED status proves otherwise.
 *
 * shortcut: a player who already has the pack cached from a previous join only counts once this
 * server sends it again and gets a fresh status event - if the server only pushes it once per
 * client ever, a rejoin before any ragdoll spawns may show them blocks they didn't ask for.
 * Upgrade path: persist confirmed UUIDs to disk instead of resetting on quit.
 */
public final class PackVisibility implements Listener {

    private static final Set<UUID> LOADED = ConcurrentHashMap.newKeySet();

    private final JavaPlugin plugin;
    private final SkRagdollManager manager;

    private PackVisibility(JavaPlugin plugin, SkRagdollManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    static void register(JavaPlugin plugin, SkRagdollManager manager) {
        plugin.getServer().getPluginManager().registerEvents(new PackVisibility(plugin, manager), plugin);
    }

    static boolean hasPack(Player p) {
        return LOADED.contains(p.getUniqueId());
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent e) {
        if (e.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            LOADED.add(e.getPlayer().getUniqueId());
        } else {
            LOADED.remove(e.getPlayer().getUniqueId());
        }
        refresh(e.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        refresh(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        LOADED.remove(e.getPlayer().getUniqueId());
    }

    /** Re-applies this player's pack/fallback visibility across every currently spawned limb pair. */
    private void refresh(Player p) {
        boolean pack = hasPack(p);
        for (Ragdoll r : manager.active()) {
            for (int i = 0; i < r.displays.length; i++) {
                Display packed = r.displays[i];
                Display fallback = r.fallbackDisplays[i];
                if (fallback == null) {
                    continue;
                }
                if (pack) {
                    p.showEntity(plugin, packed);
                    p.hideEntity(plugin, fallback);
                } else {
                    p.hideEntity(plugin, packed);
                    p.showEntity(plugin, fallback);
                }
            }
        }
    }
}
