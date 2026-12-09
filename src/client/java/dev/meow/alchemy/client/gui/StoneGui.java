package dev.meow.alchemy.client.gui;

import dev.meow.alchemy.MeowAlchemy;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Alchemy screens built like the Fletching Table (look "GUI V-D", tichý kámen): a dark stone frame,
 * a light stone board from BX/BY, tabs on the left, sunken sockets, a paper note on the right and the
 * vanilla inventory below. Every screen is 176 × 222 with the player inventory at y 140.
 */
public final class StoneGui {
    private StoneGui() {}

    public static final int WIDTH = 176, HEIGHT = 222, FRAME_H = 126, INVENTORY_Y = 140, INVENTORY_LABEL_Y = 130;
    public static final int BX = 7, BY = 16, BOARD_W = 162, BOARD_H = 108;
    public static final int TAB_TOP = 16, TAB_PITCH = 21, TAB_H = 20, TAB_W = 68;
    public static final int NOTE_X = 180, NOTE_Y = 18, NOTE_W = 96;

    public static final int FRAME = 0xFF47474C, FRAME_HI = 0xFF77777C, FRAME_LO = 0xFF202022, FRAME_BORDER = 0xFF0E0E0E;
    public static final int BOARD_HI = 0xFFDCDCD6, BOARD_LO = 0xFF6A6A66, BOARD_BORDER = 0xFF2E2E2E;
    public static final int SOCKET = 0xFF8A8A86, SOCKET_DARK = 0xFF45454A, SOCKET_MID = 0xFF7A7A76, SOCKET_LIGHT = 0xFFE4E4DE;
    public static final int INK = 0xFF3D3D3D, FAINT = 0xFF6E6E6A, RED = 0xFFA03030, GREEN = 0xFF2A7A2A, AMETHYST = 0xFF8E6FC8;
    public static final int TITLE = 0xFFEFECE2, TITLE_SHADOW = 0xFF1C1C1C;
    public static final int NOTE = 0xFFECE2C6, NOTE_HI = 0xFFFFF6DE, NOTE_LO = 0xFFA59E8A, NOTE_INK = 0xFF3D3324;
    public static final int BUTTON = 0xFF5A5A60, BUTTON_HI = 0xFF8A8A90, BUTTON_LO = 0xFF242428, BUTTON_INK = 0xFFF3EEE0;

    private static final Identifier FRAME_SPRITE = sprite("frame"), BOARD_SPRITE = sprite("board");
    private static final int[][] BIG_LOCK = {{2, 0, 7, 1}, {1, 1, 2, 5}, {8, 1, 2, 5}, {0, 5, 11, 8}};

    private static Identifier sprite(String name) {
        return Identifier.fromNamespaceAndPath(MeowAlchemy.MOD_ID, "container/stone/" + name);
    }

