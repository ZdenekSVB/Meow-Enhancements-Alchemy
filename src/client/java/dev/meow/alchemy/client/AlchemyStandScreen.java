package dev.meow.alchemy.client;

import static dev.meow.alchemy.client.gui.StoneGui.*;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meow.alchemy.AlchemyChain;
import dev.meow.alchemy.AlchemyNotebook;
import dev.meow.alchemy.AlchemyStandMenu;
import dev.meow.alchemy.StandPlan;
import dev.meow.alchemy.client.gui.StoneGui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The brewing stand built like the Fletching Table ("GUI V-D S-C L-A"): tabs Brewing, Storage and Chain on the
 * left, Storage and Chain locked behind a padlock until their plan is put in, the three passive plans in sockets
 * beside the stand, and a note on the right with the result of the next round or the Chain's route.
 */
public class AlchemyStandScreen extends AbstractContainerScreen<AlchemyStandMenu> implements dev.meow.alchemy.client.gui.ExtraAreas, dev.meow.alchemy.client.gui.SnapPoints {
    private static final int TABS = 3;
    /** Chain page parts, relative to the window. */
    private static final int GRID_X = 45, GRID_Y = 23, CELL = 20, COLUMNS = 4, ROWS = 3;
    private static final int CONTROLS_Y = 88, LESS_X = 45, MORE_X = 79, START_X = 101, START_W = 40, BUTTON_H = 12;
    private static final int STATUS_Y = 108;
    private static final int NOTE_ROW = 12;

    private final AlchemyStandMenu alchemy;
    private int scroll;
    /** Made on first use: item components are not bound yet when client classes load. */
    private static List<ItemStack> tabIcons, ingredients, bottles;

    public AlchemyStandScreen(AlchemyStandMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.alchemy = menu;
        inventoryLabelY = INVENTORY_LABEL_Y;
    }

    private static List<ItemStack> tabIcons() {
        if (tabIcons == null) tabIcons = List.of(new ItemStack(Items.BREWING_STAND), new ItemStack(Items.BARREL), new ItemStack(AlchemyNotebook.ITEM));
        return tabIcons;
    }

    private static ItemStack ingredientGhost() {
        if (ingredients == null) ingredients = List.of(new ItemStack(Items.NETHER_WART), new ItemStack(Items.GLOWSTONE_DUST),
            new ItemStack(Items.REDSTONE), new ItemStack(Items.GUNPOWDER));
        return cycle(ingredients);
    }

    private static ItemStack bottleGhost() {
        if (bottles == null) bottles = List.of(new ItemStack(Items.POTION), new ItemStack(Items.SPLASH_POTION), new ItemStack(Items.LINGERING_POTION));
        return cycle(bottles);
    }

    private static final String[] TAB_KEYS = {"brew", "storage", "chain"};

    /** The plan a tab needs, or null. */
    private static StandPlan tabPlan(int tab) {
        return tab == AlchemyStandMenu.TAB_STORAGE ? StandPlan.STORAGE : tab == AlchemyStandMenu.TAB_CHAIN ? StandPlan.CHAIN : null;
    }

    private boolean locked(int tab) {
        var plan = tabPlan(tab);
        return plan != null && !alchemy.has(plan);
    }

    private boolean page(int tab) { return alchemy.tab == tab && !locked(tab); }

    // ---------- drawing ----------

    @Override
    protected void extractLabels(GuiGraphicsExtractor g) {
        title(g, font, Component.empty().append(title).append(" · ").append(Component.translatable("gui.meow_alchemy.tab." + TAB_KEYS[alchemy.tab])));
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int mouseX = g.mouseX(), mouseY = g.mouseY();
        int x = leftPos, y = topPos;
        for (int i = 0; i < TABS; i++) if (i != alchemy.tab) drawTab(g, i, mouseX, mouseY);
        window(g, x, y, menu.slots, AlchemyStandMenu.FIRST_INVENTORY, AlchemyStandMenu.INVENTORY_END);
        drawTab(g, alchemy.tab, mouseX, mouseY);
        if (locked(alchemy.tab)) lockedPage(g, mouseX, mouseY);
        else switch (alchemy.tab) {
            case AlchemyStandMenu.TAB_STORAGE -> storagePage(g);
            case AlchemyStandMenu.TAB_CHAIN -> chainPage(g, mouseX, mouseY);
            default -> brewPage(g, mouseX, mouseY);
        }
    }

