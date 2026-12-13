package dev.meow.alchemy.client.book;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meow.alchemy.AlchemyNotebook;
import dev.meow.alchemy.StandPlan;
import dev.meow.alchemy.book.BookIndex;
import dev.meow.alchemy.book.RecipeBook;
import dev.meow.alchemy.flask.AlchemyFlask;
import dev.meow.alchemy.pouch.PotionPouch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The recipe book (item e, "Kniha O-A P-B N-B S-A R-A K-A"): an open book with the list on the left page and the
 * chosen entry on the right. Potions show the route from water as a row of icons, how many bottles the notebook
 * has counted towards the Chain, and every branch (longer, stronger, splash, lingering, other potions). Potions not
 * brewed yet are faded but their recipe is shown. The second chapter, Equipment, describes the mod's tools.
 */
public final class AlchemyBookScreen extends Screen implements dev.meow.alchemy.client.gui.SnapPoints {
    private static final int W = 292, H = 180, PAGE_W = 139, PAGE_Y = 6, PAGE_H = 168;
    private static final int LEFT_X = 6, RIGHT_X = 147;
    private static final int TAB_Y = 10, TAB_W = 62, TAB_H = 12;
    private static final int LIST_X = 8, LIST_W = 133, LIST_Y = 27, ROW = 18, ROWS = 8;
    private static final int CONTENT_X = 152, CONTENT_W = 128, CONTENT_Y = 10, CONTENT_H = 160;
    private static final int PAPER = 0xFFF3E9CF, PAPER_SHADE = 0xFFE2D4B0, INK = 0xFF3A2A10, SOFT = 0xFF7A6A4A,
        FADED = 0xFFA89D84, GREEN = 0xFF2E7D32;

    /** The Equipment chapter: lang key part and icon. */
    private record Tool(String id, ItemStack icon) {}

    private final InteractionHand hand;
    private final BookIndex index;
    private final List<Tool> tools;
    private boolean equipment;
    private int potion, tool, listScroll, contentScroll, contentHeight;
    private int left, top;
    /** Items drawn on the right page this frame: hovered for a tooltip, clicked to open their page. */
    private final List<Hit> hits = new ArrayList<>();

    private record Hit(int x, int y, ItemStack stack) {}

    /** Where the book was left ("Info Z-A"): kept until the game is closed, the potion by what it is, not by its row. */
    private record Place(boolean equipment, ItemStack potion, int tool, int listScroll, int contentScroll) {}

    private static Place last;

    public AlchemyBookScreen(InteractionHand hand, List<RecipeBook.Step> steps) {
        super(Component.translatable("gui.meow_alchemy.book"));
        this.hand = hand;
        this.index = new BookIndex(steps);
        this.tools = List.of(
            new Tool("pouch", new ItemStack(PotionPouch.LEATHER)),
            new Tool("flask", new ItemStack(AlchemyFlask.ITEM)),
            new Tool("cauldron", new ItemStack(Items.CAULDRON)),
            new Tool("kettle", new ItemStack(Items.CAMPFIRE)),
            new Tool("coating", new ItemStack(Items.IRON_SWORD)),
            new Tool("potent", new ItemStack(Items.DRAGON_BREATH)),
            new Tool("censer", new ItemStack(dev.meow.alchemy.censer.Censer.ITEM)),
            new Tool("plans", new ItemStack(StandPlan.STORAGE.item())),
            new Tool("notebook", new ItemStack(AlchemyNotebook.ITEM)));
        restore();
    }

    /** Opens where the book was closed: the same chapter, entry and scrolling. */
    private void restore() {
        if (last == null) return;
        equipment = last.equipment();
        tool = Math.clamp(last.tool(), 0, tools.size() - 1);
        int page = last.potion().isEmpty() ? -1 : index.pageOf(last.potion());
        potion = Math.max(0, page);
        listScroll = Math.clamp(last.listScroll(), 0, Math.max(0, size() - ROWS));
        // The page may have grown shorter (fewer branches): the scrolling is clamped once it is drawn.
        contentScroll = page < 0 && !equipment ? 0 : Math.max(0, last.contentScroll());
    }

