package dev.meow.alchemy;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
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

public final class StandUpgradeTest {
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

    private static List<MobEffectInstance> effects(ItemStack stack) {
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        var list = new ArrayList<MobEffectInstance>();
        if (contents != null) contents.getAllEffects().forEach(list::add);
        return list;
    }

    @GameTest
    public void everyPlanHasARecipe(GameTestHelper test) {
        craft(test, StandPlan.STORAGE, 3, Items.STRING, Items.STRING, Items.STRING, Items.PAPER, Items.BARREL, Items.PAPER,
            Items.GLASS_BOTTLE, Items.GLASS_BOTTLE, Items.GLASS_BOTTLE);
        craft(test, StandPlan.STRONG, 3, Items.GLOWSTONE_DUST, Items.GLOWSTONE_DUST, Items.GLOWSTONE_DUST, Items.PAPER, Items.GLOWSTONE,
            Items.PAPER, Items.AIR, Items.AMETHYST_SHARD, Items.AIR);
        craft(test, StandPlan.FAST, 3, Items.BLAZE_POWDER, Items.BLAZE_POWDER, Items.BLAZE_POWDER, Items.PAPER, Items.BLAZE_ROD,
            Items.PAPER, Items.AIR, Items.REDSTONE, Items.AIR);
        craft(test, StandPlan.MIX, 2, Items.GLASS_BOTTLE, Items.SLIME_BALL, Items.GLASS_BOTTLE, Items.PAPER, Items.CAULDRON, Items.PAPER);
        craft(test, StandPlan.CHAIN, 2, Items.REDSTONE, Items.WRITABLE_BOOK, Items.REDSTONE, Items.PAPER, Items.HOPPER, Items.PAPER);
        test.succeed();
    }

