package dev.meow.alchemy.client.censer;

import static dev.meow.alchemy.client.gui.StoneGui.*;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meow.alchemy.censer.Censer;
import dev.meow.alchemy.censer.CenserBlockEntity;
import dev.meow.alchemy.censer.CenserMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The censer built like the Fletching Table ("GUI V-D L-A"): bottles and fuel on the board, range and targets
 * beside them, and on the note what it does now: smoking, stopped or what it waits for.
 */
public final class CenserScreen extends AbstractContainerScreen<CenserMenu> implements dev.meow.alchemy.client.gui.ExtraAreas, dev.meow.alchemy.client.gui.SnapPoints {
    private static final int SET_X = 86, RANGE_Y = 28, RANGE_W = 24, TARGETS_Y = 58, TARGETS_W = 76, BUTTON_H = 12;
    /** Made on first use: item components are not bound yet when client classes load. */
    private static ItemStack fuel;
    private static List<ItemStack> bottles;

    public CenserScreen(CenserMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        inventoryLabelY = INVENTORY_LABEL_Y;
    }

    private static ItemStack fuel() {
        if (fuel == null) fuel = new ItemStack(Items.BLAZE_POWDER);
        return fuel;
    }

    private static ItemStack bottle() {
        if (bottles == null) bottles = List.of(new ItemStack(Items.POTION), new ItemStack(Items.SPLASH_POTION), new ItemStack(Items.LINGERING_POTION));
        return cycle(bottles);
    }

    private int range() { return Math.clamp(menu.range(), 0, Censer.RANGES.length - 1); }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        title(g, font, title);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int mouseX = g.mouseX(), mouseY = g.mouseY();
        int x = leftPos, y = topPos;
        window(g, x, y, menu.slots, Censer.SLOTS, menu.slots.size());
        for (int i = 0; i < Censer.SLOTS; i++) {
            var slot = menu.getSlot(i);
            boolean missing = i < Censer.POTION_SLOTS ? menu.status() == CenserBlockEntity.NO_POTION && i == 0
                : menu.status() == CenserBlockEntity.NO_FUEL;
            socket(g, x + slot.x, y + slot.y, missing);
            if (!slot.hasItem()) ghost(g, i == Censer.FUEL_SLOT ? fuel() : bottle(), x + slot.x, y + slot.y);
        }
        // How much of the burning bottle is left under the bottles, the fuel beside its slot.
        int barW = 2 * CenserMenu.BOTTLE_STEP + 16;
        bar(g, x + CenserMenu.BOTTLE_X, y + CenserMenu.BOTTLE_Y + 19, barW, 3,
            menu.bottle() / (float) Censer.BOTTLE_TICKS[range()], AMETHYST);
        bar(g, x + CenserMenu.FUEL_X + 20, y + CenserMenu.FUEL_Y, 3, 16, menu.fuel() / (float) Censer.fuelTicks(), 0xFFE0962E);

        small(g, font, Component.translatable("gui.meow_alchemy.censer.range"), x + SET_X, y + RANGE_Y - 9, INK);
        for (int i = 0; i < Censer.RANGES.length; i++) {
            int bx = x + SET_X + i * (RANGE_W + 2), by = y + RANGE_Y;
            button(g, font, bx, by, RANGE_W, BUTTON_H, Component.literal(String.valueOf(Censer.RANGES[i])), range() == i,
                inside(mouseX, mouseY, bx, by, RANGE_W, BUTTON_H), true);
        }
        small(g, font, Component.translatable("gui.meow_alchemy.censer.targets"), x + SET_X, y + TARGETS_Y - 9, INK);
        button(g, font, x + SET_X, y + TARGETS_Y, TARGETS_W, BUTTON_H, targetsLabel(), false,
            inside(mouseX, mouseY, x + SET_X, y + TARGETS_Y, TARGETS_W, BUTTON_H), true);
        wrapped(g, font, Component.translatable(targetsKey() + ".desc"), x + SET_X, y + TARGETS_Y + 16, TARGETS_W, FAINT);
        statusNote(g);
    }

    /** What the censer does now, its burning potion and how long a bottle lasts at this range. */
    private void statusNote(GuiGraphicsExtractor g) {
        int x = leftPos + NOTE_X, y = topPos + NOTE_Y;
        int slot = -1;
        for (int i = 0; i < Censer.POTION_SLOTS; i++) if (slot < 0 && menu.getSlot(i).hasItem()) slot = i;
        boolean smoking = menu.status() == CenserBlockEntity.SMOKING;
        note(g, x, y, slot < 0 ? 18 : 44);
        var status = status();
        if (slot < 0) {
            g.text(font, status, x + 5, y + 5, RED, false);
            return;
        }
        var potion = menu.getSlot(slot).getItem();
        g.fakeItem(potion, x + 5, y + 5);
        g.text(font, status, x + 24, y + 9, smoking ? 0xFF6A3FB0 : RED, false);
        small(g, font, Component.translatable("gui.meow_alchemy.censer.lasts", Censer.BOTTLE_TICKS[range()] / 20), x + 5, y + 27, NOTE_INK);
        small(g, font, clip(font, potion.getHoverName(), (int) ((NOTE_W - 10) / 0.75f)), x + 5, y + 35, NOTE_INK);
    }

    private String targetsKey() {
        return menu.targets() == Censer.TARGETS_EVERYONE ? "gui.meow_alchemy.censer.targets.everyone" : "gui.meow_alchemy.censer.targets.potion";
    }

    private Component targetsLabel() { return Component.translatable(targetsKey()); }

    private Component status() {
        return Component.translatable(switch (menu.status()) {
            case CenserBlockEntity.SMOKING -> "gui.meow_alchemy.censer.status.smoking";
            case CenserBlockEntity.STOPPED -> "gui.meow_alchemy.censer.status.stopped";
            case CenserBlockEntity.NO_FUEL -> "gui.meow_alchemy.censer.status.no_fuel";
            default -> "gui.meow_alchemy.censer.status.no_potion";
        });
    }

    private void press(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int i = 0; i < Censer.RANGES.length; i++)
                if (inside(event.x(), event.y(), leftPos + SET_X + i * (RANGE_W + 2), topPos + RANGE_Y, RANGE_W, BUTTON_H)) {
                    press(CenserMenu.FIRST_RANGE + i);
                    return true;
                }
            if (inside(event.x(), event.y(), leftPos + SET_X, topPos + TARGETS_Y, TARGETS_W, BUTTON_H)) {
                press(CenserMenu.TARGETS);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public java.util.List<net.minecraft.client.renderer.Rect2i> extraAreas() {
        return java.util.List.of(new net.minecraft.client.renderer.Rect2i(leftPos + NOTE_X, topPos + NOTE_Y, NOTE_W, 44));
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my) {
        int xo = leftPos, yo = topPos;
        if (inside(mx, my, xo + NOTE_X, yo + NOTE_Y, NOTE_W, 44)) return false;
        return super.hasClickedOutside(mx, my);
    }

    @Override
    public java.util.List<int[]> snapPoints() {
        var points = new java.util.ArrayList<int[]>();
        for (int i = 0; i < Censer.RANGES.length; i++)
            points.add(new int[] {leftPos + SET_X + i * (RANGE_W + 2) + RANGE_W / 2, topPos + RANGE_Y + BUTTON_H / 2});
        points.add(new int[] {leftPos + SET_X + TARGETS_W / 2, topPos + TARGETS_Y + BUTTON_H / 2});
        return points;
    }
}
