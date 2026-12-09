import java.awt.image.BufferedImage;
import java.io.File;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Builds the stone GUI sprites (look "GUI V-D", tichý kámen): a flat dark frame with a breath of
 * cobblestone and a light board with a breath of smooth stone, exactly as on the design page.
 * Run from the mod folder: java tools/GenGuiTextures.java path/to/minecraft-client.jar
 */
public class GenGuiTextures {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Give the path of the Minecraft client jar");
        var out = new File("src/client/resources/assets/meow_alchemy/textures/gui/sprites/container/stone");
        out.mkdirs();
        try (var jar = new ZipFile(args[0])) {
            write(jar, "cobblestone", 0x47474C, 0.12, 176, 126, new File(out, "frame.png"));
            write(jar, "smooth_stone", 0xBDBDB7, 0.14, 162, 108, new File(out, "board.png"));
        }
    }

    /** A flat colour with the vanilla block texture tiled over it at a low opacity. */
    static void write(ZipFile jar, String block, int flat, double alpha, int w, int h, File file) throws Exception {
        BufferedImage tex;
        try (var in = jar.getInputStream(jar.getEntry("assets/minecraft/textures/block/" + block + ".png"))) { tex = ImageIO.read(in); }
        var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int t = tex.getRGB(x % 16, y % 16), rgb = 0;
            for (int shift = 16; shift >= 0; shift -= 8) {
                double c = ((flat >> shift) & 0xFF) * (1 - alpha) + ((t >> shift) & 0xFF) * alpha;
                rgb |= (int) Math.round(c) << shift;
            }
            img.setRGB(x, y, 0xFF000000 | rgb);
        }
        ImageIO.write(img, "png", file);
        System.out.println("wrote " + file);
    }
}
