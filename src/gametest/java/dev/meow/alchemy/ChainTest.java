package dev.meow.alchemy;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

public final class ChainTest {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static BrewingStandBlockEntity stand(GameTestHelper test, StandPlan... plans) {
        test.setBlock(POS, Blocks.BREWING_STAND);
        var stand = test.getBlockEntity(POS, BrewingStandBlockEntity.class);
        for (var plan : plans) StandUpgrades.of(stand).install(plan);
        return stand;
    }

    private static AlchemyStandMenu menu(BrewingStandBlockEntity stand, Player player) {
        return (AlchemyStandMenu) stand.createMenu(1, player.getInventory(), player);
    }

    private static ItemStack potion(Item item, net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potion) {
        return PotionContents.createItemStack(item, potion);
    }

    private static ItemStack notebookWith(ItemStack potion, int times) {
        var notebook = new ItemStack(AlchemyNotebook.ITEM);
        for (int i = 0; i < times; i++) AlchemyNotebook.record(notebook, potion);
        return notebook;
    }

    private static int count(StandUpgrades upgrades, ItemStack potion) {
        int count = 0;
        for (int i = 0; i < StandUpgrades.STORAGE_SIZE; i++)
            if (ItemStack.isSameItemSameComponents(upgrades.getItem(i), potion)) count += upgrades.getItem(i).getCount();
        return count;
    }

