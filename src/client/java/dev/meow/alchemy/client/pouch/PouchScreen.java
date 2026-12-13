package dev.meow.alchemy.client.pouch;

import static dev.meow.alchemy.client.gui.StoneGui.*;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meow.alchemy.client.gui.StoneGui;
import dev.meow.alchemy.pouch.PotionPouch;
import dev.meow.alchemy.pouch.PouchAutomation;
import dev.meow.alchemy.pouch.PouchMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The pouch built like the Fletching Table ("GUI V-D L-A"): tabs Bottles, Rescue, Battle and the key sets on the
 * left (locked until the Self-drinking plan), the bottles in sockets with small marks of their modes, the open
 * mode's settings beside them and what it drinks on the note. In a mode tab a click on a bottle marks it.
 */
public final class PouchScreen extends AbstractContainerScreen<PouchMenu> implements dev.meow.alchemy.client.gui.ExtraAreas, dev.meow.alchemy.client.gui.SnapPoints {
    private static final int RESCUE_COLOR = 0xFFD03030, BATTLE_COLOR = 0xFFE08020;
    private static final int[] SET_COLORS = {0xFF3A6ED8, 0xFF3AA83A, 0xFFA050D0};
    private static final int BOTTLES = -1;
    /** The settings beside the bottles, relative to the window. */
    private static final int SET_X = 84, SET_Y = 24, SET_W = 78, BUTTON_H = 12;
    private static final int NOTE_ROW = 12, NOTE_ROWS = 6;

    /** The open tab: BOTTLES or a mode (PotionPouch.RESCUE, BATTLE, FIRST_SET + n). */
    private int mode = BOTTLES;
    /** The set whose key is being captured, or -1. */
    private int capturing = -1;
    private static List<ItemStack> icons;

    public PouchScreen(PouchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        inventoryLabelY = INVENTORY_LABEL_Y;
    }

    private int tabCount() { return 3 + menu.sets(); }

    private static int tabMode(int tab) { return tab - 1; }