    private void drawTab(GuiGraphicsExtractor g, int tab, int mouseX, int mouseY) {
        var plan = tabPlan(tab);
        var lockedBy = locked(tab) ? new ItemStack(plan.item()) : ItemStack.EMPTY;
        StoneGui.tab(g, font, leftPos, topPos, tab, tabIcons().get(tab), Component.translatable("gui.meow_alchemy.tab." + TAB_KEYS[tab]),
            alchemy.tab == tab, overTab(leftPos, topPos, tab, mouseX, mouseY), lockedBy);
    }

    private void brewPage(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        boolean bottles = false;
        for (int i = 0; i < 3; i++) bottles |= menu.getSlot(i).hasItem();
        var fuelSlot = menu.getSlot(4);
        boolean needFuel = bottles && menu.getSlot(AlchemyStandMenu.INGREDIENT).hasItem() && !fuelSlot.hasItem() && alchemy.getFuel() <= 0;
        socket(g, x + fuelSlot.x, y + fuelSlot.y, needFuel);
        if (!fuelSlot.hasItem()) ghost(g, new ItemStack(Items.BLAZE_POWDER), x + fuelSlot.x, y + fuelSlot.y);
        bar(g, x + fuelSlot.x, y + fuelSlot.y + 19, 16, 3, alchemy.getFuel() / (float) Math.max(1, alchemy.getTotalFuel()), 0xFFE0962E);
        var ingredient = menu.getSlot(AlchemyStandMenu.INGREDIENT);
        socket(g, x + ingredient.x, y + ingredient.y, false);
        if (!ingredient.hasItem()) ghost(g, ingredientGhost(), x + ingredient.x, y + ingredient.y);
        // The brewing arrow fills from the ingredient down to the bottles.
        int ax = x + ingredient.x + 6, ay = y + ingredient.y + 20;
        int ticks = alchemy.getBrewingTicks(), total = Math.max(1, alchemy.getTotalBrewingTicks());
        bar(g, ax, ay, 4, 22, 0, INK);
        if (ticks > 0) { int fill = Math.round(22 * (1 - ticks / (float) total)); g.fill(ax, ay, ax + 4, ay + fill, AMETHYST); }
        g.fill(ax - 2, ay + 22, ax + 6, ay + 24, ticks > 0 ? AMETHYST : 0x40000000);
        g.fill(ax, ay + 24, ax + 4, ay + 26, ticks > 0 ? AMETHYST : 0x40000000);
        for (int i = 0; i < 3; i++) {
            var slot = menu.getSlot(i);
            socket(g, x + slot.x, y + slot.y, false);
            if (!slot.hasItem()) ghost(g, bottleGhost(), x + slot.x, y + slot.y);
        }
        for (int i = 0; i < AlchemyStandMenu.PASSIVE.length; i++) {
            var plan = AlchemyStandMenu.PASSIVE[i];
            int px = x + AlchemyStandMenu.PLAN_X, py = y + AlchemyStandMenu.PLAN_Y + i * AlchemyStandMenu.PLAN_STEP;
            socket(g, px, py, false);
            if (alchemy.has(plan)) g.fakeItem(new ItemStack(plan.item()), px, py);
            else ghost(g, new ItemStack(plan.item()), px, py);
            if (inside(mouseX, mouseY, px, py, 16, 16)) g.fill(px, py, px + 16, py + 16, 0x50FFFFFF);
        }
        brewNote(g);
    }

