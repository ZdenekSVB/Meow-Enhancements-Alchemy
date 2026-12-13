package dev.meow.alchemy;

import dev.meow.alchemy.cauldron.GreatKettle;
import dev.meow.alchemy.cauldron.GreatKettleBlock;
import dev.meow.alchemy.cauldron.GreatKettleBlockEntity;
import dev.meow.alchemy.cauldron.GreatKettleFireBlock;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.BlockItem;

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
            var fire = test.getBlockState(NW.offset(part.dx, -1, part.dz));
            test.assertTrue(fire.is(GreatKettle.FIRE) && fire.getValue(GreatKettleFireBlock.PART) == part
                && fire.getValue(GreatKettleFireBlock.LIT), "The campfire under " + part + " is part of one lit fire");
        }
        test.succeed();
    }

    /** Places a block from its item as a player would, clicking the top of the block below. */
    private static void place(GameTestHelper test, net.minecraft.world.entity.player.Player player, net.minecraft.world.item.Item item, BlockPos at) {
        var stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var below = test.absolutePos(at.below());
        var hit = new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false);
        ((BlockItem) item).place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit));
    }

    @GameTest
    public void placingTheLastCauldronMergesByItself(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.CREATIVE);
        for (var part : GreatKettle.Part.values()) test.setBlock(NW.offset(part.dx, -1, part.dz), Blocks.CAMPFIRE);
        place(test, player, Items.CAULDRON, NW);
        place(test, player, Items.CAULDRON, NW.offset(1, 0, 0));
        place(test, player, Items.CAULDRON, NW.offset(0, 0, 1));
        test.assertTrue(test.getBlockState(NW).is(Blocks.CAULDRON), "Three cauldrons are not a kettle yet");
        place(test, player, Items.CAULDRON, NW.offset(1, 0, 1));
        test.assertTrue(test.getBlockState(NW).is(GreatKettle.BLOCK) && test.getBlockState(NW.below()).is(GreatKettle.FIRE),
            "The fourth cauldron makes the kettle and its fire");
        test.succeed();
    }

    @GameTest
    public void placingTheLastCampfireMergesToo(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.CREATIVE);
        for (var part : GreatKettle.Part.values()) test.setBlock(NW.offset(part.dx, 0, part.dz), Blocks.CAULDRON);
        test.setBlock(NW.offset(0, -1, 0), Blocks.SOUL_CAMPFIRE);
        test.setBlock(NW.offset(1, -1, 0), Blocks.SOUL_CAMPFIRE);
        test.setBlock(NW.offset(0, -1, 1), Blocks.SOUL_CAMPFIRE);
        // the last one goes in from the side, under the cauldron
        var stack = new ItemStack(Items.SOUL_CAMPFIRE);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var beside = test.absolutePos(NW.offset(2, -1, 1));
        test.setBlock(NW.offset(2, -1, 1), Blocks.STONE);
        var hit = new BlockHitResult(Vec3.atCenterOf(beside).add(-0.5, 0, 0), Direction.WEST, beside, false);
        ((BlockItem) Items.SOUL_CAMPFIRE).place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit));
        test.assertTrue(test.getBlockState(NW).is(GreatKettle.BLOCK), "The fourth campfire makes the kettle");
        test.assertTrue(GreatKettle.brewTicks(test.getLevel(), test.absolutePos(NW)) == GreatKettle.SOUL_BREW_TICKS, "Four soul campfires brew in 40 s");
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
        test.assertTrue(test.getBlockState(NW.offset(0, 0, 1)).getValue(GreatKettleBlock.LEVEL) == 9, "All quarters show it full");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        test.useBlock(NW.offset(1, 0, 1), player);
        var bottle = player.getMainHandItem().get(DataComponents.POTION_CONTENTS);
        test.assertTrue(bottle != null && bottle.is(Potions.WATER) && kettle.doses() == 8, "A bottle of water taken out");
        test.assertTrue(test.getBlockState(NW).getValue(GreatKettleBlock.LEVEL) == 8, "The liquid sinks a step for every dose");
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

    @GameTest
    public void somethingThatBrewsNothingIsThrownOut(GameTestHelper test) {
        var kettle = merged(test);
        kettle.set(PotionContents.createItemStack(Items.POTION, Potions.WATER), 3);
        test.spawnItem(Items.DIRT, new Vec3(2, 2.6, 2));
        test.succeedWhen(() -> {
            var items = test.getEntities(EntityTypes.ITEM);
            test.assertTrue(items.size() == 1 && items.getFirst().entityTags().contains("meow_alchemy.kettle_rejected")
                && items.getFirst().getDeltaMovement().y > 0, "The dirt is thrown up out of the kettle");
            test.assertFalse(kettle.brewing(), "Nothing brews");
        });
    }

    @GameTest(maxTicks = 2800)
    public void anIngredientThrownWhileBrewingWaitsItsTurn(GameTestHelper test) {
        var kettle = merged(test);
        kettle.set(PotionContents.createItemStack(Items.POTION, Potions.WATER), 9);
        test.spawnItem(Items.NETHER_WART, new Vec3(2, 2.6, 2));
        test.runAfterDelay(40, () -> {
            test.assertTrue(kettle.brewing(), "The wart brews");
            test.spawnItem(Items.SUGAR, new Vec3(2, 2.6, 2));
        });
        test.runAfterDelay(100, () -> test.assertTrue(test.getEntities(EntityTypes.ITEM).size() == 1, "The sugar waits on the surface"));
        test.succeedWhen(() -> {
            var contents = kettle.liquid().get(DataComponents.POTION_CONTENTS);
            test.assertTrue(contents != null && contents.is(Potions.SWIFTNESS) && !kettle.brewing(), "Then the sugar made swiftness");
            test.assertTrue(test.getEntities(EntityTypes.ITEM).isEmpty(), "Nothing is left over");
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
        test.setBlock(NW.offset(1, -1, 1), Blocks.CAMPFIRE);
        GreatKettle.merge(test.getLevel(), test.absolutePos(NW));
        var master = test.absolutePos(NW);
        test.assertTrue(GreatKettle.brewTicks(test.getLevel(), master) == GreatKettle.BREW_TICKS, "60 s with one ordinary campfire");
        test.destroyBlock(NW.offset(1, 0, 1));
        test.assertTrue(test.getBlockState(NW.offset(1, -1, 1)).is(Blocks.CAMPFIRE) && test.getBlockState(NW.below()).is(Blocks.SOUL_CAMPFIRE),
            "Each campfire comes back as it was");
        test.setBlock(NW.offset(1, -1, 1), Blocks.SOUL_CAMPFIRE);
        test.setBlock(NW.offset(1, 0, 1), Blocks.CAULDRON);
        GreatKettle.merge(test.getLevel(), test.absolutePos(NW));
        test.assertTrue(GreatKettle.brewTicks(test.getLevel(), master) == GreatKettle.SOUL_BREW_TICKS, "40 s over four soul campfires");
        test.succeed();
    }

    @GameTest
    public void shovelPutsTheFireOutAndFlintLightsIt(GameTestHelper test) {
        merged(test);
        var master = test.absolutePos(NW);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
        test.useBlock(NW.offset(1, -1, 0), player);
        test.assertTrue(GreatKettle.brewTicks(test.getLevel(), master) == 0, "Out: the brew waits");
        for (var part : GreatKettle.Part.values())
            test.assertFalse(test.getBlockState(NW.offset(part.dx, -1, part.dz)).getValue(GreatKettleFireBlock.LIT), part + " is out too");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
        test.useBlock(NW.offset(0, -1, 1), player);
        test.assertTrue(GreatKettle.brewTicks(test.getLevel(), master) == GreatKettle.BREW_TICKS, "Lit again");
        test.succeed();
    }

    @GameTest
    public void breakingTheFireLeavesCauldronsOnCampfires(GameTestHelper test) {
        var kettle = merged(test);
        kettle.set(PotionContents.createItemStack(Items.POTION, Potions.WATER), 3);
        test.destroyBlock(NW.offset(0, -1, 1));
        for (var part : GreatKettle.Part.values()) {
            test.assertTrue(test.getBlockState(NW.offset(part.dx, 0, part.dz)).is(Blocks.CAULDRON), part + " is a cauldron again");
            if (part != GreatKettle.Part.SW)
                test.assertTrue(test.getBlockState(NW.offset(part.dx, -1, part.dz)).is(Blocks.CAMPFIRE), part + " has its campfire again");
        }
        test.succeed();
    }

    @GameTest
    public void breakingOneQuarterLeavesCauldrons(GameTestHelper test) {
        merged(test);
        test.destroyBlock(NW.offset(1, 0, 1));
        for (var part : new GreatKettle.Part[]{GreatKettle.Part.NW, GreatKettle.Part.NE, GreatKettle.Part.SW})
            test.assertTrue(test.getBlockState(NW.offset(part.dx, 0, part.dz)).is(Blocks.CAULDRON), part + " is a cauldron again");
        for (var part : GreatKettle.Part.values())
            test.assertTrue(test.getBlockState(NW.offset(part.dx, -1, part.dz)).is(Blocks.CAMPFIRE), part + " has its campfire again");
        test.succeed();
    }
}
