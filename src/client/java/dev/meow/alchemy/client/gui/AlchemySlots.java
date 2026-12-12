package dev.meow.alchemy.client.gui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Slot widgets (MC 26.4 draws each slot as a widget) with what a screen adds over its slots: marks drawn on top of
 * a slot and extra tooltip lines. A screen builds them in updateSlotWidgets() and hands them to setSlotWidgets().
 */
public final class AlchemySlots {
    private AlchemySlots() {}

    /** Draws over one slot; x and y are where its item is drawn, on the screen. */
    public interface Overlay { void draw(GuiGraphicsExtractor g, Slot slot, int x, int y); }

    /** Returns the tooltip of a filled slot, given vanilla's lines. */
    public interface Lines { List<Component> lines(Slot slot, ItemStack stack, List<Component> vanilla); }

    public static List<SlotWidget> create(List<Slot> slots, int imageWidth, int leftPos, int topPos, Overlay overlay, Lines lines) {
        var minecraft = Minecraft.getInstance();
        SlotWidget.TooltipProvider tooltips = new SlotWidget.TooltipProvider() {
            @Override public Tooltip forFilledSlot(Slot slot, ItemStack contents) {
                return Tooltip.createForItem(lines.lines(slot, contents, new ArrayList<>(Screen.getTooltipFromItem(minecraft, contents))), contents);
            }
        };
        List<SlotWidget> widgets = new ArrayList<>();
        for (var slot : slots)
            widgets.add(new SlotWidget(slot, minecraft, imageWidth, leftPos, topPos, tooltips) {
                @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
                    super.extractWidgetRenderState(g);
                    if (slot.isActive()) overlay.draw(g, slot, getX() + 1, getY() + 1);
                }
            });
        return widgets;
    }
}