    /** Frame, board and the vanilla inventory panel with the frames of the player's slots. */
    public static void window(GuiGraphicsExtractor g, int x, int y, List<Slot> slots, int firstInventory, int inventoryEnd) {
        int top = y + FRAME_H - 2, bottom = y + HEIGHT;
        g.fill(x, top, x + WIDTH, bottom, 0xFF000000);
        g.fill(x + 1, top, x + WIDTH - 1, bottom - 1, 0xFFC6C6C6);
        g.fill(x + 1, top, x + 3, bottom - 1, 0xFFFFFFFF);
        g.fill(x + WIDTH - 3, top, x + WIDTH - 1, bottom - 1, 0xFF555555);
        g.fill(x + 3, bottom - 3, x + WIDTH - 1, bottom - 1, 0xFF555555);
        for (int i = firstInventory; i < inventoryEnd; i++) {
            var slot = slots.get(i);
            int left = x + slot.x - 1, slotTop = y + slot.y - 1;
            g.fill(left, slotTop, left + 18, slotTop + 18, 0xFF8B8B8B);
            g.fill(left, slotTop, left + 17, slotTop + 1, 0xFF373737);
            g.fill(left, slotTop, left + 1, slotTop + 17, 0xFF373737);
            g.fill(left + 1, slotTop + 17, left + 18, slotTop + 18, 0xFFFFFFFF);
            g.fill(left + 17, slotTop + 1, left + 18, slotTop + 18, 0xFFFFFFFF);
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, FRAME_SPRITE, x, y, WIDTH, FRAME_H);
        g.outline(x, y, WIDTH, FRAME_H, FRAME_BORDER);
        g.fill(x + 1, y + 1, x + WIDTH - 1, y + 2, FRAME_HI);
        g.fill(x + 1, y + 1, x + 2, y + FRAME_H - 1, FRAME_HI);
        g.fill(x + WIDTH - 2, y + 2, x + WIDTH - 1, y + FRAME_H - 1, FRAME_LO);
        g.outline(x + BX - 1, y + BY - 1, BOARD_W + 2, BOARD_H + 2, BOARD_BORDER);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, BOARD_SPRITE, x + BX, y + BY, BOARD_W, BOARD_H);
        g.fill(x + BX, y + BY, x + BX + BOARD_W, y + BY + 1, BOARD_LO);
        g.fill(x + BX, y + BY, x + BX + 1, y + BY + BOARD_H, BOARD_LO);
        g.fill(x + BX, y + BY + BOARD_H - 1, x + BX + BOARD_W, y + BY + BOARD_H, BOARD_HI);
        g.fill(x + BX + BOARD_W - 1, y + BY + 1, x + BX + BOARD_W, y + BY + BOARD_H, BOARD_HI);
    }

    /** The heading in the frame: light with a shadow. */
    public static void title(GuiGraphicsExtractor g, Font font, Component text) {
        g.text(font, text, 9, 6, TITLE_SHADOW, false);
        g.text(font, text, 8, 5, TITLE, false);
    }

    /** Where a tab sits: the open one sticks out by 2 px. Narrow screens show icons only. */
    public static int tabWidth(int leftPos) { return leftPos >= TAB_W + 2 ? TAB_W : 22; }

    public static int tabX(int leftPos, boolean open) { return leftPos - tabWidth(leftPos) - (open ? 2 : 0); }

    public static int tabY(int topPos, int index) { return topPos + TAB_TOP + index * TAB_PITCH; }

    public static boolean overTab(int leftPos, int topPos, int index, double mx, double my) {
        return inside(mx, my, leftPos - tabWidth(leftPos) - 2, tabY(topPos, index), tabWidth(leftPos) + 2, TAB_H);
    }

    /** A stone tab with an item icon and its name; a locked one is dimmed and shows the plan that opens it. */
    public static void tab(GuiGraphicsExtractor g, Font font, int leftPos, int topPos, int index, ItemStack icon, Component name,
                           boolean open, boolean hover, ItemStack lockedBy) {
        int w = tabWidth(leftPos) + (open ? 3 : 0), x = tabX(leftPos, open), y = tabY(topPos, index);
        boolean locked = !lockedBy.isEmpty();
        g.fill(x, y, x + w, y + TAB_H, FRAME_BORDER);
        g.fill(x + 1, y + 1, x + w, y + TAB_H - 1, open ? 0xFF55555A : FRAME);
        g.fill(x + 1, y + 1, x + w, y + 2, FRAME_HI);
        g.fill(x + 1, y + 1, x + 2, y + TAB_H - 1, FRAME_HI);
        if (!open) g.fill(x + 1, y + TAB_H - 2, x + w, y + TAB_H - 1, FRAME_LO);
        if (hover && !open) g.fill(x + 2, y + 2, x + w, y + TAB_H - 2, 0x20FFFFFF);
        g.fakeItem(icon, x + 4, y + 2);
        if (locked) g.fill(x + 4, y + 2, x + 20, y + 18, 0xA0303034);
        if (w > 30) {
            int room = w - 25 - (locked ? 11 : 0);
            float scale = Math.min(1f, room / (float) Math.max(1, font.width(name)));
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x + 22, y + 6 + (1 - scale) * 4);
            pose.scale(scale);
            g.text(font, name, 1, 1, TITLE_SHADOW, false);
            g.text(font, name, 0, 0, open ? 0xFFFFFFFF : locked ? 0xFF8A8A8E : 0xFFD8D6CE, false);
            pose.popMatrix();
        }
        if (locked) scaledItem(g, lockedBy, x + w - 12, y + TAB_H - 12, 9 / 16f);
    }

    /** A sunken socket around an item position (the slot's x, y): dark top and left, light bottom and right. */
    public static void socket(GuiGraphicsExtractor g, int x, int y, boolean need) {
        socket(g, x - 1, y - 1, 18, need);
    }

    /** A sunken socket by its own corner and size. */
    public static void socket(GuiGraphicsExtractor g, int x, int y, int size, boolean need) {
        g.fill(x, y, x + size, y + size, need ? 0xFF9A4A3A : SOCKET);
        g.fill(x, y, x + size, y + 2, need ? 0xFF8A3A2C : SOCKET_MID);
        g.fill(x, y, x + 2, y + size, need ? 0xFF8A3A2C : SOCKET_MID);
        g.fill(x, y, x + size, y + 1, SOCKET_DARK);
        g.fill(x, y, x + 1, y + size, SOCKET_DARK);
        g.fill(x, y + size - 1, x + size, y + size, SOCKET_LIGHT);
        g.fill(x + size - 1, y + 1, x + size, y + size, SOCKET_LIGHT);
        if (need) g.outline(x - 1, y - 1, size + 2, size + 2, 0xFFE8402E);
    }

    /** A faint picture of what belongs in an empty socket. */
    public static void ghost(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.fakeItem(stack, x, y);
        g.fill(x, y, x + 16, y + 16, 0xA8000000 | (SOCKET & 0xFFFFFF));
    }

    /** One of several pictures, changing every second. */
    public static ItemStack cycle(List<ItemStack> stacks) {
        return stacks.get((int) (System.currentTimeMillis() / 1000 % stacks.size()));
    }

    /** A thin bar in a dark groove, filled from the left (or from the bottom when it is taller than wide). */
    public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float part, int color) {
        g.fill(x, y, x + w, y + h, 0x40000000);
        part = Math.clamp(part, 0f, 1f);
        if (part <= 0) return;
        if (h > w) { int f = Math.max(1, Math.round(h * part)); g.fill(x, y + h - f, x + w, y + h, color); }
        else g.fill(x, y, x + Math.max(1, Math.round(w * part)), y + h, color);
    }

    /** The paper note right of the window. */
    public static void note(GuiGraphicsExtractor g, int x, int y, int h) {
        g.fill(x, y, x + NOTE_W, y + h, NOTE);
        g.fill(x, y, x + NOTE_W, y + 1, NOTE_HI);
        g.fill(x, y, x + 1, y + h, NOTE_HI);
        g.fill(x, y + h - 1, x + NOTE_W, y + h, NOTE_LO);
        g.fill(x + NOTE_W - 1, y + 1, x + NOTE_W, y + h, NOTE_LO);
    }

    /** A stone button; an "on" button is amethyst. */
    public static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component label,
                              boolean on, boolean hover, boolean enabled) {
        g.fill(x, y, x + w, y + h, on ? AMETHYST : !enabled ? 0xFF6E6E72 : hover ? 0xFF6C6C72 : BUTTON);
        g.fill(x, y, x + w, y + 1, on ? 0xFFC4A8F2 : BUTTON_HI);
        g.fill(x, y, x + 1, y + h, on ? 0xFFC4A8F2 : BUTTON_HI);
        g.fill(x, y + h - 1, x + w, y + h, BUTTON_LO);
        g.fill(x + w - 1, y + 1, x + w, y + h, BUTTON_LO);
        float scale = font.width(label) > w - 4 ? 0.75f : 1f;
        int width = (int) (font.width(label) * scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x + (w - width) / 2f, y + (h - 8 * scale) / 2f);
        pose.scale(scale);
        g.text(font, label, 0, 0, on ? 0xFFFFFFFF : enabled ? BUTTON_INK : 0xFFA8A8A8, false);
        pose.popMatrix();
    }

    /** The big padlock of a page that still needs its plan, 2× size. */
    public static void lock(GuiGraphicsExtractor g, int x, int y) {
        for (var r : BIG_LOCK) g.fill(x + r[0] * 2, y + r[1] * 2, x + (r[0] + r[2]) * 2, y + (r[1] + r[3]) * 2, 0xFF55555A);
        g.fill(x + 10, y + 14, x + 12, y + 20, 0xFF2A2A2E);
    }

    /** Text at 0.75 scale. */
    public static void small(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(0.75f);
        g.text(font, text, 0, 0, color, false);
        pose.popMatrix();
    }

    /** Small text wrapped to a width in screen pixels; returns the height used. */
    public static int wrapped(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int color) {
        var lines = font.split(text, (int) (width / 0.75f));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(0.75f);
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), 0, i * 9, color, false);
        pose.popMatrix();
        return Math.round(lines.size() * 9 * 0.75f);
    }

    /** Small text centred on x. */
    public static void centred(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        small(g, font, text, Math.round(x - font.width(text) * 0.375f), y, color);
    }

    /** Text cut with "…" to a width in its own (unscaled) pixels. */
    public static Component clip(Font font, Component text, int width) {
        if (font.width(text) <= width) return text;
        return Component.literal(font.plainSubstrByWidth(text.getString(), width - font.width("…")) + "…");
    }

    public static void scaledItem(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float scale) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale);
        g.fakeItem(stack, 0, 0);
        pose.popMatrix();
    }

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
