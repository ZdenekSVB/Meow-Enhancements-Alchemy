package dev.meow.alchemy.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meow.alchemy.AlchemyChain;
import dev.meow.alchemy.AlchemyNotebook;
import dev.meow.alchemy.AlchemyStandMenu;
import dev.meow.alchemy.StandPlan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The vanilla brewing stand screen, kept clean: plans are small badges in the title row,
 * Storage and Chain are tabs on the right edge, and a poured potion shows in its bottle's corner.
 */
public class AlchemyStandScreen extends BrewingStandScreen {
    private static final int BADGE_X = 115, BADGE_Y = 3, BADGE = 10, BADGE_STEP = 11;
    private static final int TAB_X = 173, TAB_W = 22, TAB_H = 22;
    private static final int[] TAB_Y = {8, 32};
    private static final int PANEL_X = 197, PANEL_Y = 4;
    private static final int STORAGE_W = 72, STORAGE_H = 79;
    private static final int CHAIN_W = 92, CHAIN_H = 140;
    /** Chain panel parts, relative to the stand window. */
    private static final int GRID_X = 202, GRID_Y = 30, CELL = 20, COLUMNS = 4, ROWS = 3;
    private static final int STEPS_X = 202, STEPS_Y = 96, STEP_W = 14;
    private static final int STATUS_Y = 113;
    private static final int CONTROLS_Y = 124, LESS_X = 202, MORE_X = 230, START_X = 246, BUTTON_H = 12;
    private static final ItemStack BARREL = new ItemStack(Items.BARREL);
    private static final ItemStack BOOK = new ItemStack(Items.WRITABLE_BOOK);

    private final AlchemyStandMenu alchemy;
    private int scroll;

    public AlchemyStandScreen(AlchemyStandMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.alchemy = menu;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = 8;
    }

    private boolean open(int panel) { return alchemy.panel == panel; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        if (open(AlchemyStandMenu.PANEL_STORAGE) && !alchemy.has(StandPlan.STORAGE)
            || open(AlchemyStandMenu.PANEL_CHAIN) && !alchemy.has(StandPlan.CHAIN)) alchemy.panel = AlchemyStandMenu.PANEL_NONE;
        if (alchemy.has(StandPlan.STORAGE)) tab(g, 0, BARREL, open(AlchemyStandMenu.PANEL_STORAGE));
        if (alchemy.has(StandPlan.CHAIN)) tab(g, 1, BOOK, open(AlchemyStandMenu.PANEL_CHAIN));
        for (var plan : StandPlan.values()) badge(g, plan, mouseX, mouseY);
        if (open(AlchemyStandMenu.PANEL_STORAGE)) storagePanel(g);
        if (open(AlchemyStandMenu.PANEL_CHAIN)) chainPanel(g, mouseX, mouseY);
    }

    private void badge(GuiGraphicsExtractor g, StandPlan plan, int mouseX, int mouseY) {
        int x = leftPos + BADGE_X + plan.ordinal() * BADGE_STEP, y = topPos + BADGE_Y;
        if (alchemy.has(plan)) scaledItem(g, new ItemStack(plan.item()), x, y, BADGE / 16f);
        else sunken(g, x, y, BADGE, BADGE);
        if (inBadge(plan.ordinal(), mouseX, mouseY)) g.fill(x, y, x + BADGE, y + BADGE, 0x80FFFFFF);
    }

    private void tab(GuiGraphicsExtractor g, int index, ItemStack icon, boolean open) {
        int x = leftPos + TAB_X, y = topPos + TAB_Y[index];
        g.fill(x, y, x + TAB_W, y + TAB_H, 0xFF000000);
        g.fill(x, y + 1, x + TAB_W - 1, y + TAB_H - 1, open ? 0xFFD8D8D8 : 0xFFC6C6C6);
        g.fill(x, y + 1, x + TAB_W - 3, y + 3, 0xFFFFFFFF);
        g.fill(x + TAB_W - 3, y + 3, x + TAB_W - 1, y + TAB_H - 1, 0xFF555555);
        g.fill(x + 1, y + TAB_H - 3, x + TAB_W - 1, y + TAB_H - 1, 0xFF555555);
        g.item(icon, x + 2, y + 3);
    }

    private void frame(GuiGraphicsExtractor g, int w, int h) {
        int x = leftPos + PANEL_X, y = topPos + PANEL_Y;
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + w - 3, y + 3, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + h - 3, 0xFFFFFFFF);
        g.fill(x + w - 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
    }