    @Override
    public void removed() {
        var page = index.pages().isEmpty() ? ItemStack.EMPTY : index.pages().get(potion).potion();
        last = new Place(equipment, page.copy(), tool, listScroll, contentScroll);
        super.removed();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    private ItemStack notebook() {
        return minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getItemInHand(hand);
    }

    private AlchemyNotebook.BrewLog log() {
        var notebook = notebook();
        return notebook.is(AlchemyNotebook.ITEM) ? AlchemyNotebook.log(notebook) : AlchemyNotebook.BrewLog.EMPTY;
    }

    @Override
    public void tick() {
        if (!notebook().is(AlchemyNotebook.ITEM)) onClose();
    }

    private int size() { return equipment ? tools.size() : index.pages().size(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int mouseX = g.mouseX(), mouseY = g.mouseY();
        hits.clear();
        book(g);
        tabs(g, mouseX, mouseY);
        list(g, mouseX, mouseY);
        g.enableScissor(left + RIGHT_X, top + CONTENT_Y - 2, left + RIGHT_X + PAGE_W, top + CONTENT_Y + CONTENT_H);
        int y = top + CONTENT_Y - contentScroll;
        int end;
        if (equipment) end = toolPage(g, tools.get(tool), y);
        else if (index.pages().isEmpty()) end = text(g, Component.translatable("gui.meow_alchemy.book.none"), left + CONTENT_X, y, CONTENT_W, SOFT);
        else end = potionPage(g, index.pages().get(potion), y);
        g.disableScissor();
        contentHeight = end + contentScroll - (top + CONTENT_Y);
        contentScroll = Math.min(contentScroll, Math.max(0, contentHeight - CONTENT_H));
        scrollbar(g, left + RIGHT_X + PAGE_W - 4, top + CONTENT_Y, CONTENT_H, contentScroll, Math.max(0, contentHeight - CONTENT_H), CONTENT_H);
        if (inContent(mouseX, mouseY)) {
            for (var hit : hits) {
                if (inside(mouseX, mouseY, hit.x(), hit.y(), 16, 16)) {
                    g.setTooltipForNextFrame(font, hit.stack(), mouseX, mouseY);
                    break;
                }
            }
        }
    }

    private void book(GuiGraphicsExtractor g) {
        g.fill(left, top, left + W, top + H, 0xFF2B1A0C);
        g.fill(left + 1, top + 1, left + W - 1, top + H - 1, 0xFF6B4423);
        g.fill(left + 3, top + 3, left + W - 3, top + H - 3, 0xFF7E5230);
        for (int x : new int[]{LEFT_X, RIGHT_X}) g.fill(left + x, top + PAGE_Y, left + x + PAGE_W, top + PAGE_Y + PAGE_H, PAPER);
        g.fill(left + LEFT_X + PAGE_W - 3, top + PAGE_Y, left + LEFT_X + PAGE_W, top + PAGE_Y + PAGE_H, PAPER_SHADE);
        g.fill(left + RIGHT_X, top + PAGE_Y, left + RIGHT_X + 3, top + PAGE_Y + PAGE_H, PAPER_SHADE);
        g.fill(left + LEFT_X + PAGE_W, top + PAGE_Y - 1, left + RIGHT_X, top + PAGE_Y + PAGE_H + 1, 0xFF4A2E15);
    }

    private void tabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (int tab = 0; tab < 2; tab++) {
            int x = left + tabX(tab), y = top + TAB_Y;
            boolean open = equipment == (tab == 1);
            if (open) {
                g.fill(x, y, x + TAB_W, y + TAB_H, 0xFF8B6B3A);
                g.fill(x + 1, y + 1, x + TAB_W - 1, y + TAB_H, 0xFFE6D3A8);
            } else if (inside(mouseX, mouseY, x, y, TAB_W, TAB_H)) {
                g.fill(x, y, x + TAB_W, y + TAB_H, 0x20000000);
            }
            var label = Component.translatable(tab == 0 ? "gui.meow_alchemy.book.potions" : "gui.meow_alchemy.book.equipment");
            g.text(font, label, x + (TAB_W - font.width(label)) / 2, y + 2, open ? INK : SOFT, false);
        }
        g.fill(left + LIST_X, top + LIST_Y - 2, left + LIST_X + LIST_W, top + LIST_Y - 1, 0xFFD8C9A3);
    }

    private static int tabX(int tab) { return 10 + tab * (TAB_W + 4); }

    private void list(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        var log = log();
        int selected = equipment ? tool : potion;
        for (int row = 0; row < ROWS; row++) {
            int i = listScroll + row;
            if (i >= size()) break;
            int x = left + LIST_X, y = top + LIST_Y + row * ROW;
            if (i == selected) g.fill(x, y, x + LIST_W, y + ROW, 0x40C08030);
            else if (inside(mouseX, mouseY, x, y, LIST_W, ROW)) g.fill(x, y, x + LIST_W, y + ROW, 0x18000000);
            ItemStack icon;
            Component name;
            boolean faded = false;
            if (equipment) {
                icon = tools.get(i).icon();
                name = Component.translatable("gui.meow_alchemy.book.tool." + tools.get(i).id());
            } else {
                var page = index.pages().get(i);
                icon = page.potion();
                name = shortName(icon);
                faded = !BookIndex.brewed(log, page);
            }
            g.item(icon, x + 2, y + 1);
            if (faded) g.fill(x + 2, y + 1, x + 18, y + 17, 0x99F3E9CF);
            var shown = fit(name, LIST_W - 26);
            g.text(font, shown, x + 22, y + 5, faded ? FADED : INK, false);
            if (!shown.equals(name.getString()) && inside(mouseX, mouseY, x, y, LIST_W, ROW))
                g.setTooltipForNextFrame(font, name, mouseX, mouseY);
        }
        scrollbar(g, left + LIST_X + LIST_W + 1, top + LIST_Y, ROWS * ROW, listScroll, Math.max(0, size() - ROWS), ROWS);
    }

    private void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, int at, int max, int visible) {
        if (max <= 0) return;
        int thumb = Math.max(8, h * visible / (visible + max));
        int ty = y + (h - thumb) * at / max;
        g.fill(x, y, x + 2, y + h, 0x30000000);
        g.fill(x, ty, x + 2, ty + thumb, 0xFF8B6B3A);
    }

