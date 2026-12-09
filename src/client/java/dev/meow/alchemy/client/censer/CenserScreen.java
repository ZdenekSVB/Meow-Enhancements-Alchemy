package dev.meow.alchemy.client.censer;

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

/** The censer's screen ("O-B"): bottles and fuel on the left, range and targets on the right, status at the bottom. */
public final class CenserScreen extends AbstractContainerScreen<CenserMenu> {
    private static final int BORDER = 0xFF1E1A22, LIGHT = 0xFFECE7F2, FILL = 0xFFCBC4D4, TEXT = 0xFF3B3540, AMETHYST = 0xFFA77BE8;
    private static final int SOCKET = 0xFFA59DAF;
    /** Made on first use: item components are not bound yet when client classes load. */
    private static ItemStack fuel;
    private static List<ItemStack> bottles;
    private static final int PANEL_X = 86, RANGE_Y = 28, RANGE_W = 26, TARGETS_Y = 64, TARGETS_W = 82, BUTTON_H = 12;

    public CenserScreen(CenserMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, CenserMenu.INVENTORY_Y + 82);
        inventoryLabelY = CenserMenu.INVENTORY_Y - 11;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractBackground(g, mouseX, mouseY, delta);
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, BORDER);
        g.fill(x + 1, y + 1, x + imageWidth - 2, y + imageHeight - 2, LIGHT);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, FILL);
        for (var slot : menu.slots) {
            boolean missing = slot.index < Censer.POTION_SLOTS ? menu.status() == CenserBlockEntity.NO_POTION
                : slot.index == Censer.FUEL_SLOT && menu.status() == CenserBlockEntity.NO_FUEL;
            slotFrame(g, x + slot.x, y + slot.y, missing);
            if (slot.index < Censer.SLOTS && !slot.hasItem()) ghost(g, slot.index == Censer.FUEL_SLOT ? fuel() : bottle(), x + slot.x, y + slot.y);
        }

        // How much of the burning bottle is left, under the bottles; the fuel beside its slot.
        int barX = x + CenserMenu.BOTTLE_X, barY = y + CenserMenu.BOTTLE_Y + 20, barW = 2 * CenserMenu.BOTTLE_STEP + 16;
        g.fill(barX, barY, barX + barW, barY + 3, 0xFF5A5262);
        int full = Censer.BOTTLE_TICKS[Math.clamp(menu.range(), 0, 2)];
        if (menu.bottle() > 0) g.fill(barX, barY, barX + Math.max(1, barW * menu.bottle() / full), barY + 3, AMETHYST);
        int fuelX = x + CenserMenu.FUEL_X + 20, fuelY = y + CenserMenu.FUEL_Y;
        g.fill(fuelX, fuelY, fuelX + 4, fuelY + 16, 0xFF5A5262);
        int fuelH = menu.fuel() > 0 ? Math.max(1, 16 * menu.fuel() / Censer.FUEL_TICKS) : 0;
        if (fuelH > 0) g.fill(fuelX, fuelY + 16 - fuelH, fuelX + 4, fuelY + 16, 0xFFFF9020);

        small(g, Component.translatable("gui.meow_alchemy.censer.range"), x + PANEL_X, y + RANGE_Y - 9, TEXT);
        for (int i = 0; i < Censer.RANGES.length; i++)
            button(g, PANEL_X + i * (RANGE_W + 2), RANGE_Y, RANGE_W, Component.literal(String.valueOf(Censer.RANGES[i])),
                mouseX, mouseY, menu.range() == i);
        small(g, Component.translatable("gui.meow_alchemy.censer.lasts", Censer.BOTTLE_TICKS[Math.clamp(menu.range(), 0, 2)] / 20),
            x + PANEL_X, y + RANGE_Y + 15, TEXT);
        small(g, Component.translatable("gui.meow_alchemy.censer.targets"), x + PANEL_X, y + TARGETS_Y - 9, TEXT);
        button(g, PANEL_X, TARGETS_Y, TARGETS_W, targetsLabel(), mouseX, mouseY, false);
        small(g, status(), x + PANEL_X, y + TARGETS_Y + 16, menu.status() == CenserBlockEntity.SMOKING ? 0xFF6A3FB0 : 0xFF8A3030);
    }

    private Component targetsLabel() {
        return Component.translatable(menu.targets() == Censer.TARGETS_EVERYONE
            ? "gui.meow_alchemy.censer.targets.everyone" : "gui.meow_alchemy.censer.targets.potion");
    }

    private Component status() {
        return Component.translatable(switch (menu.status()) {
            case CenserBlockEntity.SMOKING -> "gui.meow_alchemy.censer.status.smoking";
            case CenserBlockEntity.STOPPED -> "gui.meow_alchemy.censer.status.stopped";
            case CenserBlockEntity.NO_FUEL -> "gui.meow_alchemy.censer.status.no_fuel";
            default -> "gui.meow_alchemy.censer.status.no_potion";
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (inside(mouseX, mouseY, leftPos + PANEL_X, topPos + TARGETS_Y, TARGETS_W, BUTTON_H)) {
            String key = menu.targets() == Censer.TARGETS_EVERYONE ? "gui.meow_alchemy.censer.targets.everyone.desc"
                : "gui.meow_alchemy.censer.targets.potion.desc";
            g.setComponentTooltipForNextFrame(font, List.of(targetsLabel(), Component.translatable(key)), mouseX, mouseY);
        }
    }

    /** A sunken socket: dark edge top and left, light bottom and right; red when the censer waits for it. */
    private static void slotFrame(GuiGraphicsExtractor g, int x, int y, boolean missing) {
        g.fill(x - 1, y - 1, x + 17, y + 17, missing ? 0xFFB03030 : 0xFF6E6578);
        g.fill(x, y, x + 17, y + 17, LIGHT);
        g.fill(x, y, x + 16, y + 16, missing ? 0xFFC9A0A6 : SOCKET);
    }

    /** A faint picture of what belongs in an empty slot; the bottle slots go through the three kinds of bottle. */
    private static void ghost(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.item(stack, x, y);
        g.fill(x, y, x + 16, y + 16, 0xB0000000 | (SOCKET & 0xFFFFFF));
    }

    private static ItemStack fuel() {
        if (fuel == null) fuel = new ItemStack(Items.BLAZE_POWDER);
        return fuel;
    }

    private static ItemStack bottle() {
        if (bottles == null) bottles = List.of(new ItemStack(Items.POTION), new ItemStack(Items.SPLASH_POTION), new ItemStack(Items.LINGERING_POTION));
        return bottles.get((int) (System.currentTimeMillis() / 1000 % bottles.size()));
    }

    private void button(GuiGraphicsExtractor g, int rx, int ry, int w, Component label, int mouseX, int mouseY, boolean on) {
        int x = leftPos + rx, y = topPos + ry;
        boolean hover = inside(mouseX, mouseY, x, y, w, BUTTON_H);
        g.fill(x, y, x + w, y + BUTTON_H, on ? 0xFF4A2E80 : BORDER);
        g.fill(x + 1, y + 1, x + w - 1, y + BUTTON_H - 1, on ? AMETHYST : hover ? 0xFFDDD6E6 : FILL);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, LIGHT);
        g.text(font, label, x + (w - font.width(label)) / 2, y + 2, on ? 0xFFFFFFFF : TEXT, false);
    }

    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(0.75f);
        g.text(font, text, 0, 0, color, false);
        pose.popMatrix();
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void press(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int i = 0; i < Censer.RANGES.length; i++)
                if (inside(event.x(), event.y(), leftPos + PANEL_X + i * (RANGE_W + 2), topPos + RANGE_Y, RANGE_W, BUTTON_H)) {
                    press(CenserMenu.FIRST_RANGE + i);
                    return true;
                }
            if (inside(event.x(), event.y(), leftPos + PANEL_X, topPos + TARGETS_Y, TARGETS_W, BUTTON_H)) {
                press(CenserMenu.TARGETS);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
