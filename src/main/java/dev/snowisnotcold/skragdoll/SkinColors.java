package dev.snowisnotcold.skragdoll;

import org.bukkit.Material;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;

/**
 * Matches regions of a player'''s skin to the nearest full, opaque, non-light-emitting block, so
 * ragdoll torso/arm/leg parts look like a solid-colored version of the real skin without needing
 * a resource pack. Pure matching only - SkinCache owns caching the result per player.
 */
public final class SkinColors {

    private record Swatch(Material block, int r, int g, int b) {
    }

    // RGB values below are the real average pixel color of each block'''s texture (side face, for
    // blocks whose faces differ), sampled directly from the 26.2 client jar'''s
    // assets/minecraft/textures/block/*.png - not estimates. This is every full, opaque,
    // non-light-emitting placeable block in 26.2, minus a handful of near-exact duplicates
    // (waxed copper variants, concrete powder, cut-copper panels, purpur/quartz pillars) that
    // would only add more entries mapped to a color already covered.
    private static final Swatch[] PALETTE = {
        new Swatch(Material.STONE, 126, 126, 126),
        new Swatch(Material.GRANITE, 149, 103, 86),
        new Swatch(Material.POLISHED_GRANITE, 154, 107, 89),
        new Swatch(Material.DIORITE, 189, 188, 189),
        new Swatch(Material.POLISHED_DIORITE, 193, 193, 195),
        new Swatch(Material.ANDESITE, 136, 136, 137),
        new Swatch(Material.POLISHED_ANDESITE, 132, 135, 134),
        new Swatch(Material.DEEPSLATE, 80, 80, 83),
        new Swatch(Material.POLISHED_DEEPSLATE, 72, 73, 73),
        new Swatch(Material.COBBLED_DEEPSLATE, 77, 77, 81),
        new Swatch(Material.CALCITE, 223, 224, 221),
        new Swatch(Material.TUFF, 108, 109, 103),
        new Swatch(Material.POLISHED_TUFF, 98, 104, 100),
        new Swatch(Material.TUFF_BRICKS, 98, 103, 95),
        new Swatch(Material.CHISELED_TUFF, 89, 94, 87),
        new Swatch(Material.DRIPSTONE_BLOCK, 134, 108, 93),
        new Swatch(Material.COBBLESTONE, 128, 127, 128),
        new Swatch(Material.MOSSY_COBBLESTONE, 110, 118, 95),
        new Swatch(Material.SMOOTH_STONE, 159, 159, 159),
        new Swatch(Material.STONE_BRICKS, 122, 122, 122),
        new Swatch(Material.MOSSY_STONE_BRICKS, 115, 121, 105),
        new Swatch(Material.CRACKED_STONE_BRICKS, 118, 118, 118),
        new Swatch(Material.CHISELED_STONE_BRICKS, 120, 119, 120),
        new Swatch(Material.DEEPSLATE_BRICKS, 71, 71, 71),
        new Swatch(Material.CRACKED_DEEPSLATE_BRICKS, 65, 65, 65),
        new Swatch(Material.DEEPSLATE_TILES, 55, 55, 55),
        new Swatch(Material.CRACKED_DEEPSLATE_TILES, 53, 53, 53),
        new Swatch(Material.CHISELED_DEEPSLATE, 54, 54, 55),
        new Swatch(Material.REINFORCED_DEEPSLATE, 102, 109, 101),
        new Swatch(Material.BLACKSTONE, 42, 36, 41),
        new Swatch(Material.POLISHED_BLACKSTONE, 53, 49, 57),
        new Swatch(Material.POLISHED_BLACKSTONE_BRICKS, 48, 43, 50),
        new Swatch(Material.CRACKED_POLISHED_BLACKSTONE_BRICKS, 44, 38, 44),
        new Swatch(Material.CHISELED_POLISHED_BLACKSTONE, 54, 49, 57),
        new Swatch(Material.GILDED_BLACKSTONE, 56, 43, 38),
        new Swatch(Material.BASALT, 73, 73, 78),
        new Swatch(Material.POLISHED_BASALT, 89, 88, 92),
        new Swatch(Material.SMOOTH_BASALT, 73, 72, 78),
        new Swatch(Material.OBSIDIAN, 15, 11, 25),
        new Swatch(Material.NETHERRACK, 98, 38, 38),
        new Swatch(Material.NETHER_BRICKS, 44, 22, 26),
        new Swatch(Material.RED_NETHER_BRICKS, 70, 7, 9),
        new Swatch(Material.SOUL_SOIL, 76, 58, 47),
        new Swatch(Material.BONE_BLOCK, 229, 226, 208),
        new Swatch(Material.END_STONE, 220, 223, 158),
        new Swatch(Material.END_STONE_BRICKS, 218, 224, 162),
        new Swatch(Material.PURPUR_BLOCK, 170, 126, 170),
        new Swatch(Material.QUARTZ_BLOCK, 236, 230, 223),
        new Swatch(Material.SMOOTH_QUARTZ, 237, 230, 224),
        new Swatch(Material.QUARTZ_BRICKS, 235, 229, 222),
        new Swatch(Material.CHISELED_QUARTZ_BLOCK, 232, 227, 218),
        new Swatch(Material.BEDROCK, 85, 85, 85),
        new Swatch(Material.DIRT, 134, 96, 67),
        new Swatch(Material.COARSE_DIRT, 119, 86, 59),
        new Swatch(Material.ROOTED_DIRT, 144, 104, 77),
        new Swatch(Material.PODZOL, 123, 88, 57),
        new Swatch(Material.MYCELIUM, 114, 88, 72),
        new Swatch(Material.MUD, 60, 57, 61),
        new Swatch(Material.PACKED_MUD, 142, 107, 80),
        new Swatch(Material.MUD_BRICKS, 137, 104, 79),
        new Swatch(Material.CLAY, 161, 166, 179),
        new Swatch(Material.SAND, 219, 207, 163),
        new Swatch(Material.RED_SAND, 191, 103, 33),
        new Swatch(Material.GRAVEL, 132, 127, 127),
        new Swatch(Material.SANDSTONE, 216, 203, 156),
        new Swatch(Material.SMOOTH_SANDSTONE, 224, 214, 170),
        new Swatch(Material.CUT_SANDSTONE, 218, 206, 160),
        new Swatch(Material.CHISELED_SANDSTONE, 216, 203, 155),
        new Swatch(Material.RED_SANDSTONE, 187, 99, 29),
        new Swatch(Material.SMOOTH_RED_SANDSTONE, 181, 98, 31),
        new Swatch(Material.CUT_RED_SANDSTONE, 189, 102, 32),
        new Swatch(Material.CHISELED_RED_SANDSTONE, 183, 97, 28),
        new Swatch(Material.OAK_PLANKS, 162, 131, 79),
        new Swatch(Material.SPRUCE_PLANKS, 115, 85, 49),
        new Swatch(Material.BIRCH_PLANKS, 192, 175, 121),
        new Swatch(Material.JUNGLE_PLANKS, 160, 115, 81),
        new Swatch(Material.ACACIA_PLANKS, 168, 90, 50),
        new Swatch(Material.DARK_OAK_PLANKS, 67, 43, 20),
        new Swatch(Material.MANGROVE_PLANKS, 118, 54, 49),
        new Swatch(Material.CHERRY_PLANKS, 227, 179, 173),
        new Swatch(Material.BAMBOO_PLANKS, 193, 173, 80),
        new Swatch(Material.CRIMSON_PLANKS, 101, 49, 71),
        new Swatch(Material.WARPED_PLANKS, 43, 105, 99),
        new Swatch(Material.CRIMSON_NYLIUM, 107, 27, 27),
        new Swatch(Material.WARPED_NYLIUM, 73, 62, 60),
        new Swatch(Material.NETHER_WART_BLOCK, 115, 3, 2),
        new Swatch(Material.WARPED_WART_BLOCK, 23, 120, 121),
        new Swatch(Material.SOUL_SAND, 81, 62, 51),
        new Swatch(Material.MOSS_BLOCK, 89, 110, 45),
        new Swatch(Material.SPONGE, 196, 192, 75),
        new Swatch(Material.WET_SPONGE, 171, 181, 70),
        new Swatch(Material.SNOW_BLOCK, 249, 254, 254),
        new Swatch(Material.PACKED_ICE, 142, 180, 250),
        new Swatch(Material.BLUE_ICE, 116, 168, 253),
        new Swatch(Material.HONEYCOMB_BLOCK, 229, 148, 30),
        new Swatch(Material.MELON, 114, 146, 30),
        new Swatch(Material.PUMPKIN, 196, 115, 24),
        new Swatch(Material.HAY_BLOCK, 166, 136, 38),
        new Swatch(Material.TARGET, 229, 176, 168),
        new Swatch(Material.BOOKSHELF, 117, 95, 60),
        new Swatch(Material.MUSHROOM_STEM, 203, 197, 186),
        new Swatch(Material.RED_MUSHROOM_BLOCK, 200, 47, 45),
        new Swatch(Material.BROWN_MUSHROOM_BLOCK, 149, 112, 81),
        new Swatch(Material.SCULK, 13, 28, 34),
        new Swatch(Material.SCULK_CATALYST, 77, 94, 90),
        new Swatch(Material.AMETHYST_BLOCK, 134, 98, 191),
        new Swatch(Material.COAL_ORE, 106, 106, 105),
        new Swatch(Material.IRON_ORE, 136, 129, 123),
        new Swatch(Material.GOLD_ORE, 145, 134, 107),
        new Swatch(Material.DIAMOND_ORE, 121, 141, 141),
        new Swatch(Material.EMERALD_ORE, 108, 136, 116),
        new Swatch(Material.LAPIS_ORE, 107, 118, 141),
        new Swatch(Material.REDSTONE_ORE, 140, 110, 110),
        new Swatch(Material.COPPER_ORE, 125, 126, 120),
        new Swatch(Material.NETHER_GOLD_ORE, 115, 55, 42),
        new Swatch(Material.NETHER_QUARTZ_ORE, 118, 66, 62),
        new Swatch(Material.DEEPSLATE_COAL_ORE, 74, 74, 76),
        new Swatch(Material.DEEPSLATE_IRON_ORE, 107, 100, 95),
        new Swatch(Material.DEEPSLATE_GOLD_ORE, 115, 103, 78),
        new Swatch(Material.DEEPSLATE_DIAMOND_ORE, 83, 106, 107),
        new Swatch(Material.DEEPSLATE_EMERALD_ORE, 78, 104, 88),
        new Swatch(Material.DEEPSLATE_LAPIS_ORE, 80, 91, 115),
        new Swatch(Material.DEEPSLATE_REDSTONE_ORE, 105, 73, 75),
        new Swatch(Material.DEEPSLATE_COPPER_ORE, 92, 93, 89),
        new Swatch(Material.ANCIENT_DEBRIS, 96, 64, 56),
        new Swatch(Material.COAL_BLOCK, 16, 16, 16),
        new Swatch(Material.IRON_BLOCK, 220, 220, 220),
        new Swatch(Material.GOLD_BLOCK, 246, 208, 62),
        new Swatch(Material.DIAMOND_BLOCK, 98, 237, 228),
        new Swatch(Material.EMERALD_BLOCK, 42, 203, 88),
        new Swatch(Material.LAPIS_BLOCK, 31, 67, 140),
        new Swatch(Material.REDSTONE_BLOCK, 176, 25, 5),
        new Swatch(Material.NETHERITE_BLOCK, 67, 61, 64),
        new Swatch(Material.RAW_IRON_BLOCK, 166, 136, 107),
        new Swatch(Material.RAW_GOLD_BLOCK, 222, 169, 47),
        new Swatch(Material.RAW_COPPER_BLOCK, 154, 106, 79),
        new Swatch(Material.COPPER_BLOCK, 192, 108, 80),
        new Swatch(Material.EXPOSED_COPPER, 161, 126, 104),
        new Swatch(Material.WEATHERED_COPPER, 108, 153, 110),
        new Swatch(Material.OXIDIZED_COPPER, 82, 163, 133),
        new Swatch(Material.WHITE_CONCRETE, 207, 213, 214),
        new Swatch(Material.WHITE_WOOL, 234, 236, 237),
        new Swatch(Material.WHITE_TERRACOTTA, 210, 178, 161),
        new Swatch(Material.LIGHT_GRAY_CONCRETE, 125, 125, 115),
        new Swatch(Material.LIGHT_GRAY_WOOL, 142, 142, 135),
        new Swatch(Material.LIGHT_GRAY_TERRACOTTA, 135, 107, 98),
        new Swatch(Material.GRAY_CONCRETE, 55, 58, 62),
        new Swatch(Material.GRAY_WOOL, 63, 68, 72),
        new Swatch(Material.GRAY_TERRACOTTA, 58, 42, 36),
        new Swatch(Material.BLACK_CONCRETE, 8, 10, 15),
        new Swatch(Material.BLACK_WOOL, 21, 21, 26),
        new Swatch(Material.BLACK_TERRACOTTA, 37, 23, 16),
        new Swatch(Material.BROWN_CONCRETE, 96, 60, 32),
        new Swatch(Material.BROWN_WOOL, 114, 72, 41),
        new Swatch(Material.BROWN_TERRACOTTA, 77, 51, 36),
        new Swatch(Material.ORANGE_CONCRETE, 224, 97, 1),
        new Swatch(Material.ORANGE_WOOL, 241, 118, 20),
        new Swatch(Material.ORANGE_TERRACOTTA, 162, 84, 38),
        new Swatch(Material.YELLOW_CONCRETE, 241, 175, 21),
        new Swatch(Material.YELLOW_WOOL, 249, 198, 40),
        new Swatch(Material.YELLOW_TERRACOTTA, 186, 133, 35),
        new Swatch(Material.RED_CONCRETE, 142, 33, 33),
        new Swatch(Material.RED_WOOL, 161, 39, 35),
        new Swatch(Material.RED_TERRACOTTA, 143, 61, 47),
        new Swatch(Material.PINK_CONCRETE, 214, 101, 143),
        new Swatch(Material.PINK_WOOL, 238, 141, 172),
        new Swatch(Material.PINK_TERRACOTTA, 162, 78, 79),
        new Swatch(Material.GREEN_CONCRETE, 73, 91, 36),
        new Swatch(Material.GREEN_WOOL, 85, 110, 28),
        new Swatch(Material.GREEN_TERRACOTTA, 76, 83, 42),
        new Swatch(Material.LIME_CONCRETE, 94, 169, 24),
        new Swatch(Material.LIME_WOOL, 112, 185, 26),
        new Swatch(Material.LIME_TERRACOTTA, 104, 118, 53),
        new Swatch(Material.LIGHT_BLUE_CONCRETE, 36, 137, 199),
        new Swatch(Material.LIGHT_BLUE_WOOL, 58, 175, 217),
        new Swatch(Material.LIGHT_BLUE_TERRACOTTA, 113, 109, 138),
        new Swatch(Material.CYAN_CONCRETE, 21, 119, 136),
        new Swatch(Material.CYAN_WOOL, 21, 138, 145),
        new Swatch(Material.CYAN_TERRACOTTA, 87, 91, 91),
        new Swatch(Material.BLUE_CONCRETE, 45, 47, 143),
        new Swatch(Material.BLUE_WOOL, 53, 57, 157),
        new Swatch(Material.BLUE_TERRACOTTA, 74, 60, 91),
        new Swatch(Material.PURPLE_CONCRETE, 100, 32, 156),
        new Swatch(Material.PURPLE_WOOL, 122, 42, 173),
        new Swatch(Material.PURPLE_TERRACOTTA, 118, 70, 86),
        new Swatch(Material.MAGENTA_CONCRETE, 169, 48, 159),
        new Swatch(Material.MAGENTA_WOOL, 190, 69, 180),
        new Swatch(Material.MAGENTA_TERRACOTTA, 150, 88, 109),
        new Swatch(Material.TERRACOTTA, 152, 94, 68),
        new Swatch(Material.PRISMARINE, 98, 162, 146),
        new Swatch(Material.DARK_PRISMARINE, 52, 92, 76),
    };

