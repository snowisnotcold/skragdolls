package dev.snowisnotcold.skragdoll;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerTextures;

import java.io.File;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Renders a non-head ragdoll body part, in priority order:
 * 1. the generated resource pack's custom model, for a player whose name is in packed.txt (see
 *    ResourcePack) - the real skin, mapped face-correct onto the limb's box;
 * 2. the block nearest to the owner's skin color for that region (see SkinColors), for anyone
 *    not yet in the pack.
 */
public final class SkinModels {

    /** fallbackDisplay is non-null only when display is a packed custom model with a block backup. */
    record Spawned(Display display, Display fallbackDisplay, boolean skinStyle) {
    }

    private static final String[] SUFFIX = {"torso", null, "arm_l", "arm_r", "leg_l", "leg_r"};
    private static Set<String> packed;
    private static long packedStamp = -1;

    private SkinModels() {
    }

    private static synchronized Set<String> packed() {
        try {
            File file = new File(JavaPlugin.getPlugin(SkRagdollPlugin.class).getDataFolder(), "packed.txt");
            long stamp = file.exists() ? file.lastModified() : 0L;
            if (packed == null || stamp != packedStamp) {
                Set<String> next = new HashSet<>();
                if (file.exists()) {
                    for (String line : Files.readAllLines(file.toPath())) {
                        String name = line.trim().toLowerCase();
                        if (!name.isEmpty() && !name.startsWith("#")) {
                            next.add(name);
                        }
                    }
                }
                packed = next;
                packedStamp = stamp;
            }
        } catch (Throwable t) {
            if (packed == null) {
                packed = new HashSet<>();
            }
        }
        return packed;
    }

    static Spawned spawnPart(World world, Location location, int partIndex, String playerName, Material fallbackBlock) {
        String suffix = (partIndex >= 0 && partIndex < SUFFIX.length) ? SUFFIX[partIndex] : null;

        if (playerName != null && suffix != null && packed().contains(playerName.toLowerCase())) {
            ItemStack item = new ItemStack(Material.PAPER);
            item.setData(DataComponentTypes.ITEM_MODEL, Key.key("skragdoll", playerName.toLowerCase() + "_" + suffix));
            Display packedDisplay = world.spawn(location, ItemDisplay.class, e -> {
                e.setItemStack(item);
                e.setVisibleByDefault(false);
                Ragdoll.prepare(e, partIndex);
            });
            Display fallback = world.spawn(location, BlockDisplay.class, e -> {
                e.setBlock(fallbackBlock.createBlockData());
                e.setVisibleByDefault(false);
                Ragdoll.prepare(e, partIndex);
            });
            // Each viewer sees exactly one of the two, chosen by whether they actually have the
            // pack loaded (see PackVisibility) - never the missing-texture model a plain
            // "everyone gets the custom model" approach would show to anyone without it.
            JavaPlugin plugin = JavaPlugin.getPlugin(SkRagdollPlugin.class);
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                boolean hasPack = PackVisibility.hasPack(viewer);
                viewer.showEntity(plugin, hasPack ? packedDisplay : fallback);
                viewer.hideEntity(plugin, hasPack ? fallback : packedDisplay);
            }
            return new Spawned(packedDisplay, fallback, false);
        }

        Display d = world.spawn(location, BlockDisplay.class, e -> {
            e.setBlock(fallbackBlock.createBlockData());
            Ragdoll.prepare(e, partIndex);
        });
        return new Spawned(d, null, false);
    }

    /** A player-head item showing {@code textureUrl}, via the classic SkullMeta/PlayerTextures URL API. */
    public static ItemStack headItem(String textureUrl) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        item.editMeta(SkullMeta.class, meta -> {
            try {
                PlayerProfile p = Bukkit.createProfile(UUID.nameUUIDFromBytes(textureUrl.getBytes(StandardCharsets.UTF_8)));
                PlayerTextures t = p.getTextures();
                t.setSkin(URI.create(textureUrl).toURL());
                p.setTextures(t);
                meta.setPlayerProfile(p);
            } catch (Exception ignored) {
            }
        });
        return item;
    }
}
