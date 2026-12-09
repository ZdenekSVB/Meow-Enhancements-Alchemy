package dev.meow.alchemy;

import dev.meow.alchemy.book.BookIndex;
import dev.meow.alchemy.book.RecipeBook;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

public final class BookTest {
    private static ItemStack potion(Item item, Holder<Potion> potion) {
        return PotionContents.createItemStack(item, potion);
    }

    private static ItemStack potion(Holder<Potion> potion) { return potion(Items.POTION, potion); }

    private static BookIndex index(GameTestHelper test) {
        return new BookIndex(RecipeBook.steps(test.getLevel()));
    }

    private static List<Item> items(List<ItemStack> stacks) {
        return stacks.stream().map(ItemStack::getItem).toList();
    }

    @GameTest
    public void swiftnessHasItsRouteAndEveryBranch(GameTestHelper test) {
        var index = index(test);
        int at = index.pageOf(potion(Potions.SWIFTNESS));
        test.assertTrue(at >= 0, "Swiftness has a page");
        var page = index.pages().get(at);
        test.assertValueEqual(items(page.reagents()), List.of(Items.NETHER_WART, Items.SUGAR), "Wart, then sugar");
        test.assertTrue(page.states().getFirst().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).is(Potions.WATER),
            "The route starts at water");
        var kinds = page.branches().stream().map(BookIndex.Branch::kind).toList();
        for (var kind : BookIndex.Kind.values()) test.assertTrue(kinds.contains(kind), "Swiftness branches into " + kind);
        var lingering = page.branches().stream().filter(b -> b.kind() == BookIndex.Kind.LINGERING).findFirst().orElseThrow();
        test.assertTrue(lingering.step().from().is(Items.SPLASH_POTION) && lingering.step().reagent().is(Items.DRAGON_BREATH),
            "Lingering is brewed from the splash bottle with dragon's breath");
        var third = page.branches().stream().filter(b -> b.kind() == BookIndex.Kind.STRONGEST).findFirst().orElseThrow();
        test.assertTrue(third.step().plan() && third.step().reagent().is(Items.GLOWSTONE_DUST), "Level III needs the Potency plan");
        test.succeed();
    }

    @GameTest
    public void longerAndStrongerHaveNoPageOfTheirOwn(GameTestHelper test) {
        var index = index(test);
        for (var holder : List.of(Potions.LONG_SWIFTNESS, Potions.STRONG_SWIFTNESS, Potions.LONG_SLOWNESS, Potions.WATER))
            test.assertTrue(index.pageOf(potion(holder)) < 0, holder.getRegisteredName() + " has no page");
        for (var holder : List.of(Potions.AWKWARD, Potions.SLOWNESS, Potions.INVISIBILITY, Potions.TURTLE_MASTER, AlchemyPotions.HASTE))
            test.assertTrue(index.pageOf(potion(holder)) >= 0, holder.getRegisteredName() + " has a page");
        var invisibility = index.pages().get(index.pageOf(potion(Potions.INVISIBILITY)));
        test.assertValueEqual(items(invisibility.reagents()), List.of(Items.NETHER_WART, Items.GOLDEN_CARROT, Items.FERMENTED_SPIDER_EYE),
            "Invisibility goes through night vision");
        test.succeed();
    }

    @GameTest
    public void brewedPotionsFollowTheNotebook(GameTestHelper test) {
        var index = index(test);
        var notebook = new ItemStack(AlchemyNotebook.ITEM);
        AlchemyNotebook.record(notebook, potion(Potions.LONG_SWIFTNESS));
        AlchemyNotebook.record(notebook, potion(Potions.LONG_SWIFTNESS));
        var log = AlchemyNotebook.log(notebook);
        var swiftness = index.pages().get(index.pageOf(potion(Potions.SWIFTNESS)));
        var slowness = index.pages().get(index.pageOf(potion(Potions.SLOWNESS)));
        test.assertTrue(BookIndex.brewed(log, swiftness), "Brewing long swiftness counts for the swiftness page");
        test.assertFalse(BookIndex.brewed(log, slowness), "Slowness is still faded");
        test.assertValueEqual(BookIndex.count(log, potion(Potions.LONG_SWIFTNESS)), 2, "Two bottles of long swiftness");
        test.assertValueEqual(BookIndex.count(log, potion(Potions.SWIFTNESS)), 0, "None of plain swiftness");
        test.succeed();
    }

    @GameTest
    public void theStepsAreWorkedOutOnce(GameTestHelper test) {
        var first = RecipeBook.steps(test.getLevel());
        test.assertTrue(first == RecipeBook.steps(test.getLevel()), "The second book reuses the steps");
        test.assertTrue(first.stream().allMatch(s -> s.from().getCount() == 1 && s.to().getCount() == 1), "One of each");
        test.succeed();
    }
}
