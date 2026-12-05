package dev.meow.alchemy.client.pouch;

import com.mojang.blaze3d.platform.InputConstants;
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

/**
 * Screen D: tabs on top (Bottles / ♥ rescue / ⚔ battle / key sets 1–3), the bottles in a grid on the left with
 * small marks of the modes they belong to, and the settings of the open tab on the right.
 * In a mode tab a click on a bottle marks it instead of picking it up.
 */
public final class PouchScreen extends AbstractContainerScreen<PouchMenu> {
    private static final int BORDER = 0xFF40302A, LIGHT = 0xFFF8F2DF, FILL = 0xFFD7CCB5, TEXT = 0xFF64533E;
    private static final int RESCUE_COLOR = 0xFFD03030, BATTLE_COLOR = 0xFFE08020;
    private static final int[] SET_COLORS = {0xFF3A6ED8, 0xFF3AA83A, 0xFFA050D0};
    private static final int BOTTLES = -1;
    private static final int TAB_Y = 4, TAB_H = 14, FIRST_TAB_W = 36, TAB_W = 17;
    private static final int PANEL_X = 80, PANEL_Y = 22, PANEL_W = 88, PANEL_H = 70;
    private static final int BUTTON_H = 12;

    /** The open tab: BOTTLES or a mode (PotionPouch.RESCUE, BATTLE, FIRST_SET + n). */
    private int mode = BOTTLES;
    /** The set whose key is being captured, or -1. */
    private int capturing = -1;

