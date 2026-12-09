package dev.meow.alchemy.book;

import dev.meow.alchemy.AlchemyNotebook;
import dev.meow.alchemy.book.RecipeBook.Step;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * The book's pages, laid out from the brewing steps: one page per drinkable potion reachable from water, with the
 * route there and every branch out of it. Longer and stronger versions of a potion (same effects) have no page of
 * their own; they are branches on the page of the potion they are brewed from.
 */
public final class BookIndex {
    /** In the order the branches are shown. */
    public enum Kind { LONGER, STRONGER, STRONGEST, SPLASH, LINGERING, OTHER }

    public record Branch(Step step, Kind kind) {}

    /** states.get(i) brewed with reagents.get(i) gives states.get(i + 1): from water to the potion. */
    public record Page(ItemStack potion, List<ItemStack> states, List<ItemStack> reagents, List<Branch> branches) {}

    private final List<Page> pages;
    private final Map<ItemStackTemplate, Integer> pageOf = new HashMap<>();

    public BookIndex(List<Step> steps) {
        var drinkable = new ArrayList<Step>();
        for (var step : steps) if (!step.plan() && step.from().is(Items.POTION) && step.to().is(Items.POTION)) drinkable.add(step);

        // Shortest route from water to every drinkable potion.
        var parent = new LinkedHashMap<ItemStackTemplate, Step>();
        var water = key(dev.meow.alchemy.AlchemyChain.water());
        var reached = new HashSet<ItemStackTemplate>();
        reached.add(water);
        var queue = new ArrayDeque<ItemStackTemplate>();
        queue.add(water);
        while (!queue.isEmpty()) {
            var at = queue.poll();
            for (var step : drinkable) {
                if (!key(step.from()).equals(at)) continue;
                var next = key(step.to());
                if (reached.add(next)) {
                    parent.put(next, step);
                    queue.add(next);
                }
            }
        }

        var variants = new HashSet<ItemStackTemplate>();
        for (var step : drinkable)
            if (sameEffects(step.from(), step.to()) && !key(step.from()).equals(key(step.to()))) variants.add(key(step.to()));

        var listed = new ArrayList<ItemStackTemplate>();
        for (var potion : parent.keySet()) if (!variants.contains(potion)) listed.add(potion);
        listed.sort(Comparator.comparingInt(BookIndex::order));

        var built = new ArrayList<Page>();
        for (var potion : listed) {
            var states = new ArrayList<ItemStack>();
            var reagents = new ArrayList<ItemStack>();
            for (var at = potion; parent.containsKey(at); at = key(parent.get(at).from())) {
                var step = parent.get(at);
                states.addFirst(step.to());
                reagents.addFirst(step.reagent());
            }
            states.addFirst(dev.meow.alchemy.AlchemyChain.water());
            pageOf.put(potion, built.size());
            built.add(new Page(potion.create(), List.copyOf(states), List.copyOf(reagents), branches(steps, potion)));
        }
        pages = List.copyOf(built);
    }

    private static List<Branch> branches(List<Step> steps, ItemStackTemplate potion) {
        var branches = new ArrayList<Branch>();
        var also = new ArrayList<ItemStackTemplate>();
        for (var step : steps) {
            if (!key(step.from()).equals(potion)) continue;
            var kind = kind(step);
            branches.add(new Branch(step, kind));
            // The lingering bottle is brewed from the splash one, and level III from the stronger version.
            if (kind == Kind.SPLASH || kind == Kind.STRONGER) also.add(key(step.to()));
        }
        for (var step : steps) {
            if (!also.contains(key(step.from()))) continue;
            var kind = kind(step);
            if (kind == Kind.LINGERING || kind == Kind.STRONGEST) branches.add(new Branch(step, kind));
        }
        branches.sort(Comparator.comparingInt(b -> b.kind().ordinal()));
        return List.copyOf(branches);
    }

    public static Kind kind(Step step) {
        if (step.plan()) return Kind.STRONGEST;
        if (step.to().is(Items.SPLASH_POTION) && !step.from().is(Items.SPLASH_POTION)) return Kind.SPLASH;
        if (step.to().is(Items.LINGERING_POTION) && !step.from().is(Items.LINGERING_POTION)) return Kind.LINGERING;
        if (sameEffects(step.from(), step.to())) {
            if (amplifier(step.to()) > amplifier(step.from())) return Kind.STRONGER;
            if (duration(step.to()) > duration(step.from())) return Kind.LONGER;
        }
        return Kind.OTHER;
    }

    public List<Page> pages() { return pages; }

    /** The page of this potion, or -1 when it has none. */
    public int pageOf(ItemStack potion) {
        if (potion.isEmpty()) return -1;
        return pageOf.getOrDefault(key(potion), -1);
    }

    /** How many bottles of exactly this potion the notebook has counted. */
    public static int count(AlchemyNotebook.BrewLog log, ItemStack potion) {
        if (potion.isEmpty()) return 0;
        var key = key(potion);
        for (var entry : log.entries()) if (entry.potion().equals(key)) return entry.count();
        return 0;
    }

    /** Whether the potion or one of its versions on the page has been brewed at least once. */
    public static boolean brewed(AlchemyNotebook.BrewLog log, Page page) {
        if (count(log, page.potion()) > 0) return true;
        for (var branch : page.branches())
            if (branch.kind() != Kind.OTHER && count(log, branch.step().to()) > 0) return true;
        return false;
    }

    private static ItemStackTemplate key(ItemStack stack) { return ItemStackTemplate.fromNonEmptyStack(stack, 1); }

    /** Pages follow the potion registry: vanilla first in its own order, then mods. */
    private static int order(ItemStackTemplate potion) {
        var contents = potion.create().get(DataComponents.POTION_CONTENTS);
        return contents == null ? Integer.MAX_VALUE
            : contents.potion().map(p -> BuiltInRegistries.POTION.getId(p.value())).orElse(Integer.MAX_VALUE);
    }

    private static Set<Holder<MobEffect>> effects(ItemStack stack) {
        var set = new HashSet<Holder<MobEffect>>();
        var contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        for (var effect : contents.getAllEffects()) set.add(effect.getEffect());
        return set;
    }

    private static boolean sameEffects(ItemStack a, ItemStack b) {
        var effects = effects(a);
        return !effects.isEmpty() && effects.equals(effects(b));
    }

    private static int amplifier(ItemStack stack) {
        int max = 0;
        for (var effect : stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects())
            max = Math.max(max, effect.getAmplifier());
        return max;
    }

    private static int duration(ItemStack stack) {
        int max = 0;
        for (var effect : stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects())
            max = Math.max(max, effect.isInfiniteDuration() ? Integer.MAX_VALUE : effect.getDuration());
        return max;
    }
}
