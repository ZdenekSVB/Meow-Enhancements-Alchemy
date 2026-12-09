package dev.meow.alchemy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

/**
 * The Chain plan: brews a potion the notebook has recorded, batch by batch, taking water
 * bottles and ingredients from Storage and putting the finished bottles back there.
 */
public final class AlchemyChain {
    public static final int IDLE = 0, RUNNING = 1, NO_WATER = 2, MISSING = 3, FULL = 4, NO_FUEL = 5,
        WRONG_BOTTLES = 6, INGREDIENT_BUSY = 7, NO_PATH = 8, NO_STORAGE = 9, DONE = 10;
    /** Longest route the Chain looks for, in brewing rounds from a water bottle. */
    public static final int MAX_STEPS = 6;
    private static final int INGREDIENT = 3, FUEL = 4;

    /** states.get(i) brewed with ingredients.get(i) gives states.get(i + 1); the first state is water, the last the target. */
    public record Path(List<ItemStack> states, List<Item> ingredients) {}

    private static RecipePropertySet cachedSet;
    private static List<Item> cachedReagents = List.of();

    private AlchemyChain() {}

    public static ItemStack water() { return PotionContents.createItemStack(Items.POTION, Potions.WATER); }

    /** Every item some brewing recipe takes as its ingredient, in registry order. */
    public static List<Item> reagents(ServerLevel level) {
        var set = level.recipeAccess().propertySet(RecipePropertySet.BREWING_REAGENTS);
        if (set != cachedSet) {
            var list = new ArrayList<Item>();
            for (var item : BuiltInRegistries.ITEM) if (item != Items.AIR && set.test(new ItemStack(item))) list.add(item);
            cachedReagents = List.copyOf(list);
            cachedSet = set;
        }
        return cachedReagents;
    }

    private static ItemStackTemplate key(ItemStack stack) { return ItemStackTemplate.fromNonEmptyStack(stack, 1); }

    /** The shortest route from a water bottle to the target, or null when there is none within MAX_STEPS rounds. */
    public static Path find(ServerLevel level, StandUpgrades upgrades, ItemStack target) {
        record Node(ItemStack state, Node parent, Item via, int depth) {}
        var goal = key(target);
        var start = new Node(water(), null, null, 0);
        if (key(start.state()).equals(goal)) return null;
        var seen = new HashMap<ItemStackTemplate, Boolean>();
        seen.put(key(start.state()), true);
        var queue = new ArrayDeque<Node>();
        queue.add(start);
        var reagents = reagents(level);
        while (!queue.isEmpty()) {
            var node = queue.poll();
            if (node.depth() >= MAX_STEPS) continue;
            for (var reagent : reagents) {
                var next = AlchemyBrewing.result(level, upgrades, node.state(), new ItemStack(reagent));
                if (next == null || next.isEmpty()) continue;
                var k = key(next);
                if (seen.putIfAbsent(k, true) != null) continue;
                var child = new Node(next, node, reagent, node.depth() + 1);
                if (k.equals(goal)) {
                    var states = new ArrayList<ItemStack>();
                    var ingredients = new ArrayList<Item>();
                    for (var n = child; n != null; n = n.parent()) {
                        states.addFirst(n.state());
                        if (n.via() != null) ingredients.addFirst(n.via());
                    }
                    return new Path(List.copyOf(states), List.copyOf(ingredients));
                }
                queue.add(child);
            }
        }
        return null;
    }