    /** The result of the next round and what the installed plans do. */
    private void brewNote(GuiGraphicsExtractor g) {
        var result = alchemy.preview();
        List<StandPlan> plans = new ArrayList<>();
        for (var plan : AlchemyStandMenu.PASSIVE) if (alchemy.has(plan)) plans.add(plan);
        if (result.isEmpty() && plans.isEmpty()) return;
        int x = leftPos + NOTE_X, y = topPos + NOTE_Y;
        int h = 8 + (result.isEmpty() ? 0 : 22) + plans.size() * NOTE_ROW + 2;
        note(g, x, y, h);
        int row = y + 5;
        if (!result.isEmpty()) {
            g.fakeItem(result, x + 5, row);
            wrapped(g, font, result.getHoverName(), x + 24, row + (font.width(result.getHoverName()) * 0.75f > NOTE_W - 28 ? 0 : 4), NOTE_W - 28, NOTE_INK);
            row += 22;
        }
        for (var plan : plans) {
            scaledItem(g, new ItemStack(plan.item()), x + 5, row - 1, 0.625f);
            small(g, font, Component.translatable("gui.meow_alchemy.note." + plan.id), x + 18, row + 2, NOTE_INK);
            row += NOTE_ROW;
        }
    }

    private void storagePage(GuiGraphicsExtractor g) {
        for (int i = 0; i < 9; i++) {
            var slot = menu.getSlot(AlchemyStandMenu.FIRST_STORAGE + i);
            socket(g, leftPos + slot.x, topPos + slot.y, false);
        }
    }

