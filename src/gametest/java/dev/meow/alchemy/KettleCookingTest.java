package dev.meow.alchemy;

import dev.meow.alchemy.cauldron.GreatKettle;
import dev.meow.alchemy.cauldron.GreatKettleBlockEntity;
import dev.meow.alchemy.compat.KettleCooking;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** P2-C: the great kettle cooks Farmer's Delight's pot meals, one set of ingredients for each of its servings. */
public final class KettleCookingTest {
    private static final BlockPos NW = new BlockPos(1, 2, 1);
    private static final Vec3 MIDDLE = new Vec3(2, 2.6, 2);

    private static GreatKettleBlockEntity kettle(GameTestHelper test, int water) {
        for (var part : GreatKettle.Part.values()) {
            var at = NW.offset(part.dx, 0, part.dz);
            test.setBlock(at.below(), Blocks.SOUL_CAMPFIRE);
            test.setBlock(at, Blocks.CAULDRON);
        }
        test.assertTrue(GreatKettle.merge(test.getLevel(), test.absolutePos(NW)), "The kettle merges");
        var kettle = test.getBlockEntity(NW, GreatKettleBlockEntity.class);
        kettle.set(PotionContents.createItemStack(Items.POTION, Potions.WATER), water);
        return kettle;
    }

    private static void spawn(GameTestHelper test, Item item, int count) {
        test.spawnItem(item, MIDDLE).setItem(new ItemStack(item, count));
    }

    private static Item fd(String path) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(KettleCooking.MOD, path));
    }

    @GameTest
    public void withoutFarmersDelightFoodIsThrownOut(GameTestHelper test) {
        if (KettleCooking.enabled()) {
            test.succeed();
            return;
        }
        var kettle = kettle(test, 9);
        test.spawnItem(Items.BEEF, MIDDLE);
        test.succeedWhen(() -> {
            var items = test.getEntities(EntityTypes.ITEM);
            test.assertTrue(items.size() == 1 && items.getFirst().entityTags().contains("meow_alchemy.kettle_rejected"), "The beef is thrown out");
            test.assertTrue(kettle.gathered().isEmpty() && !kettle.brewing(), "Nothing is gathered");
        });
    }

    @GameTest(maxTicks = 1400)
    public void nineSetsCookNineBowlsOfStew(GameTestHelper test) {
        if (!KettleCooking.enabled()) {
            test.succeed();
            return;
        }
        var kettle = kettle(test, 9);
        var stew = fd("beef_stew");
        spawn(test, Items.BEEF, 9);
        spawn(test, Items.CARROT, 9);
        spawn(test, Items.POTATO, 8);
        test.runAfterDelay(30, () -> {
            test.assertFalse(kettle.brewing(), "8 potatoes are one serving short");
            test.assertTrue(kettle.target().is(stew), "The kettle knows it becomes beef stew");
            spawn(test, Items.POTATO, 3);
        });
        test.runAfterDelay(60, () -> {
            test.assertTrue(kettle.cooking() && kettle.gathered().isEmpty(), "The 9th potato starts the stew");
            var items = test.getEntities(EntityTypes.ITEM);
            test.assertTrue(items.size() == 1 && items.getFirst().getItem().getCount() == 2, "The 2 spare potatoes are left over");
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL));
            test.useBlock(NW, player);
            test.assertTrue(player.getMainHandItem().is(Items.BOWL) && kettle.doses() == 9, "A bowl takes nothing while the stew cooks");
            System.out.println("[Cooking] the 9th potato started " + kettle.ingredient().getHoverName().getString() + " for 9 servings");
        });
        test.succeedWhen(() -> {
            test.assertTrue(!kettle.brewing() && kettle.liquid().is(stew) && kettle.doses() == 9, "9 servings of beef stew");
            test.assertTrue(kettle.container().is(Items.BOWL), "Taken out with bowls");
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            test.useBlock(NW, player);
            test.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET) && kettle.doses() == 9, "No water goes into a meal");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL, 2));
            test.useBlock(NW.offset(1, 0, 0), player);
            test.assertTrue(kettle.doses() == 8 && player.getInventory().countItem(stew) == 1, "A bowl takes one serving");
        });
    }

    @GameTest
    public void anEmptyHandFishesTheIngredientsOut(GameTestHelper test) {
        if (!KettleCooking.enabled()) {
            test.succeed();
            return;
        }
        var kettle = kettle(test, 3);
        spawn(test, Items.BEEF, 2);
        test.runAfterDelay(20, () -> {
            test.assertTrue(kettle.gathered().size() == 1 && kettle.gathered().getFirst().getCount() == 2, "2 beef gathered");
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            test.useBlock(NW, player);
            test.assertTrue(kettle.doses() == 3, "No water is taken while ingredients gather");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            test.useBlock(NW, player);
            test.assertTrue(kettle.gathered().isEmpty() && player.getInventory().countItem(Items.BEEF) == 2, "The beef is back in hand");
            test.succeed();
        });
    }
}