    /** Runs before the vanilla tick: finishes batches, fetches water and puts the next ingredient in. */
    public static void tick(ServerLevel level, BrewingStandBlockEntity stand, int brewTime, int fuel) {
        var upgrades = StandUpgrades.peek(stand);
        if (upgrades == null) return;
        for (int i = 0; i < 3; i++) {
            if (stand.getItem(i).isEmpty() && !upgrades.brewed(i).isEmpty()) upgrades.setBrewed(i, ItemStack.EMPTY);
        }
        if (!upgrades.running()) return;
        if (!upgrades.has(StandPlan.CHAIN) || !upgrades.has(StandPlan.STORAGE)) {
            upgrades.stop(NO_STORAGE);
            return;
        }
        if (brewTime > 0) {
            upgrades.status = RUNNING;
            return;
        }
        var path = upgrades.path(level);
        if (path == null) {
            upgrades.stop(NO_PATH);
            return;
        }
        var bottles = new ArrayList<ItemStack>();
        for (int i = 0; i < 3; i++) if (!stand.getItem(i).isEmpty()) bottles.add(stand.getItem(i));

        if (bottles.isEmpty()) {
            upgrades.step = 0;
            upgrades.status = fetchWater(stand, upgrades) ? RUNNING : NO_WATER;
            return;
        }
        var state = bottles.getFirst();
        for (var bottle : bottles) {
            if (!ItemStack.isSameItemSameComponents(bottle, state)) {
                upgrades.status = WRONG_BOTTLES;
                return;
            }
        }
        if (ItemStack.isSameItemSameComponents(state, upgrades.target())) {
            if (!store(stand, upgrades)) {
                upgrades.status = FULL;
                return;
            }
            upgrades.finishBatch();
            return;
        }
        int step = -1;
        for (int i = 0; i < path.ingredients().size(); i++) {
            if (ItemStack.isSameItemSameComponents(path.states().get(i), state)) step = i;
        }
        if (step < 0) {
            upgrades.status = WRONG_BOTTLES;
            return;
        }
        upgrades.step = step;
        var needed = path.ingredients().get(step);
        var slot = stand.getItem(INGREDIENT);
        if (slot.isEmpty()) {
            if (!take(upgrades, needed)) {
                upgrades.status = MISSING;
                return;
            }
            stand.setItem(INGREDIENT, new ItemStack(needed));
        } else if (!slot.is(needed)) {
            upgrades.status = INGREDIENT_BUSY;
            return;
        }
        upgrades.status = fuel <= 0 && stand.getItem(FUEL).isEmpty() ? NO_FUEL : RUNNING;
    }

    private static boolean fetchWater(BrewingStandBlockEntity stand, StandUpgrades upgrades) {
        var water = water();
        int placed = 0;
        for (int i = 0; i < StandUpgrades.STORAGE_SIZE && placed < 3; i++) {
            var stack = upgrades.getItem(i);
            while (!stack.isEmpty() && placed < 3 && ItemStack.isSameItemSameComponents(stack, water)) {
                stand.setItem(placed++, stack.split(1));
            }
        }
        if (placed > 0) upgrades.setChanged();
        return placed > 0;
    }

    private static boolean take(StandUpgrades upgrades, Item item) {
        for (int i = 0; i < StandUpgrades.STORAGE_SIZE; i++) {
            var stack = upgrades.getItem(i);
            if (stack.is(item)) {
                stack.shrink(1);
                upgrades.setChanged();
                return true;
            }
        }
        return false;
    }

    /** Moves all finished bottles into Storage, or nothing when they do not all fit. */
    private static boolean store(BrewingStandBlockEntity stand, StandUpgrades upgrades) {
        var bottles = new ArrayList<Integer>();
        for (int i = 0; i < 3; i++) if (!stand.getItem(i).isEmpty()) bottles.add(i);
        var free = new ArrayList<Integer>();
        for (int i = 0; i < StandUpgrades.STORAGE_SIZE; i++) if (upgrades.getItem(i).isEmpty()) free.add(i);
        // Potions do not stack, so each bottle needs its own free slot.
        if (free.size() < bottles.size()) return false;
        for (int n = 0; n < bottles.size(); n++) {
            upgrades.setItem(free.get(n), stand.getItem(bottles.get(n)));
            stand.setItem(bottles.get(n), ItemStack.EMPTY);
            upgrades.setBrewed(bottles.get(n), ItemStack.EMPTY);
        }
        upgrades.setChanged();
        return true;
    }
}
