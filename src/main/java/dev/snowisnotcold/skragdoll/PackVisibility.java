package dev.snowisnotcold.skragdoll;

import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Keeps packed limbs (see SkinModels) showing their custom model only to players who actually have
 * the skragdoll resource pack loaded (Player#hasResourcePack(), Paper's own live status) and the
 * block fallback to everyone else - rather than a broken missing-texture model to anyone who
 * declined/never accepted it.
 */
public final class PackVisibility implements Listener {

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
        return p.hasResourcePack();
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent e) {
        refresh(e.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        refresh(e.getPlayer());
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
