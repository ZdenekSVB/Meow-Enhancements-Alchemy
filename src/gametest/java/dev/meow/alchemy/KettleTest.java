package dev.meow.alchemy;

import dev.meow.alchemy.cauldron.GreatKettle;
import dev.meow.alchemy.cauldron.GreatKettleBlock;
import dev.meow.alchemy.cauldron.GreatKettleBlockEntity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;

public final class KettleTest {
    /** The north-west cauldron; the kettle takes x 1–2, z 1–2 at y 2, campfires below. */
    private static final BlockPos NW = new BlockPos(1, 2, 1);

    private static void build(GameTestHelper test, Block fire) {
        for (var part : GreatKettle.Part.values()) {
            var at = NW.offset(part.dx, 0, part.dz);
            if (fire != null) test.setBlock(at.below(), fire);
            test.setBlock(at, Blocks.CAULDRON);
        }
    }

    private static GreatKettleBlockEntity merged(GameTestHelper test) {
        build(test, Blocks.CAMPFIRE);
        test.assertTrue(GreatKettle.merge(test.getLevel(), test.absolutePos(NW.offset(1, 0, 1))), "Four cauldrons on campfires merge");
        return test.getBlockEntity(NW, GreatKettleBlockEntity.class);
    }

    @GameTest
    public void mergingNeedsCampfires(GameTestHelper test) {
        build(test, null);
        test.assertFalse(GreatKettle.merge(test.getLevel(), test.absolutePos(NW)), "No campfires, no kettle");
        test.assertTrue(test.getBlockState(NW).is(Blocks.CAULDRON), "The cauldrons stay");
        test.succeed();
    }

    @GameTest
    public void fourCauldronsMergeIntoOneKettle(GameTestHelper test) {
        merged(test);
        for (var part : GreatKettle.Part.values()) {
            var state = test.getBlockState(NW.offset(part.dx, 0, part.dz));
            test.assertTrue(state.is(GreatKettle.BLOCK) && state.getValue(GreatKettleBlock.PART) == part, "Quarter " + part);
        }
        test.succeed();
    }

    @GameTest
    public void waterBucketsFillNineDoses(GameTestHelper test) {
        var kettle = merged(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 4; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            test.useBlock(NW.offset(1, 0, 0), player);
        }
        test.assertTrue(kettle.doses() == 9, "3 buckets = 9 doses");
        test.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "A 4th bucket does not fit");
        test.assertTrue(test.getBlockState(NW.offset(0, 0, 1)).getValue(GreatKettleBlock.LEVEL) == 3, "All quarters show it full");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        test.useBlock(NW.offset(1, 0, 1), player);
        var bottle = player.getMainHandItem().get(DataComponents.POTION_CONTENTS);
        test.assertTrue(bottle != null && bottle.is(Potions.WATER) && kettle.doses() == 8, "A bottle of water taken out");
        test.succeed();
    }

    @GameTest(maxTicks = 1600)
    public void thrownWartBrewsAllNineDoses(GameTestHelper test) {
        var kettle = merged(test);
        kettle.set(PotionContents.createItemStack(Items.POTION, Potions.WATER), 9);
        test.spawnItem(Items.NETHER_WART, new Vec3(2, 2.6, 2));
        test.succeedWhen(() -> {
            test.assertTrue(test.getEntities(EntityTypes.ITEM).isEmpty(), "The wart went in");
            var contents = kettle.liquid().get(DataComponents.POTION_CONTENTS);
            test.assertTrue(contents != null && contents.is(Potions.AWKWARD) && kettle.doses() == 9, "9 doses of awkward potion");
            test.assertFalse(kettle.brewing(), "The brew is done");
        });
    }

    @GameTest(maxTicks = 1600)
    public void gunpowderMakesSplashPotions(GameTestHelper test) {
        var kettle = merged(test);
        kettle.set(PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS), 6);
        test.spawnItem(Items.GUNPOWDER, new Vec3(2, 2.6, 2));
        test.succeedWhen(() -> test.assertTrue(kettle.liquid().is(Items.SPLASH_POTION) && kettle.doses() == 6,
            "6 doses of splash swiftness"));
    }

    @GameTest
    public void soulCampfiresBrewFaster(GameTestHelper test) {
        build(test, Blocks.SOUL_CAMPFIRE);
        var master = test.absolutePos(NW);
        test.assertTrue(GreatKettle.brewTicks(test.getLevel(), master) == GreatKettle.SOUL_BREW_TICKS, "40 s over soul campfires");
        test.setBlock(NW.below(), Blocks.CAMPFIRE);
        test.assertTrue(GreatKettle.brewTicks(test.getLevel(), master) == GreatKettle.BREW_TICKS, "60 s with an ordinary one");
        test.setBlock(NW.below(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        test.assertTrue(GreatKettle.brewTicks(test.getLevel(), master) == 0, "Waits while one is out");
        test.succeed();
    }

    @GameTest
    public void breakingOneQuarterLeavesCauldrons(GameTestHelper test) {
        merged(test);
        test.destroyBlock(NW.offset(1, 0, 1));
        for (var part : new GreatKettle.Part[]{GreatKettle.Part.NW, GreatKettle.Part.NE, GreatKettle.Part.SW})
            test.assertTrue(test.getBlockState(NW.offset(part.dx, 0, part.dz)).is(Blocks.CAULDRON), part + " is a cauldron again");
        test.succeed();
    }
}
