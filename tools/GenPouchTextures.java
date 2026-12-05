import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Builds the potion pouch textures (look "V-A kožená brašna", tiers "A+C"): the leather bag with a
 * metal buckle and corner studs by tier, and 2 / 3 / 4 bottle necks on top. The upgraded look
 * has a red crystal buckle and a spark in the corner.
 * Run from the mod folder: java tools/GenPouchTextures.java
 */
public class GenPouchTextures {
    static final String[] BODY = {
        "................", null, null, null,
        "..oooooooooooo..", ".ohhhhhhhhhhhho.", ".ollllllllllllo.", ".ommmmmggmmmmmo.", ".odmmmgGGgmmmdo.",
        ".oooooooooooooo.", ".odmmmmmmmmmmdo.", ".odmmmmmmmmmmdo.", ".oddmmmmmmmmddo.", ".oddddddddddddo.",
        "..oooooooooooo..", "................"};
    static final Map<String, String[]> NECKS = Map.of(
        "leather", new String[]{".....cc...cc....", "....wccw.wccw...", "....wrrw.wbbw..."},
        "iron", new String[]{"...c....c....c..", "..wcw..wcw..wcw.", "..wrw..wbw..wnw."},
        "gold", new String[]{"..c..c...c..c...", ".wcwwcw.wcwwcw..", ".wrwwbw.wnwwyw.."});
    static final Map<String, int[]> METAL = Map.of(
        "leather", new int[]{0xFF8A6440, 0xFF5E4228},
        "iron", new int[]{0xFFD8D8D8, 0xFF8A8A8A},
        "gold", new int[]{0xFFF5D442, 0xFFB08A1A});
    static final Map<Character, Integer> PALETTE = Map.ofEntries(
        Map.entry('o', 0xFF3B2412), Map.entry('d', 0xFF6B4423), Map.entry('m', 0xFF8B5A2B), Map.entry('l', 0xFFA8743C),
        Map.entry('h', 0xFFC48B4A), Map.entry('w', 0xFFD6EEF3), Map.entry('c', 0xFF9C7A4E), Map.entry('r', 0xFFC42A2A),
        Map.entry('b', 0xFF3A6ED8), Map.entry('n', 0xFF4AA83A), Map.entry('y', 0xFFE0C030));

    public static void main(String[] args) throws Exception {
        var out = new File("src/client/resources/assets/meow_alchemy/textures/item");
        out.mkdirs();
        for (var tier : new String[]{"leather", "iron", "gold"}) {
            for (boolean upgraded : new boolean[]{false, true}) {
                var rows = BODY.clone();
                System.arraycopy(NECKS.get(tier), 0, rows, 1, 3);
                var img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
                int[] metal = METAL.get(tier);
                for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                    char ch = rows[y].charAt(x);
                    // Iron and gold have studs of their metal on the four corners of the bag.
                    if (!tier.equals("leather") && (y == 5 || y == 13) && (x == 1 || x == 14)) ch = 'g';
                    int color = switch (ch) {
                        case '.' -> 0;
                        case 'g' -> upgraded && y >= 7 && y <= 8 ? 0xFFD82020 : metal[0];
                        case 'G' -> upgraded ? 0xFFFF7A5A : metal[1];
                        default -> PALETTE.get(ch);
                    };
                    img.setRGB(x, y, color);
                }
                if (upgraded) {
                    img.setRGB(14, 0, 0xFFFF4040); img.setRGB(15, 0, 0xFFFFD0A0);
                    img.setRGB(14, 1, 0xFFFF4040); img.setRGB(15, 1, 0xFFFF4040);
                }
                ImageIO.write(img, "png", new File(out, tier + "_potion_pouch" + (upgraded ? "_upgraded" : "") + ".png"));
            }
        }
    }
}
