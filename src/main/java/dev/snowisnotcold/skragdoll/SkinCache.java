package dev.snowisnotcold.skragdoll;

import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Caches each player's real skin texture URL in the plugin's data folder (skincache.yml) - used
 * for the head (always) and the nearest-block-color fallback for limbs not yet in the generated
 * resource pack (see ResourcePack) - re-checked against Mojang at most once per server start.
 */
public final class SkinCache {

    /** Resolved skin: the head's texture URL (null = default head) and the fallback blocks. */
    public record Resolved(String skinUrl, Material[] blocks) {
    }

    private record Entry(String name, String skinUrl, String torsoBlock, String armBlock, String legBlock) {
        Material[] blocks() {
            return new Material[]{block(torsoBlock), block(armBlock), block(legBlock)};
        }

        private static Material block(String name) {
            try {
                return Material.valueOf(name);
            } catch (Exception e) {
                return Material.STONE;
            }
        }
    }

    private static final Map<UUID, Entry> CACHE = new ConcurrentHashMap<>();
    private static final Set<UUID> CHECKED_THIS_START = ConcurrentHashMap.newKeySet();
    private static File file;
    private static Logger logger;

    private SkinCache() {
    }

    static synchronized void load(JavaPlugin plugin) {
        file = new File(plugin.getDataFolder(), "skincache.yml");
        logger = plugin.getLogger();
        CACHE.clear();
        CHECKED_THIS_START.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String name = yaml.getString(key + ".name");
                String skinUrl = yaml.getString(key + ".skinUrl");
                if (name == null || skinUrl == null) {
                    continue;
                }
                CACHE.put(uuid, new Entry(name, skinUrl,
                    yaml.getString(key + ".torso"), yaml.getString(key + ".arm"), yaml.getString(key + ".leg")));
            } catch (IllegalArgumentException ignored) {
                // not a UUID key, skip
            }
        }
    }

    private static synchronized void persist() {
        if (file == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Entry> e : CACHE.entrySet()) {
            String base = e.getKey().toString();
            Entry v = e.getValue();
            yaml.set(base + ".name", v.name());
            yaml.set(base + ".skinUrl", v.skinUrl());
            yaml.set(base + ".torso", v.torsoBlock());
            yaml.set(base + ".arm", v.armBlock());
            yaml.set(base + ".leg", v.legBlock());
        }
        try {
            yaml.save(file);
        } catch (Exception ignored) {
        }
    }

    /** Resolves {@code who}'s skin, hitting Mojang at most once per server start. */
    public static Resolved resolve(OfflinePlayer who) {
        UUID uuid = who.getUniqueId();
        Entry cached = CACHE.get(uuid);
        boolean firstThisStart = CHECKED_THIS_START.add(uuid);

        if (cached == null || firstThisStart) {
            // Look up by name, not by uuid: `who` is an OfflinePlayer the server has often never
            // seen, so its uuid is a locally-synthesized offline-mode id, not the player's real
            // Mojang uuid - leaving it unset makes Paper resolve the real account by name.
            PlayerProfile profile = updateWithRetry(who.getName());
            String skinUrl = null;
            try {
                URL url = profile.getTextures().getSkin();
                skinUrl = url != null ? url.toString() : null;
            } catch (Exception ignored) {
            }
            if (skinUrl != null) {
                String torso = cached != null && skinUrl.equals(cached.skinUrl()) ? cached.torsoBlock() : null;
                String arm = cached != null && skinUrl.equals(cached.skinUrl()) ? cached.armBlock() : null;
                String leg = cached != null && skinUrl.equals(cached.skinUrl()) ? cached.legBlock() : null;
                if (torso == null) {
                    BufferedImage skin = download(skinUrl);
                    Material[] blocks = SkinColors.sample(skin);
                    torso = blocks[0].name();
                    arm = blocks[1].name();
                    leg = blocks[2].name();
                }
                cached = new Entry(profile.getName(), skinUrl, torso, arm, leg);
                CACHE.put(uuid, cached);
                persist();
            }
            // else: the live Mojang recheck failed (timeout, rate limit, ...) - keep using
            // whatever was already cached rather than losing it over a transient failure.
        }

        if (cached == null) {
            return new Resolved(null, SkinColors.defaults());
        }
        return new Resolved(cached.skinUrl(), cached.blocks());
    }

    /** Downloads {@code name}'s real skin for resource-pack generation, or null if Mojang can't be reached. */
    public static BufferedImage resolveSkinImage(String name) {
        PlayerProfile profile = updateWithRetry(name);
        try {
            URL url = profile.getTextures().getSkin();
            return url != null ? download(url.toString()) : null;
        } catch (Exception e) {
            return null;
        }
    }

    // Mojang's session API has no documented per-IP rate limit, but a shared-host IP (e.g. Minehut)
    // can still get 429'd by it; retry with backoff instead of giving up after a single attempt.
    private static final long[] MOJANG_RETRY_BACKOFF_MILLIS = {1000, 2000, 4000, 8000};

    private static PlayerProfile updateWithRetry(String name) {
        PlayerProfile profile = Bukkit.createProfile(name);
        for (int attempt = 0; attempt <= MOJANG_RETRY_BACKOFF_MILLIS.length; attempt++) {
            try {
                profile = profile.update().get(3, TimeUnit.SECONDS);
                if (profile.hasTextures()) {
                    return profile;
                }
            } catch (Exception e) {
                logger.warning("Mojang profile lookup failed for " + name
                    + " (attempt " + (attempt + 1) + "/" + (MOJANG_RETRY_BACKOFF_MILLIS.length + 1) + "): " + e);
            }
            if (attempt < MOJANG_RETRY_BACKOFF_MILLIS.length) {
                try {
                    Thread.sleep(MOJANG_RETRY_BACKOFF_MILLIS[attempt]);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return profile;
    }

    private static BufferedImage download(String skinUrl) {
        try {
            URL url = URI.create(skinUrl).toURL();
            URLConnection c = url.openConnection();
            c.setConnectTimeout(3000);
            c.setReadTimeout(3000);
            try (InputStream in = c.getInputStream()) {
                return ImageIO.read(in);
            }
        } catch (Exception e) {
            return null;
        }
    }
}