    @GameTest
    public void notebookIsCraftable(GameTestHelper test) {
        var input = CraftingInput.of(3, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(Items.BLAZE_POWDER), new ItemStack(Items.INK_SAC)));
        var recipe = test.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, test.getLevel());
        test.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(AlchemyNotebook.ITEM), "Book, blaze powder and ink make a notebook");
        test.succeed();
    }

    @GameTest
    public void harderPotionsNeedMoreBrews(GameTestHelper test) {
        test.assertValueEqual(AlchemyNotebook.threshold(potion(Items.POTION, Potions.SWIFTNESS)), 5, "Swiftness is easy");
        test.assertValueEqual(AlchemyNotebook.threshold(potion(Items.POTION, Potions.LONG_SWIFTNESS)), 10, "Long adds a step");
        test.assertValueEqual(AlchemyNotebook.threshold(potion(Items.SPLASH_POTION, Potions.STRONG_SWIFTNESS)), 15, "II and splash add two");
        test.assertValueEqual(AlchemyNotebook.threshold(potion(Items.POTION, AlchemyPotions.HASTE)), 10, "Haste is medium");
        test.assertValueEqual(AlchemyNotebook.threshold(potion(Items.POTION, AlchemyPotions.LEVITATION)), 15, "Levitation is hard");
        test.assertValueEqual(AlchemyNotebook.threshold(potion(Items.LINGERING_POTION, Potions.INVISIBILITY)), 15, "Lingering medium is hard");
        var mixed = AlchemyBrewing.mix(potion(Items.POTION, Potions.SWIFTNESS), potion(Items.POTION, Potions.FIRE_RESISTANCE));
        test.assertFalse(AlchemyNotebook.recordable(mixed), "Mixes are not written down");
        test.succeed();
    }

    @GameTest
    public void routeStartsFromWater(GameTestHelper test) {
        var stand = stand(test, StandPlan.STRONG);
        var path = AlchemyChain.find(test.getLevel(), StandUpgrades.of(stand), potion(Items.SPLASH_POTION, AlchemyPotions.LONG_HASTE));
        test.assertTrue(path != null && path.ingredients().size() == 4, "Splash long haste is four rounds from water");
        test.assertTrue(path.ingredients().containsAll(List.of(Items.NETHER_WART, Items.GOLD_INGOT, Items.REDSTONE, Items.GUNPOWDER)),
            "The route uses wart, gold, redstone and gunpowder, in any order that works: " + path.ingredients());
        var three = AlchemyBrewing.amplify(potion(Items.POTION, Potions.STRONG_SWIFTNESS));
        var strong = AlchemyChain.find(test.getLevel(), StandUpgrades.of(stand), three);
        test.assertTrue(strong != null && strong.ingredients().getLast() == Items.GLOWSTONE_DUST && strong.ingredients().size() == 4,
            "With Potency the route reaches level III");
        test.succeed();
    }

    @GameTest(maxTicks = 600)
    public void takingAHandBrewedBottleCounts(GameTestHelper test) {
        var stand = stand(test, StandPlan.CHAIN);
        var upgrades = StandUpgrades.of(stand);
        upgrades.setItem(StandUpgrades.NOTEBOOK, new ItemStack(AlchemyNotebook.ITEM));
        stand.setItem(0, potion(Items.POTION, Potions.AWKWARD));
        stand.setItem(3, new ItemStack(Items.SUGAR));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var swiftness = potion(Items.POTION, Potions.SWIFTNESS);
        test.runAfterDelay(450, () -> {
            test.assertTrue(ItemStack.isSameItemSameComponents(stand.getItem(0), swiftness), "Swiftness was brewed");
            var menu = menu(stand, player);
            menu.quickMoveStack(player, 0);
            var log = AlchemyNotebook.log(upgrades.notebook()).entries();
            test.assertTrue(log.size() == 1 && log.getFirst().count() == 1, "Taking the brewed bottle writes it down");
            stand.setItem(0, swiftness.copy());
            menu.quickMoveStack(player, 0);
            test.assertValueEqual(AlchemyNotebook.log(upgrades.notebook()).entries().getFirst().count(), 1,
                "A bottle put in by hand does not count");
            test.succeed();
        });
    }

    @GameTest
    public void onlyRecordedPotionsCanBePicked(GameTestHelper test) {
        var stand = stand(test, StandPlan.CHAIN, StandPlan.STORAGE);
        var upgrades = StandUpgrades.of(stand);
        var notebook = notebookWith(potion(Items.POTION, Potions.SWIFTNESS), 4);
        AlchemyNotebook.record(notebook, potion(Items.POTION, Potions.LEAPING));
        for (int i = 0; i < 4; i++) AlchemyNotebook.record(notebook, potion(Items.POTION, Potions.LEAPING));
        upgrades.setItem(StandUpgrades.NOTEBOOK, notebook);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = menu(stand, player);
        test.assertFalse(menu.clickMenuButton(player, AlchemyStandMenu.FIRST_ENTRY), "Swiftness brewed 4 of 5 times cannot be picked");
        test.assertTrue(menu.clickMenuButton(player, AlchemyStandMenu.FIRST_ENTRY + 1), "Leaping brewed 5 times can be picked");
        test.assertTrue(ItemStack.isSameItemSameComponents(upgrades.target(), potion(Items.POTION, Potions.LEAPING)), "Leaping is the target");
        test.succeed();
    }

    @GameTest(maxTicks = 1400)
    public void chainBrewsTwoBatchesFromStorage(GameTestHelper test) {
        var stand = stand(test, StandPlan.CHAIN, StandPlan.STORAGE, StandPlan.FAST);
        var upgrades = StandUpgrades.of(stand);
        var swiftness = potion(Items.POTION, Potions.SWIFTNESS);
        upgrades.setItem(StandUpgrades.NOTEBOOK, notebookWith(swiftness, 5));
        for (int i = 0; i < 6; i++) upgrades.setItem(i, AlchemyChain.water());
        upgrades.setItem(6, new ItemStack(Items.NETHER_WART, 2));
        upgrades.setItem(7, new ItemStack(Items.SUGAR, 2));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = menu(stand, player);
        test.assertTrue(menu.clickMenuButton(player, AlchemyStandMenu.FIRST_ENTRY), "Swiftness is picked");
        menu.clickMenuButton(player, AlchemyStandMenu.BATCH_MORE);
        test.assertTrue(menu.clickMenuButton(player, AlchemyStandMenu.START_STOP), "The Chain starts");
        test.assertValueEqual(upgrades.left(), 2, "Two batches are planned");
        test.succeedWhen(() -> {
            test.assertValueEqual(count(upgrades, swiftness), 6, "Six bottles of swiftness are in Storage");
            test.assertTrue(!upgrades.running() && upgrades.status == AlchemyChain.DONE, "The Chain stops when done");
            test.assertValueEqual(AlchemyNotebook.log(upgrades.notebook()).entries().getFirst().count(), 5, "Chain rounds are not counted");
        });
    }

    @GameTest(maxTicks = 400)
    public void chainReportsAMissingIngredient(GameTestHelper test) {
        var stand = stand(test, StandPlan.CHAIN, StandPlan.STORAGE, StandPlan.FAST);
        var upgrades = StandUpgrades.of(stand);
        var swiftness = potion(Items.POTION, Potions.SWIFTNESS);
        upgrades.setTarget(swiftness);
        upgrades.setItem(0, AlchemyChain.water());
        upgrades.setItem(1, new ItemStack(Items.NETHER_WART));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        upgrades.start();
        test.runAfterDelay(300, () -> {
            test.assertTrue(upgrades.status == AlchemyChain.MISSING && upgrades.running(), "Without sugar the Chain waits and says what is missing");
            var awkward = stand.getItem(0).get(DataComponents.POTION_CONTENTS);
            test.assertTrue(awkward != null && awkward.is(Potions.AWKWARD), "The first step was brewed");
            test.succeed();
        });
    }

    @GameTest
    public void brokenStandKeepsNoGhostBottles(GameTestHelper test) {
        var stand = stand(test, StandPlan.CHAIN);
        var upgrades = StandUpgrades.of(stand);
        upgrades.setItem(StandUpgrades.NOTEBOOK, new ItemStack(AlchemyNotebook.ITEM));
        upgrades.setBrewed(0, potion(Items.POTION, Potions.SWIFTNESS));
        test.destroyBlock(POS);
        test.assertItemEntityPresent(AlchemyNotebook.ITEM, POS, 2);
        test.assertItemEntityNotPresent(Items.POTION, POS, 2);
        test.succeed();
    }
}
