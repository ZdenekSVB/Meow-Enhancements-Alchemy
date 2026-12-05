package dev.meow.alchemy;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

public final class BrewingTest {
    @GameTest(maxTicks = 600)
    public void brewingStandBrewsHaste(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, Blocks.BREWING_STAND);
        var stand = test.getBlockEntity(pos, BrewingStandBlockEntity.class);
        for (int slot = 0; slot < 3; slot++) stand.setItem(slot, PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
        stand.setItem(3, new ItemStack(Items.GOLD_INGOT));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        test.succeedWhen(() -> {
            for (int slot = 0; slot < 3; slot++) {
                var contents = stand.getItem(slot).get(DataComponents.POTION_CONTENTS);
                test.assertTrue(contents != null && contents.is(AlchemyPotions.HASTE), "Slot " + slot + " holds Potion of Haste");
            }
        });
    }

    @GameTest
    public void everyNewPotionHasItsRecipes(GameTestHelper test) {
        expect(test, Items.POTION, Potions.AWKWARD, Items.GOLD_INGOT, Items.POTION, AlchemyPotions.HASTE);
        expect(test, Items.POTION, AlchemyPotions.HASTE, Items.REDSTONE, Items.POTION, AlchemyPotions.LONG_HASTE);
        expect(test, Items.POTION, AlchemyPotions.HASTE, Items.GLOWSTONE_DUST, Items.POTION, AlchemyPotions.STRONG_HASTE);
        expect(test, Items.POTION, AlchemyPotions.STRONG_HASTE, Items.GUNPOWDER, Items.SPLASH_POTION, AlchemyPotions.STRONG_HASTE);
        expect(test, Items.SPLASH_POTION, AlchemyPotions.LONG_HASTE, Items.DRAGON_BREATH, Items.LINGERING_POTION, AlchemyPotions.LONG_HASTE);
        expect(test, Items.SPLASH_POTION, Potions.AWKWARD, Items.ARMADILLO_SCUTE, Items.SPLASH_POTION, AlchemyPotions.RESISTANCE);
        expect(test, Items.POTION, Potions.AWKWARD, Items.HONEYCOMB, Items.POTION, AlchemyPotions.ABSORPTION);
        expect(test, Items.POTION, Potions.AWKWARD, Items.HONEY_BOTTLE, Items.POTION, AlchemyPotions.SATURATION);
        expect(test, Items.POTION, AlchemyPotions.SATURATION, Items.GLOWSTONE_DUST, Items.POTION, AlchemyPotions.STRONG_SATURATION);
        expect(test, Items.POTION, Potions.AWKWARD, Items.SHULKER_SHELL, Items.POTION, AlchemyPotions.LEVITATION);
        expect(test, Items.POTION, Potions.AWKWARD, Items.GLOW_INK_SAC, Items.POTION, AlchemyPotions.GLOWING);
        expect(test, Items.POTION, Potions.AWKWARD, Items.NAUTILUS_SHELL, Items.POTION, AlchemyPotions.DOLPHINS_GRACE);
        expect(test, Items.POTION, Potions.AWKWARD, Items.GOLDEN_APPLE, Items.POTION, AlchemyPotions.HEALTH_BOOST);
        expect(test, Items.LINGERING_POTION, Potions.AWKWARD, Items.ROTTEN_FLESH, Items.LINGERING_POTION, AlchemyPotions.HUNGER);
        expect(test, Items.SPLASH_POTION, Potions.AWKWARD, Items.ECHO_SHARD, Items.SPLASH_POTION, AlchemyPotions.DARKNESS);
        expect(test, Items.POTION, Potions.AWKWARD, Items.EMERALD, Items.POTION, Potions.LUCK);
        expect(test, Items.POTION, Potions.LUCK, Items.GUNPOWDER, Items.SPLASH_POTION, Potions.LUCK);

        var reagents = test.getLevel().getServer().getRecipeManager().propertySet(RecipePropertySet.BREWING_REAGENTS);
        for (var item : new Item[] {Items.GOLD_INGOT, Items.ECHO_SHARD, Items.HONEY_BOTTLE, Items.EMERALD})
            test.assertTrue(reagents.test(new ItemStack(item)), item + " fits the ingredient slot");
        test.succeed();
    }

    private static void expect(GameTestHelper test, Item container, Holder<Potion> potion, Item reagent,
                               Item outContainer, Holder<Potion> outPotion) {
        var input = new BrewingInput(PotionContents.createItemStack(container, potion), new ItemStack(reagent));
        var level = test.getLevel();
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.BREWING, input, level);
        String what = container + " " + potion.getRegisteredName() + " + " + reagent;
        test.assertTrue(recipe.isPresent(), what + " has a recipe");
        var out = recipe.get().value().assemble(input);
        test.assertTrue(out.is(outContainer), what + " gives " + outContainer);
        var contents = out.get(DataComponents.POTION_CONTENTS);
        test.assertTrue(contents != null && contents.is(outPotion), what + " gives " + outPotion.getRegisteredName());
    }
}
