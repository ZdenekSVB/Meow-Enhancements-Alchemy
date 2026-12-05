package dev.meow.alchemy;

import dev.meow.alchemy.cauldron.PotionCauldron;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;

public final class CauldronTest {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static ItemStack potion(Holder<Potion> potion) {
        return PotionContents.createItemStack(Items.POTION, potion);
    }

    /** An empty cauldron with one bottle of the potion poured in by the returned player. */
    private static Player start(GameTestHelper test, Holder<Potion> potion) {
        test.setBlock(POS, Blocks.CAULDRON);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, potion(potion));
        PotionCauldron.startFromEmpty(test.getLevel(), test.absolutePos(POS), player, InteractionHand.MAIN_HAND,
            player.getMainHandItem());
        return player;
    }

    private static int fill(GameTestHelper test) {
        return PotionCauldron.level(test.getBlockState(POS));
    }

    private static boolean holds(GameTestHelper test, Holder<Potion> potion) {
        return PotionCauldron.contents(test.getLevel(), test.absolutePos(POS)).is(potion);
    }

    @GameTest
    public void threeBottlesFillTheCauldron(GameTestHelper test) {
        var player = start(test, Potions.SWIFTNESS);
        test.assertTrue(fill(test) == 1 && holds(test, Potions.SWIFTNESS), "One bottle = level 1 of swiftness");
        test.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "The bottle comes back empty");
        for (int i = 0; i < 3; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, potion(Potions.SWIFTNESS));
            test.useBlock(POS, player);
        }
        test.assertTrue(fill(test) == 3, "Full after 3 bottles");
        test.assertTrue(player.getMainHandItem().is(Items.POTION), "A 4th bottle stays in hand");
        test.succeed();
    }

    @GameTest
    public void otherPotionIsRefused(GameTestHelper test) {
        var player = start(test, Potions.SWIFTNESS);
        player.setItemInHand(InteractionHand.MAIN_HAND, potion(Potions.HEALING));
        test.useBlock(POS, player);
        test.assertTrue(fill(test) == 1 && holds(test, Potions.SWIFTNESS), "Still 1 level of swiftness");
        test.assertTrue(player.getMainHandItem().is(Items.POTION), "The healing bottle stays in hand");
        test.succeed();
    }

    @GameTest
    public void waterStaysVanilla(GameTestHelper test) {
        test.setBlock(POS, Blocks.CAULDRON);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, potion(Potions.WATER));
        PotionCauldron.startFromEmpty(test.getLevel(), test.absolutePos(POS), player, InteractionHand.MAIN_HAND,
            player.getMainHandItem());
        test.assertTrue(test.getBlockState(POS).is(Blocks.CAULDRON), "A water bottle is left to vanilla");
        test.useBlock(POS, player);
        test.assertTrue(test.getBlockState(POS).is(Blocks.WATER_CAULDRON), "And vanilla fills a water cauldron");
        test.succeed();
    }

    @GameTest
    public void bottlesTakeThePotionBack(GameTestHelper test) {
        var player = start(test, Potions.SWIFTNESS);
        player.setItemInHand(InteractionHand.MAIN_HAND, potion(Potions.SWIFTNESS));
        test.useBlock(POS, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        test.useBlock(POS, player);
        var bottle = player.getMainHandItem().get(DataComponents.POTION_CONTENTS);
        test.assertTrue(bottle != null && bottle.is(Potions.SWIFTNESS) && fill(test) == 1, "A bottle of swiftness, 1 level left");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        test.useBlock(POS, player);
        test.assertTrue(test.getBlockState(POS).is(Blocks.CAULDRON), "The last bottle leaves an empty vanilla cauldron");
        test.succeed();
    }

    @GameTest
    public void arrowsAreTippedSixteenPerLevel(GameTestHelper test) {
        var player = start(test, Potions.POISON);
        player.setItemInHand(InteractionHand.MAIN_HAND, potion(Potions.POISON));
        test.useBlock(POS, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ARROW, 40));
        test.useBlock(POS, player);
        test.assertTrue(player.getMainHandItem().is(Items.ARROW) && player.getMainHandItem().getCount() == 24, "16 arrows taken");
        test.assertTrue(player.getInventory().countItem(Items.TIPPED_ARROW) == 16, "16 tipped arrows");
        test.assertTrue(fill(test) == 1, "One level used");
        var contents = player.getInventory().getItem(firstTipped(player)).get(DataComponents.POTION_CONTENTS);
        test.assertTrue(contents != null && contents.is(Potions.POISON), "Tipped with poison");
        test.succeed();
    }

    private static int firstTipped(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (player.getInventory().getItem(i).is(Items.TIPPED_ARROW)) return i;
        return 0;
    }

    @GameTest(maxTicks = 900)
    public void bathGivesTheEffectAndDrains(GameTestHelper test) {
        start(test, Potions.SWIFTNESS);
        test.setBlock(POS, test.getBlockState(POS).setValue(LayeredCauldronBlock.LEVEL, 2));
        var pig = test.spawn(EntityTypes.PIG, POS);
        pig.setNoAi(true);
        test.succeedWhen(() -> {
            test.assertTrue(pig.hasEffect(MobEffects.SPEED), "The pig in the cauldron is swift");
            test.assertTrue(fill(test) == 1, "After 30 s inside one level is gone");
        });
    }
}