    private void lockedPage(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        var plan = tabPlan(alchemy.tab);
        int x = leftPos, y = topPos;
        lock(g, x + BX + 70, y + BY + 12);
        int px = x + AlchemyStandMenu.LOCK_PLAN_X, py = y + AlchemyStandMenu.LOCK_PLAN_Y;
        socket(g, px, py, false);
        ghost(g, new ItemStack(plan.item()), px, py);
        if (inside(mouseX, mouseY, px, py, 16, 16)) g.fill(px, py, px + 16, py + 16, 0x50FFFFFF);
        centred(g, font, Component.translatable("gui.meow_alchemy.plan.locked"), x + BX + BOARD_W / 2, py + 21, INK);
        var lines = font.split(Component.translatable(plan.item().getDescriptionId() + ".hint"), 190);
        for (int i = 0; i < lines.size(); i++) {
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x + BX + BOARD_W / 2f - font.width(lines.get(i)) * 0.375f, py + 30 + i * 7);
            pose.scale(0.75f);
            g.text(font, lines.get(i), 0, 0, FAINT, false);
            pose.popMatrix();
        }
    }

    private List<AlchemyNotebook.Entry> entries() {
        return AlchemyNotebook.log(alchemy.notebook()).entries();
    }

    private void chainPage(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        var notebook = menu.getSlot(AlchemyStandMenu.NOTEBOOK);
        socket(g, x + notebook.x, y + notebook.y, alchemy.notebook().isEmpty());
        if (!notebook.hasItem()) ghost(g, new ItemStack(AlchemyNotebook.ITEM), x + notebook.x, y + notebook.y);
        var entries = entries();
        var target = alchemy.chainTarget();
        for (int cell = 0; cell < COLUMNS * ROWS; cell++) {
            int cx = x + GRID_X + cell % COLUMNS * CELL, cy = y + GRID_Y + cell / COLUMNS * CELL;
            socket(g, cx, cy, false);
            int index = scroll * COLUMNS + cell;
            if (index >= entries.size()) continue;
            var entry = entries.get(index);
            g.fakeItem(entry.stack(), cx, cy);
            if (!entry.recorded()) g.fill(cx, cy, cx + 16, cy + 16, 0xA0000000 | (SOCKET & 0xFFFFFF));
            if (!target.isEmpty() && ItemStack.isSameItemSameComponents(entry.stack(), target)) g.outline(cx - 2, cy - 2, 20, 20, 0xFFE0B23A);
            else if (inside(mouseX, mouseY, cx, cy, 16, 16)) g.fill(cx, cy, cx + 16, cy + 16, 0x50FFFFFF);
        }
        boolean running = alchemy.batchesLeft() > 0;
        button(g, font, x + LESS_X, y + CONTROLS_Y, 12, BUTTON_H, Component.literal("-"), false,
            inside(mouseX, mouseY, x + LESS_X, y + CONTROLS_Y, 12, BUTTON_H), !running);
        button(g, font, x + MORE_X, y + CONTROLS_Y, 12, BUTTON_H, Component.literal("+"), false,
            inside(mouseX, mouseY, x + MORE_X, y + CONTROLS_Y, 12, BUTTON_H), !running);
        var batches = Component.literal(String.valueOf(running ? alchemy.batchesLeft() : alchemy.batches()));
        g.text(font, batches, x + LESS_X + 12 + (MORE_X - LESS_X - 12 - font.width(batches)) / 2, y + CONTROLS_Y + 2, INK, false);
        button(g, font, x + START_X, y + CONTROLS_Y, START_W, BUTTON_H,
            Component.translatable(running ? "gui.meow_alchemy.chain.stop" : "gui.meow_alchemy.chain.start"), running,
            inside(mouseX, mouseY, x + START_X, y + CONTROLS_Y, START_W, BUTTON_H), running || !target.isEmpty());
        Component hint = alchemy.notebook().isEmpty() ? Component.translatable("gui.meow_alchemy.chain.no_notebook")
            : entries.isEmpty() ? Component.translatable("gui.meow_alchemy.chain.empty") : statusText();
        small(g, font, hint, x + 15, y + STATUS_Y, alchemy.notebook().isEmpty() || entries.isEmpty() ? INK : statusColor());
        chainNote(g);
    }

    /** The Chain's target and its route from water, the current step marked. */
    private void chainNote(GuiGraphicsExtractor g) {
        var target = alchemy.chainTarget();
        if (target.isEmpty()) return;
        int steps = 0;
        while (steps < AlchemyStandMenu.STEP_COUNT && !alchemy.chainStep(steps).isEmpty()) steps++;
        int x = leftPos + NOTE_X, y = topPos + NOTE_Y, h = 30 + steps * NOTE_ROW;
        note(g, x, y, h);
        g.fakeItem(target, x + 5, y + 5);
        wrapped(g, font, target.getHoverName(), x + 24, y + (font.width(target.getHoverName()) * 0.75f > NOTE_W - 28 ? 5 : 9), NOTE_W - 28, NOTE_INK);
        boolean running = alchemy.batchesLeft() > 0;
        int current = alchemy.chainStepIndex();
        for (int i = 0; i < steps; i++) {
            int row = y + 27 + i * NOTE_ROW;
            var ingredient = alchemy.chainStep(i);
            int color = running && i == current ? AMETHYST : running && i < current ? GREEN : NOTE_INK;
            scaledItem(g, ingredient, x + 5, row - 1, 0.625f);
            small(g, font, clip(font, Component.literal((i + 1) + " · ").append(ingredient.getHoverName()), (int) ((NOTE_W - 22) / 0.75f)),
                x + 18, row + 2, color);
        }
    }

    private Component statusText() {
        int status = alchemy.chainStatus();
        if (status == AlchemyChain.MISSING)
            return Component.translatable("gui.meow_alchemy.chain.status.missing", alchemy.chainStep(alchemy.chainStepIndex()).getHoverName());
        String key = switch (status) {
            case AlchemyChain.RUNNING -> "running";
            case AlchemyChain.NO_WATER -> "no_water";
            case AlchemyChain.FULL -> "full";
            case AlchemyChain.NO_FUEL -> "no_fuel";
            case AlchemyChain.WRONG_BOTTLES -> "wrong";
            case AlchemyChain.INGREDIENT_BUSY -> "busy";
            case AlchemyChain.NO_PATH -> "no_path";
            case AlchemyChain.NO_STORAGE -> "no_storage";
            case AlchemyChain.DONE -> "done";
            default -> alchemy.chainTarget().isEmpty() ? "pick" : "ready";
        };
        return Component.translatable("gui.meow_alchemy.chain.status." + key);
    }

    private int statusColor() {
        return switch (alchemy.chainStatus()) {
            case AlchemyChain.RUNNING, AlchemyChain.IDLE -> INK;
            case AlchemyChain.DONE -> GREEN;
            default -> RED;
        };
    }

    /** A potion poured onto a bottle sits as a small icon in the bottle's lower right corner. */
    @Override
    protected void updateSlotWidgets() {
        setSlotWidgets(dev.meow.alchemy.client.gui.AlchemySlots.create(menu.slots, imageWidth, leftPos, topPos, (g, slot, x, y) -> {
            if (slot.index >= 3) return;
            var addition = alchemy.addition(slot.index);
            if (!addition.isEmpty()) scaledItem(g, addition, x + 8, y + 8, 0.5f);
        }, this::slotLines));
    }

    // ---------- tooltips ----------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int mouseX = g.mouseX(), mouseY = g.mouseY();
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < TABS; i++) {
            if (!overTab(leftPos, topPos, i, mouseX, mouseY)) continue;
            lines.add(Component.translatable("gui.meow_alchemy.tab." + TAB_KEYS[i]));
            if (locked(i)) lines.add(Component.translatable("gui.meow_alchemy.tab.locked").withStyle(ChatFormatting.RED));
        }
        if (page(AlchemyStandMenu.TAB_BREW)) {
            for (int i = 0; i < AlchemyStandMenu.PASSIVE.length; i++)
                if (inside(mouseX, mouseY, leftPos + AlchemyStandMenu.PLAN_X, topPos + AlchemyStandMenu.PLAN_Y + i * AlchemyStandMenu.PLAN_STEP, 16, 16))
                    planTooltip(lines, AlchemyStandMenu.PASSIVE[i]);
        }
        if (locked(alchemy.tab) && inside(mouseX, mouseY, leftPos + AlchemyStandMenu.LOCK_PLAN_X, topPos + AlchemyStandMenu.LOCK_PLAN_Y, 16, 16))
            planTooltip(lines, tabPlan(alchemy.tab));
        if (page(AlchemyStandMenu.TAB_CHAIN)) chainTooltip(lines, mouseX, mouseY);
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    private void planTooltip(List<Component> lines, StandPlan plan) {
        var name = Component.translatable(plan.item().getDescriptionId());
        lines.add(Component.translatable(alchemy.has(plan) ? "gui.meow_alchemy.plan.installed" : "gui.meow_alchemy.plan.empty", name));
        lines.add(hint(Component.translatable(plan.item().getDescriptionId() + ".hint")));
        if (!alchemy.has(plan)) lines.add(hint(Component.translatable("gui.meow_alchemy.plan.insert")));
    }

    private void chainTooltip(List<Component> lines, int mouseX, int mouseY) {
        int entry = entryAt(mouseX, mouseY);
        if (entry >= 0) {
            var e = entries().get(entry);
            lines.add(e.stack().getHoverName());
            if (e.recorded()) lines.add(hint(Component.translatable("gui.meow_alchemy.chain.pick")));
            else lines.add(hint(Component.translatable("gui.meow_alchemy.chain.progress", e.count(), e.needed())));
        }
        if (inside(mouseX, mouseY, leftPos + LESS_X, topPos + CONTROLS_Y, MORE_X + 12 - LESS_X, BUTTON_H))
            lines.add(Component.translatable("gui.meow_alchemy.chain.batches"));
    }

    /** A bottle with a potion poured onto it says so in its tooltip. */
    private List<Component> slotLines(Slot slot, ItemStack stack, List<Component> lines) {
        if (slot.index >= 3) return lines;
        var addition = alchemy.addition(slot.index);
        if (addition.isEmpty()) return lines;
        lines.add(Component.translatable("gui.meow_alchemy.mix.added", addition.getHoverName()).withStyle(ChatFormatting.GOLD));
        lines.add(hint(Component.translatable("gui.meow_alchemy.mix.hint")));
        return lines;
    }

    private int entryAt(double mx, double my) {
        var entries = entries();
        for (int cell = 0; cell < COLUMNS * ROWS; cell++) {
            int index = scroll * COLUMNS + cell;
            if (index >= entries.size()) break;
            if (inside(mx, my, leftPos + GRID_X + cell % COLUMNS * CELL, topPos + GRID_Y + cell / COLUMNS * CELL, 16, 16)) return index;
        }
        return -1;
    }

    // ---------- input ----------

    private void press(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int i = 0; i < TABS; i++) {
                if (!overTab(leftPos, topPos, i, mx, my)) continue;
                alchemy.tab = i;
                scroll = 0;
                return true;
            }
            if (locked(alchemy.tab)) {
                if (inside(mx, my, leftPos + AlchemyStandMenu.LOCK_PLAN_X, topPos + AlchemyStandMenu.LOCK_PLAN_Y, 16, 16)) {
                    press(tabPlan(alchemy.tab).ordinal());
                    return true;
                }
            } else if (alchemy.tab == AlchemyStandMenu.TAB_BREW) {
                for (int i = 0; i < AlchemyStandMenu.PASSIVE.length; i++) {
                    if (!inside(mx, my, leftPos + AlchemyStandMenu.PLAN_X, topPos + AlchemyStandMenu.PLAN_Y + i * AlchemyStandMenu.PLAN_STEP, 16, 16)) continue;
                    press(AlchemyStandMenu.PASSIVE[i].ordinal());
                    return true;
                }
            } else if (alchemy.tab == AlchemyStandMenu.TAB_CHAIN && chainClick(mx, my)) return true;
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
        if (inside(mx, my, leftPos + LESS_X, y, 12, BUTTON_H)) press(AlchemyStandMenu.BATCH_LESS);
        else if (inside(mx, my, leftPos + MORE_X, y, 12, BUTTON_H)) press(AlchemyStandMenu.BATCH_MORE);
        else if (inside(mx, my, leftPos + START_X, y, START_W, BUTTON_H)) press(AlchemyStandMenu.START_STOP);
        else return false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (page(AlchemyStandMenu.TAB_CHAIN) && inside(x, y, leftPos + GRID_X, topPos + GRID_Y, COLUMNS * CELL, ROWS * CELL)) {
            int rows = (entries().size() + COLUMNS - 1) / COLUMNS;
            scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, rows - ROWS));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public java.util.List<net.minecraft.client.renderer.Rect2i> extraAreas() {
        int tabW = StoneGui.tabWidth(leftPos) + 3;
        return java.util.List.of(
            new net.minecraft.client.renderer.Rect2i(leftPos - tabW, StoneGui.tabY(topPos, 0), tabW, StoneGui.tabY(topPos, TABS - 1) + StoneGui.TAB_H - StoneGui.tabY(topPos, 0)),
            new net.minecraft.client.renderer.Rect2i(leftPos + NOTE_X, topPos + NOTE_Y, NOTE_W, 110));
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my) {
        int xo = leftPos, yo = topPos;
        for (int i = 0; i < TABS; i++) if (overTab(leftPos, topPos, i, mx, my)) return false;
        if (inside(mx, my, xo + NOTE_X, yo + NOTE_Y, NOTE_W, 110)) return false;
        return super.hasClickedOutside(mx, my);
    }

    private static Component hint(Component text) {
        return text.copy().withStyle(ChatFormatting.GRAY);
    }

    @Override
    public List<int[]> snapPoints() {
        var points = new java.util.ArrayList<int[]>();
        dev.meow.alchemy.client.gui.SnapPoints.tabs(points, leftPos, topPos, TABS);
        if (locked(alchemy.tab)) {
            points.add(new int[] {leftPos + AlchemyStandMenu.LOCK_PLAN_X + 8, topPos + AlchemyStandMenu.LOCK_PLAN_Y + 8});
        } else if (alchemy.tab == AlchemyStandMenu.TAB_BREW) {
            for (int i = 0; i < AlchemyStandMenu.PASSIVE.length; i++)
                points.add(new int[] {leftPos + AlchemyStandMenu.PLAN_X + 8, topPos + AlchemyStandMenu.PLAN_Y + i * AlchemyStandMenu.PLAN_STEP + 8});
        } else if (alchemy.tab == AlchemyStandMenu.TAB_CHAIN) {
            int shown = Math.min(ROWS * COLUMNS, Math.max(0, entries().size() - scroll * COLUMNS));
            for (int cell = 0; cell < shown; cell++)
                points.add(new int[] {leftPos + GRID_X + cell % COLUMNS * CELL + CELL / 2, topPos + GRID_Y + cell / COLUMNS * CELL + CELL / 2});
            int y = topPos + CONTROLS_Y + BUTTON_H / 2;
            points.add(new int[] {leftPos + LESS_X + 6, y});
            points.add(new int[] {leftPos + MORE_X + 6, y});
            points.add(new int[] {leftPos + START_X + START_W / 2, y});
        }
        return points;
    }
}
