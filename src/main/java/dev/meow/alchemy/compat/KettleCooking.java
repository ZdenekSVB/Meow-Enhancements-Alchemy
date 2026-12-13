package dev.meow.alchemy.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/**
 * P2-C: with Farmer's Delight the great kettle cooks what its cooking pot cooks, a whole kettle at once ("A": one
 * set of ingredients for every serving, so 9 beef, 9 carrots and 9 potatoes make 9 bowls of beef stew). The recipes
 * are FD's own {@code farmersdelight:cooking} recipes, read from the recipe manager; their ingredients come from the
 * vanilla {@link Recipe#placementInfo()}, the result, its vessel and the experience through FD's public accessors,
 * found by reflection so that nothing of FD is needed to build or run this mod (Standard 3.7).
 */
public final class KettleCooking {
    public static final String MOD = "farmersdelight";
    private static final Identifier TYPE = Identifier.fromNamespaceAndPath(MOD, "cooking");
    /** Ticks the kettle waits after the last ingredient before it settles for a smaller recipe that a larger one could still grow from (rice before fried rice). */
    public static final int SETTLE_TICKS = 60;

    /** One recipe of the cooking pot: its ingredient slots, what it makes, what the meal is taken out with, and the experience of one serving. */
    public record Meal(Identifier id, List<Ingredient> slots, ItemStack result, ItemStack container, float experience) {}

    private KettleCooking() {}

    public static boolean enabled() { return FabricLoader.getInstance().isModLoaded(MOD); }

    private static Object cachedFor;
    private static long cachedAt = Long.MIN_VALUE;
    private static List<Meal> cached = List.of();

    /** All of the cooking pot's recipes on this server; none without Farmer's Delight. Read again at most every 10 s (a /reload may change them). */
    public static List<Meal> meals(ServerLevel level) {
        if (!enabled()) return List.of();
        var manager = level.getServer().getRecipeManager();
        long now = level.getServer().getTickCount();
        if (cachedFor != manager || now - cachedAt > 200 || now < cachedAt) {
            cached = read(level);
            cachedFor = manager;
            cachedAt = now;
        }
        return cached;
    }

    /** Whether the stack goes into any slot of any meal. */
    public static boolean ingredient(List<Meal> meals, ItemStack stack) {
        for (var meal : meals) for (var slot : meal.slots()) if (slot.test(stack)) return true;
        return false;
    }