    private static void craft(GameTestHelper test, StandPlan plan, int rows, Item... grid) {
        var stacks = new ArrayList<ItemStack>();
        for (var item : grid) stacks.add(item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item));
        var input = CraftingInput.of(3, rows, stacks);
        var recipe = test.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, test.getLevel());
        test.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(plan.item()), plan + " plan is craftable");
    }

    /** As on the Fletching Table: a plan goes into its socket and stays in the stand. */
    @GameTest
    public void plansGoInAndStay(GameTestHelper test) {
        var stand = stand(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = menu(stand, player);
        test.assertFalse(menu.clickMenuButton(player, StandPlan.STORAGE.ordinal()), "An empty hand cannot fill an empty socket");
        menu.setCarried(new ItemStack(StandPlan.STRONG.item()));
        test.assertFalse(menu.clickMenuButton(player, StandPlan.STORAGE.ordinal()), "A plan only fits its own socket");
        menu.setCarried(new ItemStack(StandPlan.STORAGE.item(), 2));
        test.assertTrue(menu.clickMenuButton(player, StandPlan.STORAGE.ordinal()), "The storage plan goes in");
        test.assertTrue(menu.has(StandPlan.STORAGE) && menu.getCarried().getCount() == 1, "One plan is used");
        test.assertTrue(menu.getSlot(AlchemyStandMenu.FIRST_STORAGE).isActive(), "Storage opens with its plan");
        menu.getSlot(AlchemyStandMenu.FIRST_STORAGE + 4).set(new ItemStack(Items.NETHER_WART, 5));
        menu.setCarried(ItemStack.EMPTY);
        test.assertFalse(menu.clickMenuButton(player, StandPlan.STORAGE.ordinal()), "An empty hand does not take the plan out");
        test.assertTrue(menu.has(StandPlan.STORAGE) && menu.getSlot(AlchemyStandMenu.FIRST_STORAGE + 4).getItem().getCount() == 5,
            "The plan and the stored items stay");
        menu.setCarried(new ItemStack(StandPlan.STORAGE.item()));
        test.assertFalse(menu.clickMenuButton(player, StandPlan.STORAGE.ordinal()), "A second storage plan does not go in");
        menu.setCarried(ItemStack.EMPTY);
        // Shift-click from the inventory puts a plan in as well.
        player.getInventory().setItem(9, new ItemStack(StandPlan.FAST.item()));
        int slot = -1;
        for (int i = AlchemyStandMenu.FIRST_INVENTORY; i < AlchemyStandMenu.INVENTORY_END; i++)
            if (menu.getSlot(i).getItem().is(StandPlan.FAST.item())) slot = i;
        menu.quickMoveStack(player, slot);
        test.assertTrue(menu.has(StandPlan.FAST) && player.getInventory().countItem(StandPlan.FAST.item()) == 0, "Shift-click puts the plan in");
        test.succeed();
    }

    @GameTest
    public void brokenStandDropsItsUpgrades(GameTestHelper test) {
        var stand = stand(test, StandPlan.STRONG);
        StandUpgrades.of(stand).setItem(0, new ItemStack(Items.NETHER_WART, 3));
        test.destroyBlock(POS);
        test.assertItemEntityPresent(StandPlan.STRONG.item(), POS, 2);
        test.assertItemEntityPresent(Items.NETHER_WART, POS, 2);
        test.succeed();
    }

    @GameTest(maxTicks = 600)
    public void potencyPlanBrewsLevelThree(GameTestHelper test) {
        var stand = stand(test, StandPlan.STRONG);
        stand.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.STRONG_SWIFTNESS));
        stand.setItem(1, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_SWIFTNESS));
        stand.setItem(2, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        stand.setItem(3, new ItemStack(Items.GLOWSTONE_DUST));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        test.succeedWhen(() -> {
            for (int slot = 0; slot < 2; slot++) {
                var effects = effects(stand.getItem(slot));
                test.assertTrue(effects.size() == 1 && effects.get(0).getAmplifier() == 2, "Slot " + slot + " is Speed III");
            }
            test.assertTrue(stand.getItem(1).is(Items.SPLASH_POTION), "A splash potion stays a splash potion");
            var vanilla = stand.getItem(2).get(DataComponents.POTION_CONTENTS);
            test.assertTrue(vanilla != null && vanilla.is(Potions.STRONG_SWIFTNESS), "Vanilla glowstone still makes level II");
            test.assertTrue(stand.getItem(3).isEmpty(), "The glowstone is used");
        });
    }

    @GameTest(maxTicks = 60)
    public void potencyNeedsThePlan(GameTestHelper test) {
        var stand = stand(test);
        stand.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.STRONG_SWIFTNESS));
        stand.setItem(3, new ItemStack(Items.GLOWSTONE_DUST));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        test.runAfterDelay(30, () -> {
            test.assertTrue(stand.getItem(3).is(Items.GLOWSTONE_DUST), "Without the plan nothing brews");
            test.succeed();
        });
    }

    @GameTest(maxTicks = 400)
    public void quickBrewTakesHalfTheTime(GameTestHelper test) {
        var stand = stand(test, StandPlan.FAST);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = menu(stand, player);
        stand.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
        stand.setItem(3, new ItemStack(Items.GOLD_INGOT));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        test.runAfterDelay(215, () -> {
            var contents = stand.getItem(0).get(DataComponents.POTION_CONTENTS);
            test.assertTrue(contents != null && contents.is(AlchemyPotions.HASTE), "Haste is ready after about 10 seconds");
            test.assertValueEqual(menu.getFuel(), 18, "A quick round costs two fuel uses");
            test.succeed();
        });
    }

    @GameTest(maxTicks = 600)
    public void mixingPoursAndBrewsBothEffects(GameTestHelper test) {
        var stand = stand(test, StandPlan.MIX);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = menu(stand, player);
        stand.setItem(0, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS));
        stand.setItem(1, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        menu.setCarried(PotionContents.createItemStack(Items.POTION, Potions.FIRE_RESISTANCE));
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        test.assertTrue(menu.getCarried().is(Items.SPLASH_POTION) && menu.addition(0).isEmpty(), "Without a slime ball the click swaps as in vanilla");
        menu.setCarried(PotionContents.createItemStack(Items.POTION, Potions.FIRE_RESISTANCE));
        stand.setItem(0, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS));
        stand.setItem(3, new ItemStack(Items.SLIME_BALL, 2));
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        test.assertTrue(menu.getCarried().isEmpty() && !menu.addition(0).isEmpty(), "The potion is poured onto bottle 1");
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        test.succeedWhen(() -> {
            var mixed = stand.getItem(0);
            var effects = effects(mixed);
            test.assertTrue(mixed.is(Items.SPLASH_POTION), "The mix keeps the bottle's container");
            test.assertTrue(effects.size() == 2, "The mix has both effects");
            for (var effect : effects)
                test.assertTrue(effect.getDuration() == 1800, effect.getEffect().getRegisteredName() + " lasts half as long");
            test.assertTrue(effects.stream().anyMatch(e -> e.is(MobEffects.FIRE_RESISTANCE)), "Fire resistance is mixed in");
            test.assertTrue(effects(stand.getItem(1)).size() == 1, "A bottle without a pour stays as it was");
            test.assertTrue(stand.getItem(3).getCount() == 1 && StandUpgrades.peek(stand).addition(0).isEmpty(),
                "One slime ball and the poured potion are used");
        });
    }
}