    private int potionPage(GuiGraphicsExtractor g, BookIndex.Page page, int y) {
        int x = left + CONTENT_X;
        var log = log();
        y = header(g, page.potion(), page.potion().getHoverName(), x, y);

        g.text(font, Component.translatable("gui.meow_alchemy.book.path"), x, y, SOFT, false);
        y += 11;
        item(g, page.states().getFirst(), x, y);
        int fx = x + 16;
        for (int i = 0; i < page.reagents().size(); i++) {
            if (fx + 46 > x + CONTENT_W) {
                fx = x + 8;
                y += 18;
            }
            g.text(font, "+", fx + 1, y + 4, SOFT, false);
            item(g, page.reagents().get(i), fx + 7, y);
            g.text(font, "→", fx + 24, y + 4, SOFT, false);
            item(g, page.states().get(i + 1), fx + 30, y);
            fx += 46;
        }
        y += 22;

        int count = BookIndex.count(log, page.potion()), needed = AlchemyNotebook.threshold(page.potion());
        if (count >= needed) {
            g.text(font, Component.translatable("gui.meow_alchemy.book.recorded"), x, y, GREEN, false);
            y += 12;
        } else {
            g.text(font, Component.translatable("gui.meow_alchemy.book.brewed", count, needed), x, y, INK, false);
            y += 10;
            g.fill(x, y, x + 82, y + 5, 0xFF555555);
            g.fill(x + 1, y + 1, x + 1 + 80 * count / needed, y + 4, 0xFF55AA55);
            y += 7;
            y = text(g, Component.translatable("gui.meow_alchemy.book.chain_hint"), x, y, CONTENT_W, SOFT);
        }
        y += 6;

        if (page.branches().isEmpty()) return y;
        g.text(font, Component.translatable("gui.meow_alchemy.book.branches"), x, y, SOFT, false);
        y += 11;
        for (var branch : page.branches()) {
            var step = branch.step();
            item(g, step.from(), x, y);
            item(g, step.reagent(), x + 16, y);
            g.text(font, "→", x + 33, y + 4, SOFT, false);
            item(g, step.to(), x + 40, y);
            var label = branch.kind() == BookIndex.Kind.OTHER ? shortName(step.to())
                : Component.translatable("gui.meow_alchemy.book.kind." + branch.kind().name().toLowerCase(java.util.Locale.ROOT));
            g.text(font, fit(label, CONTENT_W - 59), x + 59, y, INK, false);
            int got = BookIndex.count(log, step.to()), need = AlchemyNotebook.threshold(step.to());
            var tally = got >= need ? Component.literal("✔ " + got) : Component.literal(got + "/" + need);
            g.text(font, tally, x + 59, y + 9, got >= need ? GREEN : SOFT, false);
            y += 19;
        }
        return y;
    }

