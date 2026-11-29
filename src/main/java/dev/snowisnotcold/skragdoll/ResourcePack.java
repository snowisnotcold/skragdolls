package dev.snowisnotcold.skragdoll;

import org.bukkit.plugin.java.JavaPlugin;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Generates a resource pack (models + per-face skin textures) so limbs render the player's real
 * skin with no runtime network dependency at all - uploaded once (e.g. via Minehut's resource
 * pack panel) rather than served by the plugin itself. Reuses SkinModels' existing packed.txt
 * mechanism: once a name is written there, SkinModels already renders its custom model as-is.
 *
 * shortcut: pack_format below is a best guess for this server's Minecraft version, covered by a
 * wide supported_formats range so the client accepts it rather than erroring - if the client
 * still shows an "incompatible" warning after upload, bump pack_format to match.
 */
public final class ResourcePack {

    private static final String PACK_MCMETA = """
        {
          "pack": {
            "pack_format": 55,
            "supported_formats": {"min_inclusive": 30, "max_inclusive": 100},
            "description": "SkRagdoll generated limb skins"
          }
        }
        """;

    private ResourcePack() {
    }

    private static File root(JavaPlugin plugin) {
        return new File(plugin.getDataFolder(), "resourcepack");
    }

    /** Generates the 5 limb models (6 face textures each) for one player and marks them packed. */
    public static void addPlayer(JavaPlugin plugin, String name, BufferedImage skin) throws IOException {
        File root = root(plugin);
        String lower = name.toLowerCase();
        for (Limb limb : Limb.values()) {
            String modelId = lower + "_" + limb.suffix;
            Map<String, byte[]> faces = SkinFaces.faceCrops(skin, limb);
            for (Map.Entry<String, byte[]> face : faces.entrySet()) {
                write(new File(root, "assets/skragdoll/textures/item/" + modelId + "_" + face.getKey() + ".png"), face.getValue());
            }
            write(new File(root, "assets/skragdoll/models/item/" + modelId + ".json"), cubeModel(modelId).getBytes(StandardCharsets.UTF_8));
            write(new File(root, "assets/skragdoll/items/" + modelId + ".json"), itemDefinition(modelId).getBytes(StandardCharsets.UTF_8));
        }
        markPacked(plugin, lower);
    }

    /** Writes pack.mcmeta and zips the generated pack into skragdoll-resourcepack.zip in the plugin's data folder. */
    public static File build(JavaPlugin plugin) throws IOException {
        File root = root(plugin);
        root.mkdirs();
        write(new File(root, "pack.mcmeta"), PACK_MCMETA.getBytes(StandardCharsets.UTF_8));

        File zipFile = new File(plugin.getDataFolder(), "skragdoll-resourcepack.zip");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(zipFile))) {
            Path rootPath = root.toPath();
            try (Stream<Path> files = Files.walk(rootPath).sorted(Comparator.naturalOrder())) {
                for (Path path : (Iterable<Path>) files::iterator) {
                    if (Files.isDirectory(path)) {
                        continue;
                    }
                    String entryName = rootPath.relativize(path).toString().replace(File.separatorChar, '/');
                    zip.putNextEntry(new ZipEntry(entryName));
                    Files.copy(path, zip);
                    zip.closeEntry();
                }
            }
        }
        return zipFile;
    }

    private static void markPacked(JavaPlugin plugin, String lowerName) throws IOException {
        File file = new File(plugin.getDataFolder(), "packed.txt");
        if (file.exists() && Files.readAllLines(file.toPath()).stream().map(String::trim).anyMatch(lowerName::equalsIgnoreCase)) {
            return;
        }
        try (var writer = new java.io.FileWriter(file, true)) {
            writer.write(lowerName + System.lineSeparator());
        }
    }

    private static String cubeModel(String modelId) {
        return """
            {
              "parent": "minecraft:block/cube",
              "textures": {
                "particle": "skragdoll:item/%1$s_down",
                "up": "skragdoll:item/%1$s_up",
                "down": "skragdoll:item/%1$s_down",
                "north": "skragdoll:item/%1$s_north",
                "south": "skragdoll:item/%1$s_south",
                "east": "skragdoll:item/%1$s_east",
                "west": "skragdoll:item/%1$s_west"
              }
            }
            """.formatted(modelId);
    }

    private static String itemDefinition(String modelId) {
        return """
            {
              "model": {
                "type": "minecraft:model",
                "model": "skragdoll:item/%s"
              }
            }
            """.formatted(modelId);
    }

    private static void write(File file, byte[] content) throws IOException {
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), content);
    }
}
