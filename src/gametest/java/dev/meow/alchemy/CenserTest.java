package dev.meow.alchemy;

import dev.meow.alchemy.censer.Censer;
import dev.meow.alchemy.censer.CenserBlock;
import dev.meow.alchemy.censer.CenserBlockEntity;
import dev.meow.alchemy.censer.HeldCenser;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class CenserTest {
    private static final BlockPos POS = new BlockPos(3, 2, 3);

    private static CenserBlockEntity censer(GameTestHelper test, Item bottle, Holder<Potion> potion, int range, int targets) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) test.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        test.setBlock(POS, Censer.BLOCK);
        var censer = test.getBlockEntity(POS, CenserBlockEntity.class);
        censer.setRange(range);
        censer.setTargets(targets);
        censer.setItem(0, PotionContents.createItemStack(bottle, potion));
        censer.setItem(Censer.FUEL_SLOT, new ItemStack(Items.BLAZE_POWDER));
        return censer;
    }

    private static Vec3 at(double dx, double dy, double dz) {
        return new Vec3(POS.getX() + 0.5 + dx, POS.getY() + dy, POS.getZ() + 0.5 + dz);
    }

    @GameTest(maxTicks = 100)
    public void aDrinkablePotionMakesAColumnAbove(GameTestHelper test) {
        censer(test, Items.POTION, Potions.SWIFTNESS, 1, Censer.TARGETS_EVERYONE);
        var above = test.spawnWithNoFreeWill(EntityTypes.COW, at(0, 0.9, 0));
        var beside = test.spawnWithNoFreeWill(EntityTypes.COW, at(2, 0, 0));
        test.succeedWhen(() -> {
            test.assertTrue(above.hasEffect(MobEffects.SPEED), "The cow on the urn stands in the smoke");
            test.assertFalse(beside.hasEffect(MobEffects.SPEED), "The column is one block wide");
            test.assertTrue(test.getBlockState(POS).getValue(CenserBlock.LIT), "It glows while it smokes");
            test.assertTrue(test.getBlockEntity(POS, CenserBlockEntity.class).getItem(Censer.FUEL_SLOT).isEmpty(), "It took the blaze powder");
        });
    }

    @GameTest(maxTicks = 100)
    public void aSplashPotionByPotionHitsOnlyMonsters(GameTestHelper test) {
        censer(test, Items.SPLASH_POTION, Potions.SLOWNESS, 1, Censer.TARGETS_BY_POTION);
        var spider = test.spawnWithNoFreeWill(EntityTypes.SPIDER, at(2, 0, 0));
        var cow = test.spawnWithNoFreeWill(EntityTypes.COW, at(-2, 0, 0));
        test.succeedWhen(() -> {
            test.assertTrue(spider.hasEffect(MobEffects.SLOWNESS), "Slowness is for monsters");
            test.assertFalse(cow.hasEffect(MobEffects.SLOWNESS), "A wild cow is spared");
        });
    }

    @GameTest(maxTicks = 100)
    public void aLingeringCloudReachesItsRange(GameTestHelper test) {
        censer(test, Items.LINGERING_POTION, Potions.REGENERATION, 0, Censer.TARGETS_EVERYONE);
        var near = test.spawnWithNoFreeWill(EntityTypes.COW, at(1.5, 0, 0));
        var far = test.spawnWithNoFreeWill(EntityTypes.COW, at(0, 0, 3.5));
        test.succeedWhen(() -> {
            test.assertTrue(near.hasEffect(MobEffects.REGENERATION), "Within 2 blocks");
            test.assertFalse(far.hasEffect(MobEffects.REGENERATION), "Out of a 2 block cloud");
        });
    }

    @GameTest(maxTicks = 100)
    public void redstoneStopsIt(GameTestHelper test) {
        var censer = censer(test, Items.POTION, Potions.SWIFTNESS, 1, Censer.TARGETS_EVERYONE);
        test.setBlock(POS.east(), Blocks.REDSTONE_BLOCK);
        test.runAfterDelay(40, () -> {
            test.assertTrue(test.getBlockState(POS).getValue(CenserBlock.POWERED), "The signal reaches it");
            test.assertFalse(test.getBlockState(POS).getValue(CenserBlock.LIT), "It does not smoke");
            test.assertTrue(censer.getItem(Censer.FUEL_SLOT).is(Items.BLAZE_POWDER), "No fuel burnt");
            test.assertTrue(censer.state().bottle() == 0, "No potion burnt");
            test.assertTrue(censer.status() == CenserBlockEntity.STOPPED, "The screen says so");
            test.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void aBurntBottleLeavesItsGlass(GameTestHelper test) {
        var censer = censer(test, Items.POTION, Potions.SWIFTNESS, 1, Censer.TARGETS_EVERYONE);
        censer.setItem(1, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        censer.setProgress(100, 5);
        test.succeedWhen(() -> {
            test.assertTrue(censer.getItem(0).is(Items.GLASS_BOTTLE), "The first bottle is burnt");
            test.assertTrue(censer.currentSlot() == 1, "It goes on with the second");
            test.assertTrue(censer.state().bottle() > 1000, "A fresh bottle lasts a minute at range 4");
        });
    }

    @GameTest
    public void bottlesMustBeOfOnePotion(GameTestHelper test) {
        var censer = censer(test, Items.POTION, Potions.SWIFTNESS, 1, Censer.TARGETS_EVERYONE);
        test.assertTrue(censer.canPlaceItem(1, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS)), "The same potion fits");
        test.assertFalse(censer.canPlaceItem(1, PotionContents.createItemStack(Items.POTION, Potions.POISON)), "Another potion does not");
        test.assertFalse(censer.canPlaceItem(1, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS)), "Nor another bottle");
        test.assertFalse(censer.canPlaceItem(2, PotionContents.createItemStack(Items.POTION, Potions.WATER)), "Water has nothing to burn");
        test.assertFalse(censer.canPlaceItem(Censer.FUEL_SLOT, new ItemStack(Items.COAL)), "Only blaze powder burns");
        test.succeed();
    }

    @GameTest
    public void aBrokenCenserKeepsItsBottlesAndSettings(GameTestHelper test) {
        var censer = censer(test, Items.LINGERING_POTION, Potions.REGENERATION, 2, Censer.TARGETS_EVERYONE);
        var drops = Block.getDrops(test.getBlockState(POS), test.getLevel(), test.absolutePos(POS), censer, null, ItemStack.EMPTY);
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(Censer.ITEM), "It drops itself");
        var item = drops.getFirst();
        var items = NonNullList.withSize(Censer.SLOTS, ItemStack.EMPTY);
        item.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        test.assertTrue(items.get(0).is(Items.LINGERING_POTION) && items.get(Censer.FUEL_SLOT).is(Items.BLAZE_POWDER), "With its bottle and fuel");
        var state = item.get(Censer.STATE);
        test.assertTrue(state != null && state.range() == 2 && state.targets() == Censer.TARGETS_EVERYONE, "And its settings");
        test.succeed();
    }

    @GameTest
    public void aHeldCenserSmokesAroundItsHolder(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var stack = new ItemStack(Censer.ITEM);
        stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(java.util.List.of(
            PotionContents.createItemStack(Items.POTION, Potions.REGENERATION), ItemStack.EMPTY, ItemStack.EMPTY,
            new ItemStack(Items.BLAZE_POWDER))));
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        HeldCenser.forget(player);
        HeldCenser.tick(test.getLevel(), player);
        test.assertTrue(player.hasEffect(MobEffects.REGENERATION), "Regeneration is for its holder");
        var items = NonNullList.withSize(Censer.SLOTS, ItemStack.EMPTY);
        player.getOffhandItem().getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        test.assertTrue(items.get(Censer.FUEL_SLOT).isEmpty(), "It burns the blaze powder");
        test.assertTrue(items.get(0).is(Items.POTION), "The bottle is still burning");
        var state = player.getOffhandItem().get(Censer.STATE);
        test.assertTrue(state != null && state.fuel() == Censer.FUEL_TICKS - Censer.APPLY_TICKS
            && state.bottle() == Censer.BOTTLE_TICKS[0] - Censer.APPLY_TICKS, "Its progress is kept: " + state);
        test.succeed();
    }
}