    private int toolPage(GuiGraphicsExtractor g, Tool tool, int y) {
        int x = left + CONTENT_X;
        y = header(g, tool.icon(), Component.translatable("gui.meow_alchemy.book.tool." + tool.id()), x, y);
        return text(g, Component.translatable("gui.meow_alchemy.book.tool." + tool.id() + ".text"), x, y, CONTENT_W, INK);
    }

    /** A potion with one effect is listed by the effect („Rychlost“), others by their full name. */
    private static Component shortName(ItemStack stack) {
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents != null) {
            var effects = new ArrayList<net.minecraft.world.effect.MobEffectInstance>();
            contents.getAllEffects().forEach(effects::add);
            if (effects.size() == 1) return effects.getFirst().getEffect().value().getDisplayName();
        }
        return stack.getHoverName();
    }

    /** The text cut to the width with an ellipsis when it does not fit. */
    private String fit(Component text, int width) {
        var full = text.getString();
        if (font.width(full) <= width) return full;
        return font.plainSubstrByWidth(full, width - font.width("…")) + "…";
    }

    /** A 16×16 icon with the name beside it, wrapped to two lines if needed. Returns the y below it. */
    private int header(GuiGraphicsExtractor g, ItemStack icon, Component name, int x, int y) {
        item(g, icon, x, y);
        var lines = font.split(name, CONTENT_W - 20);
        int ty = lines.size() == 1 ? y + 4 : y;
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x + 20, ty + i * 9, INK, false);
        return y + Math.max(18, lines.size() * 9) + 5;
    }

    private int text(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        for (var line : font.split(text, width)) {
            g.text(font, line, x, y, color, false);
            y += 9;
        }
        return y;
    }

    private void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.item(stack, x, y);
        hits.add(new Hit(x, y, stack));
    }

    private boolean inContent(double mx, double my) {
        return inside(mx, my, left + RIGHT_X, top + CONTENT_Y - 2, PAGE_W, CONTENT_H + 2);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Opens the page of this potion, as clicking it on another page does. False when it has no page. */
    public boolean showPotion(ItemStack stack) {
        int page = index.pageOf(stack);
        if (page < 0) return false;
        equipment = false;
        select(page);
        listScroll = Math.clamp(page - ROWS / 2, 0, Math.max(0, size() - ROWS));
        return true;
    }

    private void select(int i) {
        if (equipment) tool = i;
        else potion = i;
        contentScroll = 0;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
        double mx = event.x(), my = event.y();
        for (int tab = 0; tab < 2; tab++) {
            if (!inside(mx, my, left + tabX(tab), top + TAB_Y, TAB_W, TAB_H)) continue;
            if (equipment != (tab == 1)) {
                equipment = tab == 1;
                listScroll = 0;
                contentScroll = 0;
            }
            return true;
        }
        if (inside(mx, my, left + LIST_X, top + LIST_Y, LIST_W, ROWS * ROW)) {
            int i = listScroll + (int) (my - top - LIST_Y) / ROW;
            if (i < size()) select(i);
            return true;
        }
        if (inContent(mx, my)) {
            // A potion on the page that has a page of its own opens it.
            for (var hit : hits) {
                if (!inside(mx, my, hit.x(), hit.y(), 16, 16)) continue;
                if (!showPotion(hit.stack())) break;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (inside(x, y, left + LEFT_X, top + PAGE_Y, PAGE_W, PAGE_H)) {
            listScroll = Math.clamp(listScroll - (int) Math.signum(scrollY), 0, Math.max(0, size() - ROWS));
            return true;
        }
        if (inside(x, y, left + RIGHT_X, top + PAGE_Y, PAGE_W, PAGE_H)) {
            contentScroll = Math.clamp(contentScroll - (int) Math.signum(scrollY) * 12, 0, Math.max(0, contentHeight - CONTENT_H));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public List<int[]> snapPoints() {
        var points = new ArrayList<int[]>();
        for (int tab = 0; tab < 2; tab++) points.add(new int[] {left + tabX(tab) + TAB_W / 2, top + TAB_Y + TAB_H / 2});
        for (int row = 0; row < Math.min(ROWS, size() - listScroll); row++)
            points.add(new int[] {left + LIST_X + LIST_W / 2, top + LIST_Y + row * ROW + ROW / 2});
        for (var hit : hits) points.add(new int[] {hit.x() + 8, hit.y() + 8});
        return points;
    }
}