    private static List<Meal> read(ServerLevel level) {
        var meals = new ArrayList<Meal>();
        for (var holder : level.getServer().getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (!TYPE.equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()))) continue;
            var meal = meal(holder.id().identifier(), recipe);
            if (meal != null) meals.add(meal);
        }
        return List.copyOf(meals);
    }

    private static Meal meal(Identifier id, Recipe<?> recipe) {
        try {
            var slots = recipe.placementInfo().ingredients();
            var result = template(recipe, "result");
            if (slots.isEmpty() || result == null || result.isEmpty()) return null;
            var container = template(recipe, "container");
            if (container == null || container.isEmpty()) container = new ItemStack(Items.BOWL);
            Object experience = call(recipe, "getExperience");
            return new Meal(id, List.copyOf(slots), result, container.copyWithCount(1), experience instanceof Float f ? f : 0F);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static ItemStack template(Recipe<?> recipe, String name) throws ReflectiveOperationException {
        return call(recipe, name) instanceof ItemStackTemplate template ? template.create() : null;
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(name);
        return method.invoke(target);
    }

    /** Whether the gathered ingredients can all go into the meal's slots, each slot taking one item per serving. */
    public static boolean fits(Meal meal, List<ItemStack> gathered, int servings) {
        return assigned(meal, gathered, servings) == total(gathered);
    }

    /** Whether the gathered ingredients fill every slot of the meal for every serving, with nothing left over. */
    public static boolean complete(Meal meal, List<ItemStack> gathered, int servings) {
        int total = total(gathered);
        return total == meal.slots().size() * servings && assigned(meal, gathered, servings) == total;
    }

    /** The meals the gathered ingredients could still become. */
    public static List<Meal> candidates(List<Meal> meals, List<ItemStack> gathered, int servings) {
        var fitting = new ArrayList<Meal>();
        for (var meal : meals) if (fits(meal, gathered, servings)) fitting.add(meal);
        return fitting;
    }

    /** How many of this stack would still fit into some meal on top of what is gathered (0 when none does). */
    public static int accepts(List<Meal> meals, List<ItemStack> gathered, ItemStack stack, int servings) {
        int best = 0;
        for (var meal : meals) {
            if (meal.slots().stream().noneMatch(slot -> slot.test(stack))) continue;
            for (int count = stack.getCount(); count > best; count--) {
                if (fits(meal, with(gathered, stack.copyWithCount(count)), servings)) {
                    best = count;
                    break;
                }
            }
        }
        return best;
    }

    /** The gathered stacks with this one merged in. */
    public static List<ItemStack> with(List<ItemStack> gathered, ItemStack stack) {
        var list = new ArrayList<ItemStack>();
        boolean merged = false;
        for (var have : gathered) {
            if (!merged && ItemStack.isSameItemSameComponents(have, stack)) {
                list.add(have.copyWithCount(have.getCount() + stack.getCount()));
                merged = true;
            } else list.add(have.copy());
        }
        if (!merged) list.add(stack.copy());
        return list;
    }

    private static int total(List<ItemStack> gathered) {
        int total = 0;
        for (var stack : gathered) total += stack.getCount();
        return total;
    }

    /** Max flow from the gathered stacks through the slots they match, each slot carrying one item per serving. */
    private static int assigned(Meal meal, List<ItemStack> gathered, int servings) {
        int kinds = gathered.size(), slots = meal.slots().size(), nodes = 2 + kinds + slots, source = 0, sink = nodes - 1;
        var capacity = new int[nodes][nodes];
        for (int k = 0; k < kinds; k++) {
            capacity[source][1 + k] = gathered.get(k).getCount();
            for (int s = 0; s < slots; s++)
                if (meal.slots().get(s).test(gathered.get(k))) capacity[1 + k][1 + kinds + s] = Integer.MAX_VALUE / 2;
        }
        for (int s = 0; s < slots; s++) capacity[1 + kinds + s][sink] = servings;
        int flow = 0;
        while (true) {
            var parent = new int[nodes];
            java.util.Arrays.fill(parent, -1);
            parent[source] = source;
            var queue = new java.util.ArrayDeque<Integer>();
            queue.add(source);
            while (!queue.isEmpty() && parent[sink] < 0) {
                int at = queue.poll();
                for (int next = 0; next < nodes; next++)
                    if (parent[next] < 0 && capacity[at][next] > 0) {
                        parent[next] = at;
                        queue.add(next);
                    }
            }
            if (parent[sink] < 0) return flow;
            int push = Integer.MAX_VALUE;
            for (int at = sink; at != source; at = parent[at]) push = Math.min(push, capacity[parent[at]][at]);
            for (int at = sink; at != source; at = parent[at]) {
                capacity[parent[at]][at] -= push;
                capacity[at][parent[at]] += push;
            }
            flow += push;
        }
    }

    /** The colour of the meal's surface in the kettle, guessed from its name (the server has no textures to look at). */
    public static int color(Item item) {
        var path = BuiltInRegistries.ITEM.getKey(item).getPath().toLowerCase(Locale.ROOT);
        String[][] colors = {
            {"squid_ink", "1E1E2A"}, {"tomato", "B8382A"}, {"ratatouille", "B04A2A"}, {"pasta", "C8603A"}, {"beetroot", "9E2235"},
            {"pumpkin", "D9822B"}, {"cocoa", "5A3A22"}, {"cider", "C7962E"}, {"custard", "E6D27A"}, {"bone_broth", "C9B48A"},
            {"mushroom", "8A6A52"}, {"chicken", "D8B65A"}, {"noodle", "D8B65A"}, {"fish", "C0A070"}, {"cod", "C0A070"},
            {"vegetable", "7A9A3A"}, {"rice", "E8E2CC"}, {"dumpling", "E0D2B0"}, {"cabbage", "8DB050"}, {"dog_food", "6B4A2E"},
            {"onion", "C8A060"}, {"stew", "7A4A28"}};
        for (var color : colors) if (path.contains(color[0])) return Integer.parseInt(color[1], 16);
        return 0x9A6B3C;
    }
}
