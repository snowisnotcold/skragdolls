package dev.snowisnotcold.skragdoll;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Crops each of a limb's 6 skin faces (standard skin UV layout, base layer only) into its own
 * small PNG, so a custom resource-pack model can map each face of the limb's box to the matching
 * region of the real skin - no resource pack generated texture ever needs to pass through a
 * player-head's fixed UV layout, so every face can be mapped correctly and independently.
 */
final class SkinFaces {

    private record Box(int x, int y, int w, int h) {
    }

    private record Faces(Box top, Box bottom, Box right, Box front, Box left, Box back) {
    }

    // Standard "new" 64x64 skin layout, base layer only (no jacket/sleeve overlay).
    private static final Faces TORSO = new Faces(
        new Box(20, 16, 8, 4), new Box(28, 16, 8, 4),
        new Box(16, 20, 4, 12), new Box(20, 20, 8, 12), new Box(28, 20, 4, 12), new Box(32, 20, 8, 12)
    );
    // shortcut: always reads the "classic" (4px-wide) arm region, even for slim skins - at worst
    // this grabs a sliver of the adjacent transparent margin, it won't crash or look very wrong.
    private static final Faces ARM_R = new Faces(
        new Box(44, 16, 4, 4), new Box(48, 16, 4, 4),
        new Box(40, 20, 4, 12), new Box(44, 20, 4, 12), new Box(48, 20, 4, 12), new Box(52, 20, 4, 12)
    );
    private static final Faces ARM_L = new Faces(
        new Box(36, 48, 4, 4), new Box(40, 48, 4, 4),
        new Box(32, 52, 4, 12), new Box(36, 52, 4, 12), new Box(40, 52, 4, 12), new Box(44, 52, 4, 12)
    );
    private static final Faces LEG_R = new Faces(
        new Box(4, 16, 4, 4), new Box(8, 16, 4, 4),
        new Box(0, 20, 4, 12), new Box(4, 20, 4, 12), new Box(8, 20, 4, 12), new Box(12, 20, 4, 12)
    );
    private static final Faces LEG_L = new Faces(
        new Box(20, 48, 4, 4), new Box(24, 48, 4, 4),
        new Box(16, 52, 4, 12), new Box(20, 52, 4, 12), new Box(24, 52, 4, 12), new Box(28, 52, 4, 12)
    );

    private SkinFaces() {
    }

    /**
     * Crops {@code limb}'s 6 faces out of {@code skin}, keyed by Minecraft cube-model face name
     * (up/down/north/south/east/west) ready to drop straight into a "minecraft:block/cube" model's
     * textures - each value is already-encoded PNG bytes.
     */
    static Map<String, byte[]> faceCrops(BufferedImage skin, Limb limb) throws IOException {
        Faces src = switch (limb) {
            case TORSO -> TORSO;
            case ARM_R -> ARM_R;
            // Legacy 64x32 skins have no dedicated left-arm/left-leg region - reuse the right side.
            case ARM_L -> skin.getHeight() >= 64 ? ARM_L : ARM_R;
            case LEG_R -> LEG_R;
            case LEG_L -> skin.getHeight() >= 64 ? LEG_L : LEG_R;
        };

        Map<String, byte[]> out = new LinkedHashMap<>();
        out.put("up", crop(skin, src.top()));
        out.put("down", crop(skin, src.bottom()));
        out.put("east", crop(skin, src.right()));
        out.put("south", crop(skin, src.front()));
        out.put("west", crop(skin, src.left()));
        out.put("north", crop(skin, src.back()));
        return out;
    }

    private static byte[] crop(BufferedImage skin, Box src) throws IOException {
        int x1 = Math.min(src.x() + src.w(), skin.getWidth());
        int y1 = Math.min(src.y() + src.h(), skin.getHeight());
        int w = Math.max(1, x1 - src.x());
        int h = Math.max(1, y1 - src.y());
        BufferedImage cropped = skin.getSubimage(src.x(), src.y(), w, h);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(cropped, "png", bytes);
        return bytes.toByteArray();
    }
}