    /** An 18x18 vanilla slot frame around an item position. */
    private static void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        g.fill(x, y, x + 17, y + 17, 0xFFFFFFFF);
        g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
    }

    private static void sunken(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF8B8B8B);
        g.fill(x, y, x + w, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + h, 0xFF373737);
        g.fill(x + 1, y + h - 1, x + w, y + h, 0xFFFFFFFF);
        g.fill(x + w - 1, y + 1, x + w, y + h, 0xFFFFFFFF);
    }

    private static void scaledItem(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float scale) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale);
        g.fakeItem(stack, 0, 0);
        pose.popMatrix();
    }

    private void storagePanel(GuiGraphicsExtractor g) {
        frame(g, STORAGE_W, STORAGE_H);
        for (int i = 0; i < 9; i++)
            slotFrame(g, leftPos + AlchemyStandMenu.STORAGE_X + i % 3 * 18, topPos + AlchemyStandMenu.STORAGE_Y + i / 3 * 18);
    }

    private List<AlchemyNotebook.Entry> entries() {
        return AlchemyNotebook.log(alchemy.notebook()).entries();
    }

    private void chainPanel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        frame(g, CHAIN_W, CHAIN_H);
        slotFrame(g, leftPos + AlchemyStandMenu.NOTEBOOK_X, topPos + AlchemyStandMenu.NOTEBOOK_Y);
        var entries = entries();
        var target = alchemy.chainTarget();
        for (int cell = 0; cell < COLUMNS * ROWS; cell++) {
            int x = leftPos + GRID_X + cell % COLUMNS * CELL, y = topPos + GRID_Y + cell / COLUMNS * CELL;
            slotFrame(g, x, y);
            int index = scroll * COLUMNS + cell;
            if (index >= entries.size()) continue;
            var entry = entries.get(index);
            var stack = entry.stack();
            g.fakeItem(stack, x, y);
            if (!entry.recorded()) g.fill(x, y, x + 16, y + 16, 0xA08B8B8B);
            if (!target.isEmpty() && ItemStack.isSameItemSameComponents(stack, target)) g.outline(x - 2, y - 2, 20, 20, 0xFFF2C94C);
            else if (inside(mouseX, mouseY, x, y, 16, 16)) g.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
        }
        int current = alchemy.chainStepIndex();
        boolean running = alchemy.batchesLeft() > 0;
        for (int i = 0; i < AlchemyStandMenu.STEP_COUNT; i++) {
            var ingredient = alchemy.chainStep(i);
            if (ingredient.isEmpty()) break;
            int x = leftPos + STEPS_X + i * STEP_W, y = topPos + STEPS_Y;
            sunken(g, x - 1, y - 1, 14, 14);
            scaledItem(g, ingredient, x, y, 0.75f);
            if (running && i < current) g.fill(x - 1, y - 1, x + 13, y + 13, 0x8040A040);
            if (running && i == current) g.outline(x - 2, y - 2, 16, 16, 0xFFF2C94C);
        }
        button(g, LESS_X, 10, Component.literal("-"), mouseX, mouseY, !running);
        button(g, MORE_X, 10, Component.literal("+"), mouseX, mouseY, !running);
        button(g, START_X, 38, Component.translatable(running ? "gui.meow_alchemy.chain.stop" : "gui.meow_alchemy.chain.start"),
            mouseX, mouseY, running || !target.isEmpty());
    }

    private void button(GuiGraphicsExtractor g, int rx, int w, Component label, int mouseX, int mouseY, boolean enabled) {
        int x = leftPos + rx, y = topPos + CONTROLS_Y;
        boolean hover = enabled && inside(mouseX, mouseY, x, y, w, BUTTON_H);
        g.fill(x, y, x + w, y + BUTTON_H, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + BUTTON_H - 1, !enabled ? 0xFF6F6F6F : hover ? 0xFF8C96C8 : 0xFF8B8B8B);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, enabled ? 0xFFDADADA : 0xFF8B8B8B);
        g.text(font, label, x + (w - font.width(label)) / 2, y + 2, enabled ? 0xFFFFFFFF : 0xFFA0A0A0, true);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        if (open(AlchemyStandMenu.PANEL_STORAGE))
            g.text(font, Component.translatable("gui.meow_alchemy.tab.storage"), AlchemyStandMenu.STORAGE_X - 1, PANEL_Y + 6, 0xFF404040, false);
        if (!open(AlchemyStandMenu.PANEL_CHAIN)) return;
        g.text(font, Component.translatable("gui.meow_alchemy.tab.chain"), GRID_X, PANEL_Y + 6, 0xFF404040, false);
        if (alchemy.notebook().isEmpty()) small(g, Component.translatable("gui.meow_alchemy.chain.no_notebook"), GRID_X, GRID_Y - 8, 0xFF404040);
        else if (entries().isEmpty()) small(g, Component.translatable("gui.meow_alchemy.chain.empty"), GRID_X, GRID_Y - 8, 0xFF404040);
        var batches = Component.literal(String.valueOf(alchemy.batchesLeft() > 0 ? alchemy.batchesLeft() : alchemy.batches()));
        g.text(font, batches, LESS_X + 10 + (MORE_X - LESS_X - 10 - font.width(batches)) / 2, CONTROLS_Y + 2, 0xFF404040, false);
        var status = statusText();
        if (status != null) small(g, status, STEPS_X, STATUS_Y, statusColor());
    }

    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(0.75f);
        g.text(font, text, 0, 0, color, false);
        pose.popMatrix();
    }

    private Component statusText() {
        int status = alchemy.chainStatus();
        String key = switch (status) {
            case AlchemyChain.RUNNING -> "running";
            case AlchemyChain.NO_WATER -> "no_water";
            case AlchemyChain.MISSING -> "missing";
            case AlchemyChain.FULL -> "full";
            case AlchemyChain.NO_FUEL -> "no_fuel";
            case AlchemyChain.WRONG_BOTTLES -> "wrong";
            case AlchemyChain.INGREDIENT_BUSY -> "busy";
            case AlchemyChain.NO_PATH -> "no_path";
            case AlchemyChain.NO_STORAGE -> "no_storage";
            case AlchemyChain.DONE -> "done";
            default -> alchemy.chainTarget().isEmpty() ? "pick" : "ready";
        };
        if (status == AlchemyChain.MISSING) {
            var item = alchemy.chainStep(alchemy.chainStepIndex());
            return Component.translatable("gui.meow_alchemy.chain.status.missing", item.getHoverName());
        }
        return Component.translatable("gui.meow_alchemy.chain.status." + key);
    }

    private int statusColor() {
        return switch (alchemy.chainStatus()) {
            case AlchemyChain.RUNNING, AlchemyChain.IDLE -> 0xFF404040;
            case AlchemyChain.DONE -> 0xFF2A7A2A;
            default -> 0xFFA03030;
        };
    }

    /** A potion poured onto a bottle sits as a small icon in the bottle's lower right corner. */
    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        super.extractSlot(g, slot, mouseX, mouseY);
        if (slot.index >= 3) return;
        var addition = alchemy.addition(slot.index);
        if (!addition.isEmpty()) scaledItem(g, addition, slot.x + 8, slot.y + 8, 0.5f);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        List<Component> lines = new ArrayList<>();
        for (var plan : StandPlan.values()) {
            if (!inBadge(plan.ordinal(), mouseX, mouseY)) continue;
            var name = Component.translatable(plan.item().getDescriptionId());
            if (alchemy.has(plan)) {
                lines.add(Component.translatable("gui.meow_alchemy.plan.installed", name));
                lines.add(hint(Component.translatable(plan.item().getDescriptionId() + ".hint")));
                lines.add(hint(Component.translatable("gui.meow_alchemy.plan.remove")));
            } else {
                lines.add(Component.translatable("gui.meow_alchemy.plan.empty", name));
                lines.add(hint(Component.translatable("gui.meow_alchemy.plan.insert")));
            }
        }
        if (alchemy.has(StandPlan.STORAGE) && inTab(0, mouseX, mouseY)) lines.add(Component.translatable("gui.meow_alchemy.tab.storage"));
        if (alchemy.has(StandPlan.CHAIN) && inTab(1, mouseX, mouseY)) lines.add(Component.translatable("gui.meow_alchemy.tab.chain"));
        if (open(AlchemyStandMenu.PANEL_CHAIN)) chainTooltip(lines, mouseX, mouseY);
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    private void chainTooltip(List<Component> lines, int mouseX, int mouseY) {
        int entry = entryAt(mouseX, mouseY);
        if (entry >= 0) {
            var e = entries().get(entry);
            lines.add(e.stack().getHoverName());
            if (e.recorded()) lines.add(hint(Component.translatable("gui.meow_alchemy.chain.pick")));
            else lines.add(hint(Component.translatable("gui.meow_alchemy.chain.progress", e.count(), e.needed())));
            return;
        }
        for (int i = 0; i < AlchemyStandMenu.STEP_COUNT; i++) {
            var ingredient = alchemy.chainStep(i);
            if (ingredient.isEmpty()) break;
            if (inside(mouseX, mouseY, leftPos + STEPS_X + i * STEP_W - 1, topPos + STEPS_Y - 1, 14, 14))
                lines.add(Component.translatable("gui.meow_alchemy.chain.step", i + 1, ingredient.getHoverName()));
        }
        if (inside(mouseX, mouseY, leftPos + LESS_X, topPos + CONTROLS_Y, MORE_X + 10 - LESS_X, BUTTON_H))
            lines.add(Component.translatable("gui.meow_alchemy.chain.batches"));
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        var lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot == null || hoveredSlot.index >= 3) return lines;
        var addition = alchemy.addition(hoveredSlot.index);
        if (addition.isEmpty()) return lines;
        lines = new ArrayList<>(lines);
        lines.add(Component.translatable("gui.meow_alchemy.mix.added", addition.getHoverName()).withStyle(ChatFormatting.GOLD));
        lines.add(hint(Component.translatable("gui.meow_alchemy.mix.hint")));
        return lines;
    }

    private int entryAt(double mx, double my) {
        for (int cell = 0; cell < COLUMNS * ROWS; cell++) {
            int index = scroll * COLUMNS + cell;
            if (index >= entries().size()) break;
            if (inside(mx, my, leftPos + GRID_X + cell % COLUMNS * CELL, topPos + GRID_Y + cell / COLUMNS * CELL, 16, 16)) return index;
        }
        return -1;
    }

    private void press(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (var plan : StandPlan.values()) {
                if (inBadge(plan.ordinal(), event.x(), event.y())) {
                    press(plan.ordinal());
                    return true;
                }
            }
            for (int i = 0; i < 2; i++) {
                var plan = i == 0 ? StandPlan.STORAGE : StandPlan.CHAIN;
                int panel = i == 0 ? AlchemyStandMenu.PANEL_STORAGE : AlchemyStandMenu.PANEL_CHAIN;
                if (alchemy.has(plan) && inTab(i, event.x(), event.y())) {
                    alchemy.panel = alchemy.panel == panel ? AlchemyStandMenu.PANEL_NONE : panel;
                    return true;
                }
            }
            if (open(AlchemyStandMenu.PANEL_CHAIN) && chainClick(event.x(), event.y())) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean chainClick(double mx, double my) {
        int entry = entryAt(mx, my);
        if (entry >= 0) {
            press(AlchemyStandMenu.FIRST_ENTRY + entry);
            return true;
        }
        int y = topPos + CONTROLS_Y;
        if (inside(mx, my, leftPos + LESS_X, y, 10, BUTTON_H)) press(AlchemyStandMenu.BATCH_LESS);
        else if (inside(mx, my, leftPos + MORE_X, y, 10, BUTTON_H)) press(AlchemyStandMenu.BATCH_MORE);
        else if (inside(mx, my, leftPos + START_X, y, 38, BUTTON_H)) press(AlchemyStandMenu.START_STOP);
        else return false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (open(AlchemyStandMenu.PANEL_CHAIN) && inside(x, y, leftPos + PANEL_X, topPos + PANEL_Y, CHAIN_W, CHAIN_H)) {
            int rows = (entries().size() + COLUMNS - 1) / COLUMNS;
            scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, rows - ROWS));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        if (open(AlchemyStandMenu.PANEL_STORAGE) && inside(mx, my, xo + PANEL_X, yo + PANEL_Y, STORAGE_W, STORAGE_H)) return false;
        if (open(AlchemyStandMenu.PANEL_CHAIN) && inside(mx, my, xo + PANEL_X, yo + PANEL_Y, CHAIN_W, CHAIN_H)) return false;
        for (int i = 0; i < TAB_Y.length; i++) if (inTab(i, mx, my)) return false;
        return super.hasClickedOutside(mx, my, xo, yo);
    }

    private boolean inBadge(int index, double mx, double my) {
        return inside(mx, my, leftPos + BADGE_X + index * BADGE_STEP, topPos + BADGE_Y, BADGE, BADGE);
    }

    private boolean inTab(int index, double mx, double my) {
        return inside(mx, my, leftPos + TAB_X, topPos + TAB_Y[index], TAB_W, TAB_H);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static Component hint(Component text) {
        return text.copy().withStyle(ChatFormatting.GRAY);
    }
}