    private static ItemStack icon(int tab) {
        if (icons == null) icons = List.of(new ItemStack(Items.POTION), new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.IRON_SWORD),
            new ItemStack(Items.LAPIS_LAZULI), new ItemStack(Items.EMERALD), new ItemStack(Items.AMETHYST_SHARD));
        return icons.get(tab);
    }

    private static int color(int mode) {
        return mode == PotionPouch.RESCUE ? RESCUE_COLOR : mode == PotionPouch.BATTLE ? BATTLE_COLOR
            : mode >= PotionPouch.FIRST_SET ? SET_COLORS[mode - PotionPouch.FIRST_SET] : 0xFFE0B23A;
    }

    private static Component tabName(int tab) {
        return switch (tab) {
            case 0 -> Component.translatable("gui.meow_alchemy.pouch.tab.bottles");
            case 1 -> Component.translatable("gui.meow_alchemy.pouch.tab.rescue");
            case 2 -> Component.translatable("gui.meow_alchemy.pouch.tab.battle");
            default -> Component.translatable("gui.meow_alchemy.pouch.tab.set", tab - 2);
        };
    }

    private boolean locked(int tab) { return tab > 0 && !menu.upgraded(); }

    private int openTab() { return mode + 1; }

    // ---------- drawing ----------

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        title(g, font, Component.empty().append(title).append(" · ").append(tabName(openTab())));
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int mouseX = g.mouseX(), mouseY = g.mouseY();
        int x = leftPos, y = topPos;
        for (int tab = 0; tab < tabCount(); tab++) if (tab != openTab()) drawTab(g, tab, mouseX, mouseY);
        window(g, x, y, menu.slots, menu.bottleSlots(), menu.slots.size());
        drawTab(g, openTab(), mouseX, mouseY);
        if (locked(openTab())) { lockedPage(g); return; }
        for (int i = 0; i < menu.bottleSlots(); i++) {
            var slot = menu.getSlot(i);
            socket(g, x + slot.x, y + slot.y, false);
        }
        int sx = x + SET_X, sy = y + SET_Y;
        switch (mode) {
            case BOTTLES -> {
                int h = wrapped(g, font, Component.translatable("item.meow_alchemy.potion_pouch.hint", menu.bottleSlots()), sx, sy, SET_W, INK);
                wrapped(g, font, Component.translatable("item.meow_alchemy.potion_pouch.use"), sx, sy + h + 4, SET_W, FAINT);
            }
            case PotionPouch.RESCUE -> {
                small(g, font, Component.translatable("gui.meow_alchemy.pouch.threshold.label"), sx, sy, INK);
                button(g, font, sx, sy + 9, 12, BUTTON_H, Component.literal("-"), false, inside(mouseX, mouseY, sx, sy + 9, 12, BUTTON_H), true);
                button(g, font, sx + 40, sy + 9, 12, BUTTON_H, Component.literal("+"), false, inside(mouseX, mouseY, sx + 40, sy + 9, 12, BUTTON_H), true);
                var value = Component.literal(menu.threshold() / 2 + " ♥");
                g.text(font, value, sx + 26 - font.width(value) / 2, sy + 11, INK, false);
                wrapped(g, font, Component.translatable("gui.meow_alchemy.pouch.rescue.info"), sx, sy + 28, SET_W, FAINT);
            }
            case PotionPouch.BATTLE -> {
                button(g, font, sx, sy, SET_W, BUTTON_H, Component.translatable(menu.battleOn()
                    ? "gui.meow_alchemy.pouch.battle.state.on" : "gui.meow_alchemy.pouch.battle.state.off"), menu.battleOn(),
                    inside(mouseX, mouseY, sx, sy, SET_W, BUTTON_H), true);
                small(g, font, Component.translatable("gui.meow_alchemy.pouch.battle.key", PouchClient.BATTLE_KEY.getTranslatedKeyMessage()),
                    sx, sy + 17, INK);
                wrapped(g, font, Component.translatable("gui.meow_alchemy.pouch.battle.info"), sx, sy + 28, SET_W, FAINT);
            }
            default -> {
                int set = mode - PotionPouch.FIRST_SET;
                button(g, font, sx, sy, SET_W, BUTTON_H, capturing == set ? Component.translatable("gui.meow_alchemy.pouch.set.press")
                    : Component.translatable("gui.meow_alchemy.pouch.set.key", PouchKeys.describe(set)), capturing == set,
                    inside(mouseX, mouseY, sx, sy, SET_W, BUTTON_H), true);
                wrapped(g, font, Component.translatable("gui.meow_alchemy.pouch.set.change"), sx, sy + 17, SET_W, FAINT);
            }
        }
        if (mode == BOTTLES) selectedNote(g); else drinksNote(g);
    }

    private void drawTab(GuiGraphicsExtractor g, int tab, int mouseX, int mouseY) {
        StoneGui.tab(g, font, leftPos, topPos, tab, icon(tab), tabName(tab), tab == openTab(), overTab(leftPos, topPos, tab, mouseX, mouseY),
            locked(tab) ? new ItemStack(PotionPouch.PLAN) : ItemStack.EMPTY);
    }

    /** The mode tabs before the Self-drinking plan: a padlock and where the plan goes. */
    private void lockedPage(GuiGraphicsExtractor g) {
        int x = leftPos, y = topPos;
        lock(g, x + BX + 70, y + BY + 12);
        int px = x + 80, py = y + 66;
        socket(g, px, py, false);
        ghost(g, new ItemStack(PotionPouch.PLAN), px, py);
        var lines = font.split(Component.translatable("item.meow_alchemy.self_drinking_plan.hint"), 190);
        for (int i = 0; i < lines.size(); i++) {
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x + BX + BOARD_W / 2f - font.width(lines.get(i)) * 0.375f, py + 22 + i * 7);
            pose.scale(0.75f);
            g.text(font, lines.get(i), 0, 0, FAINT, false);
            pose.popMatrix();
        }
    }

    /** Bottles tab: the bottle Alt + wheel has chosen. */
    private void selectedNote(GuiGraphicsExtractor g) {
        var bottle = menu.getSlot(menu.selected()).getItem();
        if (bottle.isEmpty()) return;
        int x = leftPos + NOTE_X, y = topPos + NOTE_Y;
        note(g, x, y, 40);
        small(g, font, Component.translatable("gui.meow_alchemy.pouch.selected"), x + 5, y + 5, NOTE_INK);
        g.fakeItem(bottle, x + 5, y + 16);
        wrapped(g, font, bottle.getHoverName(), x + 24, y + 17, NOTE_W - 28, NOTE_INK);
    }

    /** A mode tab: "Drinks" and the bottles marked in it. */
    private void drinksNote(GuiGraphicsExtractor g) {
        var settings = menu.clientSettings();
        List<ItemStack> marked = new ArrayList<>();
        for (int i = 0; i < menu.bottleSlots(); i++) {
            var bottle = menu.getSlot(i).getItem();
            if (settings.marked(mode, i) && !bottle.isEmpty()) marked.add(bottle);
        }
        int rows = Math.max(1, Math.min(marked.size(), NOTE_ROWS));
        int x = leftPos + NOTE_X, y = topPos + NOTE_Y;
        note(g, x, y, 18 + rows * NOTE_ROW);
        g.text(font, Component.translatable("gui.meow_alchemy.pouch.drinks"), x + 5, y + 5, NOTE_INK, false);
        if (marked.isEmpty()) {
            small(g, font, Component.translatable("gui.meow_alchemy.pouch.nothing"), x + 5, y + 19, FAINT);
            return;
        }
        for (int i = 0; i < rows; i++) {
            int row = y + 17 + i * NOTE_ROW;
            if (i == rows - 1 && marked.size() > rows) {
                small(g, font, Component.literal("+" + (marked.size() - rows + 1) + " …"), x + 18, row + 2, NOTE_INK);
                break;
            }
            scaledItem(g, marked.get(i), x + 5, row - 1, 0.625f);
            small(g, font, clip(font, marked.get(i).getHoverName(), (int) ((NOTE_W - 22) / 0.75f)), x + 18, row + 2, NOTE_INK);
        }
    }

    /** Marks: red corner = rescue, orange corner = battle, bars below = key sets; the open mode frames its bottles. */
    @Override
    protected void updateSlotWidgets() {
        setSlotWidgets(dev.meow.alchemy.client.gui.AlchemySlots.create(menu.slots, imageWidth, leftPos, topPos, this::marks, this::slotLines));
    }

    private void marks(GuiGraphicsExtractor g, Slot slot, int x, int y) {
        if (slot.index >= menu.bottleSlots()) return;
        var settings = menu.clientSettings();
        int i = slot.index;
        if (mode == BOTTLES && i == menu.selected() && slot.hasItem()) g.outline(x - 2, y - 2, 20, 20, 0xFFE0B23A);
        if (mode != BOTTLES && settings.marked(mode, i)) g.outline(x - 2, y - 2, 20, 20, color(mode));
        if (!menu.upgraded()) return;
        if (settings.marked(PotionPouch.RESCUE, i)) g.fill(x - 1, y - 1, x + 2, y + 2, RESCUE_COLOR);
        if (settings.marked(PotionPouch.BATTLE, i)) g.fill(x + 14, y - 1, x + 17, y + 2, BATTLE_COLOR);
        for (int set = 0; set < menu.sets(); set++) {
            if (settings.marked(PotionPouch.FIRST_SET + set, i))
                g.fill(x + set * 6, y + 18, x + set * 6 + 5, y + 20, SET_COLORS[set]);
        }
    }

    // ---------- input ----------

    private void press(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int tab = 0; tab < tabCount(); tab++) {
                if (!overTab(leftPos, topPos, tab, mx, my)) continue;
                mode = tabMode(tab);
                capturing = -1;
                return true;
            }
            if (!locked(openTab()) && settingsClick(mx, my)) return true;
        }
        capturing = -1;
        var hoveredSlot = hovered();
        if (mode != BOTTLES && hoveredSlot != null && hoveredSlot.index < menu.bottleSlots()) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && menu.upgraded()) press(PouchMenu.FIRST_TOGGLE + mode * 16 + hoveredSlot.index);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean settingsClick(double mx, double my) {
        int x = leftPos + SET_X, y = topPos + SET_Y;
        switch (mode) {
            case PotionPouch.RESCUE -> {
                if (inside(mx, my, x, y + 9, 12, BUTTON_H)) press(PouchMenu.THRESHOLD_LESS);
                else if (inside(mx, my, x + 40, y + 9, 12, BUTTON_H)) press(PouchMenu.THRESHOLD_MORE);
                else return false;
                return true;
            }
            case PotionPouch.BATTLE -> {
                if (!inside(mx, my, x, y, SET_W, BUTTON_H)) return false;
                press(PouchMenu.BATTLE_SWITCH);
                return true;
            }
            case BOTTLES -> { return false; }
            default -> {
                if (!inside(mx, my, x, y, SET_W, BUTTON_H)) return false;
                capturing = mode - PotionPouch.FIRST_SET;
                return true;
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capturing < 0) return super.keyPressed(event);
        if (event.isEscape()) PouchKeys.clear(capturing);
        else if (PouchKeys.isModifier(event)) return true;
        else PouchKeys.set(capturing, event);
        capturing = -1;
        return true;
    }

    @Override
    public java.util.List<net.minecraft.client.renderer.Rect2i> extraAreas() {
        var areas = new java.util.ArrayList<net.minecraft.client.renderer.Rect2i>();
        if (tabCount() > 0) {
            int tabW = dev.meow.alchemy.client.gui.StoneGui.tabWidth(leftPos) + 3, y = dev.meow.alchemy.client.gui.StoneGui.tabY(topPos, 0);
            areas.add(new net.minecraft.client.renderer.Rect2i(leftPos - tabW, y, tabW,
                dev.meow.alchemy.client.gui.StoneGui.tabY(topPos, tabCount() - 1) + dev.meow.alchemy.client.gui.StoneGui.TAB_H - y));
        }
        areas.add(new net.minecraft.client.renderer.Rect2i(leftPos + NOTE_X, topPos + NOTE_Y, NOTE_W, 100));
        return areas;
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my) {
        int xo = leftPos, yo = topPos;
        for (int tab = 0; tab < tabCount(); tab++) if (overTab(leftPos, topPos, tab, mx, my)) return false;
        if (inside(mx, my, xo + NOTE_X, yo + NOTE_Y, NOTE_W, 100)) return false;
        return super.hasClickedOutside(mx, my);
    }

    private List<Component> slotLines(Slot slot, ItemStack stack, List<Component> lines) {
        if (mode == BOTTLES || slot.index >= menu.bottleSlots()) return lines;
        if (mode == PotionPouch.RESCUE && !PouchAutomation.canRescue(stack))
            lines.add(Component.translatable("gui.meow_alchemy.pouch.rescue.cannot").withStyle(ChatFormatting.RED));
        else lines.add(Component.translatable("gui.meow_alchemy.pouch.mark").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int mouseX = g.mouseX(), mouseY = g.mouseY();
        for (int tab = 0; tab < tabCount(); tab++) {
            if (!overTab(leftPos, topPos, tab, mouseX, mouseY)) continue;
            List<Component> lines = new ArrayList<>(List.of(tabName(tab)));
            if (locked(tab)) lines.add(Component.translatable("gui.meow_alchemy.pouch.locked").withStyle(ChatFormatting.RED));
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
    }

    /** The slot under the mouse, or null. */
    private Slot hovered() {
        var widget = getHoveredSlot();
        return widget == null ? null : widget.slot();
    }

    @Override
    public java.util.List<int[]> snapPoints() {
        var points = new java.util.ArrayList<int[]>();
        dev.meow.alchemy.client.gui.SnapPoints.tabs(points, leftPos, topPos, tabCount());
        if (locked(openTab())) return points;
        int x = leftPos + SET_X, y = topPos + SET_Y;
        switch (mode) {
            case PotionPouch.RESCUE -> {
                points.add(new int[] {x + 6, y + 9 + BUTTON_H / 2});
                points.add(new int[] {x + 46, y + 9 + BUTTON_H / 2});
            }
            case BOTTLES -> { }
            default -> points.add(new int[] {x + SET_W / 2, y + BUTTON_H / 2});
        }
        return points;
    }
}
