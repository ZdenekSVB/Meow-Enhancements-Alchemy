import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.Map;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Builds the five brewing stand plan textures (look "A · Plánek"): the vanilla map sheet,
 * a dark frame and an 8x8 icon of what the plan adds.
 * Run: java tools/GenPlanTextures.java <path to minecraft.jar>
 */
public class GenPlanTextures {
    static final Map<String, String> ICONS = Map.of(
        "storage_plan", "block/barrel_side",
        "strong_plan", "item/glowstone_dust",
        "fast_plan", "item/blaze_rod",
        "mix_plan", "item/cauldron",
        "chain_plan", "item/writable_book",
        "self_drinking_plan", "item/clock_00");
    static final int FRAME = 0xFF5B4A32;

    public static void main(String[] args) throws Exception {
        var out = new File("src/client/resources/assets/meow_alchemy/textures/item");
        out.mkdirs();
        try (var jar = new ZipFile(args[0])) {
            var map = read(jar, "item/map");
            for (var entry : ICONS.entrySet()) {
                var img = copy(map);
                for (int i = 3; i <= 12; i++) {
                    img.setRGB(i, 3, FRAME); img.setRGB(i, 12, FRAME);
                    img.setRGB(3, i, FRAME); img.setRGB(12, i, FRAME);
                }
                var icon = read(jar, entry.getValue());
                for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
                    int c = average(icon, x * 2, y * 2);
                    if ((c >>> 24) >= 0x60) img.setRGB(4 + x, 4 + y, c | 0xFF000000);
                }
                ImageIO.write(img, "png", new File(out, entry.getKey() + ".png"));
            }
        }
    }

    static BufferedImage read(ZipFile jar, String path) throws Exception {
        try (InputStream in = jar.getInputStream(jar.getEntry("assets/minecraft/textures/" + path + ".png"))) {
            return copy(ImageIO.read(in));
        }
    }

    static BufferedImage copy(BufferedImage src) {
        var img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) img.setRGB(x, y, src.getRGB(x, y));
        return img;
    }

    /** Average of a 2x2 block, weighted by alpha so transparent pixels do not darken the colour. */
    static int average(BufferedImage img, int x0, int y0) {
        int a = 0, r = 0, g = 0, b = 0;
        for (int y = y0; y < y0 + 2; y++) for (int x = x0; x < x0 + 2; x++) {
            int c = img.getRGB(x, y), alpha = c >>> 24;
            a += alpha; r += ((c >> 16) & 0xFF) * alpha; g += ((c >> 8) & 0xFF) * alpha; b += (c & 0xFF) * alpha;
        }
        if (a == 0) return 0;
        return ((a / 4) << 24) | ((r / a) << 16) | ((g / a) << 8) | (b / a);
    }
}