    public PouchScreen(PouchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, PouchMenu.INVENTORY_Y + 82);
        inventoryLabelY = PouchMenu.INVENTORY_Y - 11;
    }

    private int tabCount() { return 3 + menu.sets(); }

    private int tabX(int tab) { return 6 + (tab == 0 ? 0 : FIRST_TAB_W + 1 + (tab - 1) * (TAB_W + 1)); }

    private int tabW(int tab) { return tab == 0 ? FIRST_TAB_W : TAB_W; }

    private static int tabMode(int tab) { return tab - 1; }

    private static int color(int mode) {
        return mode == PotionPouch.RESCUE ? RESCUE_COLOR : mode == PotionPouch.BATTLE ? BATTLE_COLOR
            : mode >= PotionPouch.FIRST_SET ? SET_COLORS[mode - PotionPouch.FIRST_SET] : 0xFFF2C94C;
    }

    private static Component tabLabel(int tab) {
        return switch (tab) {
            case 0 -> Component.translatable("gui.meow_alchemy.pouch.tab.bottles");
            case 1 -> Component.literal("♥");
            case 2 -> Component.literal("⚔");
            default -> Component.literal(String.valueOf(tab - 2));
        };
    }

    private static Component tabName(int tab) {
        return switch (tab) {
            case 0 -> Component.translatable("gui.meow_alchemy.pouch.tab.bottles");
            case 1 -> Component.translatable("gui.meow_alchemy.pouch.tab.rescue");
            case 2 -> Component.translatable("gui.meow_alchemy.pouch.tab.battle");
            default -> Component.translatable("gui.meow_alchemy.pouch.tab.set", tab - 2);
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractBackground(g, mouseX, mouseY, delta);
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, BORDER);
        g.fill(x + 1, y + 1, x + imageWidth - 2, y + imageHeight - 2, LIGHT);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, FILL);
        for (int tab = 0; tab < tabCount(); tab++) tab(g, tab, mouseX, mouseY);
        for (var slot : menu.slots) slotFrame(g, x + slot.x, y + slot.y);
        if (mode != BOTTLES) {
            g.fill(x + PANEL_X - 1, y + PANEL_Y - 1, x + PANEL_X + PANEL_W + 1, y + PANEL_Y + PANEL_H + 1, color(mode));
            g.fill(x + PANEL_X, y + PANEL_Y, x + PANEL_X + PANEL_W, y + PANEL_Y + PANEL_H, LIGHT);
        }
        switch (mode) {
            case PotionPouch.RESCUE -> {
                button(g, 0, 30, 10, Component.literal("-"), mouseX, mouseY, true);
                button(g, PANEL_W - 14, 30, 10, Component.literal("+"), mouseX, mouseY, true);
            }
            case PotionPouch.BATTLE -> button(g, 4, 20, PANEL_W - 8, Component.translatable(
                menu.battleOn() ? "gui.meow_alchemy.pouch.battle.state.on" : "gui.meow_alchemy.pouch.battle.state.off"),
                mouseX, mouseY, true);
            case BOTTLES -> {}
            default -> {
                int set = mode - PotionPouch.FIRST_SET;
                button(g, 4, 20, PANEL_W - 8, capturing == set ? Component.translatable("gui.meow_alchemy.pouch.set.press")
                    : Component.translatable("gui.meow_alchemy.pouch.set.key", PouchKeys.describe(set)), mouseX, mouseY, true);
            }
        }
    }

    private void tab(GuiGraphicsExtractor g, int tab, int mouseX, int mouseY) {
        int x = leftPos + tabX(tab), y = topPos + TAB_Y, w = tabW(tab);
        boolean open = tabMode(tab) == mode, locked = tab > 0 && !menu.upgraded();
        g.fill(x, y, x + w, y + TAB_H, BORDER);
        g.fill(x + 1, y + 1, x + w - 1, y + TAB_H - (open ? 0 : 1), open ? LIGHT : locked ? 0xFFB8AC96 : FILL);
        if (tab > 0) g.fill(x + 1, y + TAB_H - 3, x + w - 1, y + TAB_H - 1, locked ? 0xFF8A7E6A : color(tabMode(tab)));
        if (!locked && !open && inside(mouseX, mouseY, x, y, w, TAB_H)) g.fill(x + 1, y + 1, x + w - 1, y + TAB_H - 1, 0x40FFFFFF);
        var label = tabLabel(tab);
        g.text(font, label, x + (w - font.width(label)) / 2, y + 3, locked ? 0xFF8A7E6A : TEXT, false);
    }

    private static void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF8A7A62);
        g.fill(x, y, x + 17, y + 17, LIGHT);
        g.fill(x, y, x + 16, y + 16, 0xFFB8AA90);
    }

    private void button(GuiGraphicsExtractor g, int rx, int ry, int w, Component label, int mouseX, int mouseY, boolean enabled) {
        int x = leftPos + PANEL_X + rx, y = topPos + PANEL_Y + ry;
        boolean hover = enabled && inside(mouseX, mouseY, x, y, w, BUTTON_H);
        g.fill(x, y, x + w, y + BUTTON_H, BORDER);
        g.fill(x + 1, y + 1, x + w - 1, y + BUTTON_H - 1, hover ? 0xFFE8DCC0 : FILL);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, LIGHT);
        float scale = font.width(label) > w - 4 ? 0.75f : 1f;
        int width = (int) (font.width(label) * scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x + (w - width) / 2f, y + (scale < 1 ? 3.5f : 2f));
        pose.scale(scale);
        g.text(font, label, 0, 0, enabled ? TEXT : 0xFF9A8E7A, false);
        pose.popMatrix();
    }

    /** Marks: red corner = rescue, orange corner = battle, bars below = key sets; the open mode frames its bottles. */
    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        super.extractSlot(g, slot, mouseX, mouseY);
        if (slot.index >= menu.bottleSlots()) return;
        var settings = menu.clientSettings();
        int x = slot.x, y = slot.y, i = slot.index;
        if (mode == BOTTLES && i == menu.selected() && slot.hasItem()) g.outline(x - 2, y - 2, 20, 20, 0xFFF2C94C);
        if (mode != BOTTLES && settings.marked(mode, i)) g.outline(x - 2, y - 2, 20, 20, color(mode));
        if (!menu.upgraded()) return;
        if (settings.marked(PotionPouch.RESCUE, i)) g.fill(x - 1, y - 1, x + 2, y + 2, RESCUE_COLOR);
        if (settings.marked(PotionPouch.BATTLE, i)) g.fill(x + 14, y - 1, x + 17, y + 2, BATTLE_COLOR);
        for (int set = 0; set < menu.sets(); set++) {
            if (settings.marked(PotionPouch.FIRST_SET + set, i))
                g.fill(x + set * 6, y + 18, x + set * 6 + 5, y + 20, SET_COLORS[set]);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        int x = PANEL_X + 4, y = PANEL_Y + 4;
        var settings = menu.clientSettings();
        switch (mode) {
            case BOTTLES -> {
                var bottle = menu.getSlot(menu.selected()).getItem();
                wrapped(g, title, PANEL_X - 4, PANEL_Y, PANEL_W + 4, TEXT);
                if (!bottle.isEmpty()) wrapped(g, Component.translatable("item.meow_alchemy.potion_pouch.selected",
                    bottle.getHoverName()), PANEL_X - 4, PANEL_Y + 16, PANEL_W + 4, 0xFF2A6A2A);
                wrapped(g, Component.translatable("item.meow_alchemy.potion_pouch.hint", menu.bottleSlots()),
                    PANEL_X - 4, PANEL_Y + 34, PANEL_W + 4, TEXT);
                wrapped(g, Component.translatable("item.meow_alchemy.potion_pouch.use"), PANEL_X - 4, PANEL_Y + 50, PANEL_W + 4, TEXT);
            }
            case PotionPouch.RESCUE -> {
                wrapped(g, Component.translatable("gui.meow_alchemy.pouch.rescue.info"), x, y, PANEL_W - 8, TEXT);
                var value = Component.translatable("gui.meow_alchemy.pouch.threshold", menu.threshold() / 2);
                small(g, value, PANEL_X + (PANEL_W - (int) (font.width(value) * 0.75f)) / 2, PANEL_Y + 33, TEXT);
                drinkList(g, settings, x, PANEL_Y + 45);
            }
            case PotionPouch.BATTLE -> {
                wrapped(g, Component.translatable("gui.meow_alchemy.pouch.battle.info"), x, y, PANEL_W - 8, TEXT);
                small(g, Component.translatable("gui.meow_alchemy.pouch.battle.key",
                    PouchClient.BATTLE_KEY.getTranslatedKeyMessage()), x, PANEL_Y + 34, TEXT);
                drinkList(g, settings, x, PANEL_Y + 45);
            }
            default -> {
                small(g, Component.translatable("gui.meow_alchemy.pouch.tab.set", mode - PotionPouch.FIRST_SET + 1), x, y, TEXT);
                small(g, Component.translatable("gui.meow_alchemy.pouch.set.change"), x, PANEL_Y + 34, 0xFF8A7A62);
                drinkList(g, settings, x, PANEL_Y + 45);
            }
        }
    }

    /** "Drinks:" and the names of the bottles marked in the open mode. */
    private void drinkList(GuiGraphicsExtractor g, PotionPouch.Settings settings, int x, int y) {
        small(g, Component.translatable("gui.meow_alchemy.pouch.drinks"), x, y, TEXT);
        List<Component> names = new ArrayList<>();
        for (int i = 0; i < menu.bottleSlots(); i++) {
            var bottle = menu.getSlot(i).getItem();
            if (settings.marked(mode, i) && !bottle.isEmpty()) names.add(bottle.getHoverName());
        }
        if (names.isEmpty()) {
            small(g, Component.translatable("gui.meow_alchemy.pouch.nothing"), x, y + 7, 0xFF8A7A62);
            return;
        }
        int rows = Math.min(names.size(), 2);
        for (int i = 0; i < rows; i++) {
            var name = i == rows - 1 && names.size() > rows
                ? Component.literal("+" + (names.size() - rows + 1) + " …") : names.get(i);
            small(g, Component.literal("· ").append(clip(name, (int) ((PANEL_W - 10) / 0.75f))), x, y + 7 + i * 7, color(mode));
        }
    }

    private Component clip(Component text, int width) {
        if (font.width(text) <= width) return text;
        return Component.literal(font.plainSubstrByWidth(text.getString(), width - font.width("…")) + "…");
    }

    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(0.75f);
        g.text(font, text, 0, 0, color, false);
        pose.popMatrix();
    }

    /** Small text that wraps to a width given in screen pixels. */
    private void wrapped(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        var lines = font.split(text, (int) (width / 0.75f));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(0.75f);
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), 0, i * 9, color, false);
        pose.popMatrix();
    }

    private void press(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int tab = 0; tab < tabCount(); tab++) {
                if (!inside(mx, my, leftPos + tabX(tab), topPos + TAB_Y, tabW(tab), TAB_H)) continue;
                if (tab == 0 || menu.upgraded()) mode = tabMode(tab);
                capturing = -1;
                return true;
            }
            if (panelClick(mx, my)) return true;
        }
        capturing = -1;
        if (mode != BOTTLES && hoveredSlot != null && hoveredSlot.index < menu.bottleSlots()) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) press(PouchMenu.FIRST_TOGGLE + mode * 16 + hoveredSlot.index);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean panelClick(double mx, double my) {
        int x = leftPos + PANEL_X, y = topPos + PANEL_Y;
        switch (mode) {
            case PotionPouch.RESCUE -> {
                if (inside(mx, my, x, y + 30, 10, BUTTON_H)) press(PouchMenu.THRESHOLD_LESS);
                else if (inside(mx, my, x + PANEL_W - 14, y + 30, 10, BUTTON_H)) press(PouchMenu.THRESHOLD_MORE);
                else return false;
                return true;
            }
            case PotionPouch.BATTLE -> {
                if (!inside(mx, my, x + 4, y + 20, PANEL_W - 8, BUTTON_H)) return false;
                press(PouchMenu.BATTLE_SWITCH);
                return true;
            }
            case BOTTLES -> { return false; }
            default -> {
                if (!inside(mx, my, x + 4, y + 20, PANEL_W - 8, BUTTON_H)) return false;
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
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        var lines = super.getTooltipFromContainerItem(stack);
        if (mode == BOTTLES || hoveredSlot == null || hoveredSlot.index >= menu.bottleSlots()) return lines;
        lines = new ArrayList<>(lines);
        if (mode == PotionPouch.RESCUE && !PouchAutomation.canRescue(stack))
            lines.add(Component.translatable("gui.meow_alchemy.pouch.rescue.cannot").withStyle(ChatFormatting.RED));
        else lines.add(Component.translatable("gui.meow_alchemy.pouch.mark").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        for (int tab = 0; tab < tabCount(); tab++) {
            if (!inside(mouseX, mouseY, leftPos + tabX(tab), topPos + TAB_Y, tabW(tab), TAB_H)) continue;
            List<Component> lines = new ArrayList<>(List.of(tabName(tab)));
            if (tab > 0 && !menu.upgraded())
                lines.add(Component.translatable("gui.meow_alchemy.pouch.locked").withStyle(ChatFormatting.GRAY));
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
