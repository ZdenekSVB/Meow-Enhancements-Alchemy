import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Effect icons (18 × 18) for the animal potions: the potion's ingredient, from the vanilla client jar, centred.
 * Run: java tools/GenEffectIcons.java &lt;minecraft client jar&gt;
 */
public class GenEffectIcons {
    private static final Map<String, String> ICONS = Map.of(
        "growth", "bone_meal", "fertility", "wheat", "youth", "golden_dandelion", "hen_form", "feather",
        "rabbit_form", "rabbit_hide", "parrot_form", "wheat_seeds", "sex_change", "chorus_fruit");

    public static void main(String[] args) throws Exception {
        var out = new File("src/main/resources/assets/meow_alchemy/textures/mob_effect");
        out.mkdirs();
        try (var jar = new ZipFile(args[0])) {
            for (var entry : ICONS.entrySet()) {
                var path = jar.getEntry("assets/minecraft/textures/item/" + entry.getValue() + ".png");
                if (path == null) path = jar.getEntry("assets/minecraft/textures/block/" + entry.getValue() + ".png");
                var item = ImageIO.read(jar.getInputStream(path));
                var icon = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) icon.setRGB(x + 1, y + 1, item.getRGB(x, y));
                ImageIO.write(icon, "png", new File(out, entry.getKey() + ".png"));
            }
        }
        System.out.println("icons: " + ICONS.size());
    }
}