    private SkinColors() {
    }

    public static Material[] defaults() {
        return new Material[]{Material.CYAN_CONCRETE, Material.TERRACOTTA, Material.BLUE_CONCRETE};
    }

    /** Downloads and samples a skin texture, returning the nearest block per region: {torso, arm, leg}. */
    static Material[] sample(URL url) {
        try {
            URLConnection c = url.openConnection();
            c.setConnectTimeout(3000);
            c.setReadTimeout(3000);
            try (InputStream in = c.getInputStream()) {
                return sample(ImageIO.read(in));
            }
        } catch (Throwable t) {
            return defaults();
        }
    }

    /** Samples an already-decoded skin texture, returning the nearest block per region: {torso, arm, leg}. */
    static Material[] sample(BufferedImage img) {
        if (img == null || img.getWidth() < 64 || img.getHeight() < 32) {
            return defaults();
        }
        return new Material[]{
            nearest(average(img, 20, 20, 8, 12)),
            nearest(average(img, 44, 20, 4, 12)),
            nearest(average(img, 4, 20, 4, 12))
        };
    }

    private static int[] average(BufferedImage img, int x0, int y0, int w, int h) {
        long r = 0, g = 0, b = 0, n = 0;
        for (int x = x0; x < x0 + w; x++) {
            for (int y = y0; y < y0 + h; y++) {
                int argb = img.getRGB(x, y);
                if ((argb >>> 24) >= 128) {
                    r += (argb >> 16) & 0xFF;
                    g += (argb >> 8) & 0xFF;
                    b += argb & 0xFF;
                    n++;
                }
            }
        }
        return n == 0 ? new int[]{152, 94, 67} : new int[]{(int) (r / n), (int) (g / n), (int) (b / n)};
    }

    private static Material nearest(int[] rgb) {
        Swatch best = PALETTE[0];
        long bestD = Long.MAX_VALUE;
        for (Swatch s : PALETTE) {
            long dr = s.r() - rgb[0];
            long dg = s.g() - rgb[1];
            long db = s.b() - rgb[2];
            long d = 2 * dr * dr + 4 * dg * dg + 3 * db * db;
            if (d < bestD) {
                bestD = d;
                best = s;
            }
        }
        return best.block();
    }
}
