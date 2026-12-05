package dev.meow.alchemy;

import dev.meow.alchemy.cauldron.GreatKettle;
import dev.meow.alchemy.cauldron.GreatKettleBlockEntity;
import dev.meow.alchemy.cauldron.PotionCauldron;
import dev.meow.alchemy.coating.WeaponCoating;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;

public final class CoatingTest {
    /** Inventory slot 9, which is also slot 9 of the player's inventory menu. */
    private static final int SLOT = 9;

    private static ItemStack potion(Holder<Potion> potion) {
        return PotionContents.createItemStack(Items.POTION, potion);
    }

    private static int hits(ItemStack weapon) {
        var coating = WeaponCoating.coating(weapon);
        return coating == null ? 0 : coating.hits();
    }

    /** Clicks the stack onto the weapon in slot 9 and returns what is left on the cursor. */
    private static ItemStack clickOn(Player player, ItemStack carried) {
        player.inventoryMenu.setCarried(carried);
        player.inventoryMenu.clicked(SLOT, 0, ContainerInput.PICKUP, player);
        return player.inventoryMenu.getCarried();
    }

    @GameTest
    public void clickingPotionsCoatsAndWaterWashes(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(SLOT, new ItemStack(Items.IRON_SWORD));
        var cursor = clickOn(player, potion(Potions.POISON));
        var sword = player.getInventory().getItem(SLOT);
        test.assertTrue(sword.is(Items.IRON_SWORD) && hits(sword) == 8, "A bottle gives 8 hits");
        test.assertTrue(cursor.is(Items.GLASS_BOTTLE), "The bottle comes back empty");
        clickOn(player, potion(Potions.POISON));
        test.assertTrue(hits(sword) == 16, "The same potion tops it up to 16");
        cursor = clickOn(player, potion(Potions.WEAKNESS));
        test.assertTrue(hits(sword) == 16 && WeaponCoating.coating(sword).potion().is(Potions.POISON), "Another potion does not go on");
        test.assertTrue(cursor.is(Items.POTION) && player.getInventory().getItem(SLOT) == sword, "Nothing is swapped");
        cursor = clickOn(player, potion(Potions.WATER));
        test.assertTrue(WeaponCoating.coating(sword) == null && cursor.is(Items.GLASS_BOTTLE), "Water washes it off");
        test.succeed();
    }

    @GameTest
    public void milkWashesTheCoatingOff(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var axe = new ItemStack(Items.DIAMOND_AXE);
        WeaponCoating.apply(axe, new PotionContents(Potions.SLOWNESS), 8);
        player.getInventory().setItem(SLOT, axe);
        var cursor = clickOn(player, new ItemStack(Items.MILK_BUCKET));
        test.assertTrue(WeaponCoating.coating(player.getInventory().getItem(SLOT)) == null, "Milk washes it off");
        test.assertTrue(cursor.is(Items.BUCKET), "The bucket comes back");
        test.succeed();
    }

    @GameTest
    public void onlyMeleeWeaponsTakeACoating(GameTestHelper test) {
        for (var item : new net.minecraft.world.item.Item[]{Items.WOODEN_SWORD, Items.NETHERITE_AXE, Items.IRON_SPEAR, Items.MACE, Items.TRIDENT})
            test.assertTrue(WeaponCoating.coatable(new ItemStack(item)), item + " takes a coating");
        test.assertFalse(WeaponCoating.coatable(new ItemStack(Items.IRON_PICKAXE)), "A pickaxe does not");
        var sword = new ItemStack(Items.IRON_SWORD);
        test.assertTrue(WeaponCoating.apply(sword, new PotionContents(Potions.AWKWARD), 8) == WeaponCoating.Result.NO, "An awkward potion has nothing to coat with");
        test.succeed();
    }

    @GameTest
    public void dippingInTheCauldronGivesSixteen(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, Blocks.CAULDRON);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, potion(Potions.POISON));
        PotionCauldron.startFromEmpty(test.getLevel(), test.absolutePos(pos), player, InteractionHand.MAIN_HAND, player.getMainHandItem());
        test.setBlock(pos, test.getBlockState(pos).setValue(LayeredCauldronBlock.LEVEL, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        test.useBlock(pos, player);
        test.assertTrue(hits(player.getMainHandItem()) == 16, "Dipped = 16 hits");
        test.assertTrue(PotionCauldron.level(test.getBlockState(pos)) == 2, "One level used");
        test.useBlock(pos, player);
        test.assertTrue(PotionCauldron.level(test.getBlockState(pos)) == 2, "A full coating takes no more");
        test.succeed();
    }

    @GameTest
    public void dippingInTheKettleUsesOneDose(GameTestHelper test) {
        var nw = new BlockPos(1, 2, 1);
        for (var part : GreatKettle.Part.values()) {
            test.setBlock(nw.offset(part.dx, -1, part.dz), Blocks.CAMPFIRE);
            test.setBlock(nw.offset(part.dx, 0, part.dz), Blocks.CAULDRON);
        }
        test.assertTrue(GreatKettle.merge(test.getLevel(), test.absolutePos(nw)), "The kettle is built");
        var kettle = test.getBlockEntity(nw, GreatKettleBlockEntity.class);
        kettle.set(potion(Potions.WEAKNESS), 9);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        test.useBlock(nw.offset(1, 0, 1), player);
        test.assertTrue(hits(player.getMainHandItem()) == 16 && kettle.doses() == 8, "16 hits for one dose");
        test.succeed();
    }

    @GameTest
    public void eachHitAddsThreeSecondsUpToThePotion(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var sword = new ItemStack(Items.IRON_SWORD);
        WeaponCoating.apply(sword, new PotionContents(Potions.POISON), 8);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var pig = test.spawn(EntityTypes.PIG, new BlockPos(1, 2, 1));
        pig.hurtServer(test.getLevel(), test.getLevel().damageSources().playerAttack(player), 0.5F);
        var poison = pig.getEffect(MobEffects.POISON);
        test.assertTrue(poison != null && poison.getDuration() == WeaponCoating.TICKS_PER_HIT, "One hit = 3 s of poison");
        test.assertTrue(hits(player.getMainHandItem()) == 7, "One hit used");
        var level = test.getLevel();
        for (int i = 0; i < 20; i++) WeaponCoating.give(level, new PotionContents(Potions.POISON), player, pig);
        test.assertTrue(pig.getEffect(MobEffects.POISON).getDuration() == 900, "Never longer than the potion's 45 s");
        test.succeed();
    }

    @GameTest
    public void theLastHitUsesTheCoatingUp(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.set(WeaponCoating.COATING, new WeaponCoating.Coating(new PotionContents(Potions.WEAKNESS), 1));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var pig = test.spawn(EntityTypes.PIG, new BlockPos(1, 2, 1));
        pig.hurtServer(test.getLevel(), test.getLevel().damageSources().playerAttack(player), 0.5F);
        test.assertTrue(pig.hasEffect(MobEffects.WEAKNESS), "The last hit still counts");
        test.assertTrue(WeaponCoating.coating(player.getMainHandItem()) == null, "Then the coating is gone");
        test.succeed();
    }
}
