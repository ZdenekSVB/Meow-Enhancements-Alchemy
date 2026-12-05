import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Builds the flask textures (look "C · hranatá se stupnicí"): flask_0..3 is the glass with the empty part above the
 * level, flask_liquid_1..3 the grey liquid that the potion colour tints. A mark on the side for each dose.
 * Run from the mod folder: java tools/GenFlaskTextures.java
 */
public class GenFlaskTextures {
    static final String[] ROWS = {
        ".....kkkkkk.....", ".....KkkkkK.....", "......rrrr......", "......giig......", "....gggiiggg....",
        "...gtiiiiiiig...", "...giiiiiiiig...", "...giiiiiiiig...", "...gtiiiiiiig...", "...giiiiiiiig...",
        "...giiiiiiiig...", "...gtiiiiiiig...", "...giiiiiiiig...", "...giiiiiiiig...", "...gggggggggg...",
        "................"};
    /** The first liquid row for 0..3 doses (3 also fills the neck). */
    static final int[] TOP = {99, 11, 8, 3};

    public static void main(String[] args) throws Exception {
        var out = new File("src/client/resources/assets/meow_alchemy/textures/item");
        out.mkdirs();
        for (int doses = 0; doses <= 3; doses++) {
            var glass = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            var liquid = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                char ch = ROWS[y].charAt(x);
                int color = switch (ch) {
                    case 'k' -> 0xFF9C6B3C;
                    case 'K' -> 0xFF6B4423;
                    case 'r' -> 0xFF9C7A4E;
                    case 'g', 't' -> 0xFF3F5A63;
                    default -> 0;
                };
                if (ch == 'i') {
                    boolean full = y >= TOP[doses];
                    if (full) liquid.setRGB(x, y, x == 11 || y == 13 ? 0xFFB4B4B4 : 0xFFE8E8E8);
                    else color = 0x8CDCF0F8;
                    if (x == 5 && (y == 6 || y == 7)) color = 0xB0FFFFFF;
                }
                glass.setRGB(x, y, color);
            }
            ImageIO.write(glass, "png", new File(out, "flask_" + doses + ".png"));
            if (doses > 0) ImageIO.write(liquid, "png", new File(out, "flask_liquid_" + doses + ".png"));
        }
    }
}
