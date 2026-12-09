package dev.meow.alchemy;

import dev.meow.alchemy.vapors.PotentVapors;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;

public final class VaporsTest {
    private static ItemStack lingering(net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potion) {
        return PotionContents.createItemStack(Items.LINGERING_POTION, potion);
    }

    @GameTest(maxTicks = 600)
    public void dragonsBreathMakesALingeringPotionPotent(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, Blocks.BREWING_STAND);
        var stand = test.getBlockEntity(pos, BrewingStandBlockEntity.class);
        stand.setItem(0, lingering(Potions.REGENERATION));
        stand.setItem(1, lingering(Potions.WATER));
        stand.setItem(2, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS));
        stand.setItem(3, new ItemStack(Items.DRAGON_BREATH));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        test.succeedWhen(() -> {
            var potent = stand.getItem(0);
            test.assertTrue(PotentVapors.isPotent(potent), "Regeneration became potent");
            test.assertTrue(Boolean.TRUE.equals(potent.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE)), "It glints");
            test.assertTrue(potent.get(DataComponents.POTION_CONTENTS).is(Potions.REGENERATION), "It is still regeneration");
            test.assertFalse(PotentVapors.isPotent(stand.getItem(1)), "Water has no effect to strengthen");
            test.assertTrue(stand.getItem(2).is(Items.LINGERING_POTION) && !PotentVapors.isPotent(stand.getItem(2)),
                "Splash still turns into plain lingering in the same round");
            test.assertTrue(stand.getItem(3).is(Items.GLASS_BOTTLE), "The breath leaves its bottle, as in vanilla");
        });
    }

    @GameTest
    public void aPotentPotionCannotGetStronger(GameTestHelper test) {
        var level = test.getLevel();
        var breath = new ItemStack(Items.DRAGON_BREATH);
        var potent = AlchemyBrewing.result(level, null, lingering(Potions.STRONG_POISON), breath);
        test.assertTrue(potent != null && PotentVapors.isPotent(potent), "Lingering + breath is potent");
        test.assertTrue(AlchemyBrewing.result(level, null, potent, breath) == null, "Breath again does nothing");
        test.assertTrue(AlchemyBrewing.result(level, null, PotionContents.createItemStack(Items.POTION, Potions.POISON), breath) == null,
            "A drinkable potion does not take breath");
        var name = potent.getHoverName().getContents();
        test.assertTrue(name instanceof TranslatableContents t && t.getKey().equals(PotentVapors.NAME_KEY + "poison")
            || name instanceof TranslatableContents f && f.getKey().equals(PotentVapors.FALLBACK_KEY), "It has a potent name: " + name);
        test.succeed();
    }

    @GameTest
    public void aPotentCloudKeepsItsSize(GameTestHelper test) {
        var level = test.getLevel();
        var plainAt = test.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(new BlockPos(1, 2, 1)));
        var potentAt = test.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(new BlockPos(3, 2, 3)));
        var plain = lingering(Potions.REGENERATION);
        var potent = PotentVapors.strengthen(lingering(Potions.REGENERATION));
        for (var shot : new Object[][] {{plain, plainAt}, {potent, potentAt}}) {
            var stack = (ItemStack) shot[0];
            var at = (net.minecraft.world.phys.Vec3) shot[1];
            var thrown = new ThrownLingeringPotion(level, at.x, at.y, at.z, stack);
            thrown.onHitAsPotion(level, stack, BlockHitResult.miss(at, Direction.UP, BlockPos.containing(at)));
        }
        AreaEffectCloud plainCloud = null, potentCloud = null;
        for (var cloud : test.getEntities(EntityTypes.AREA_EFFECT_CLOUD)) {
            if (cloud.position().distanceTo(plainAt) < 0.5) plainCloud = cloud;
            if (cloud.position().distanceTo(potentAt) < 0.5) potentCloud = cloud;
        }
        test.assertTrue(plainCloud != null && potentCloud != null, "Both potions left a cloud");
        test.assertTrue(plainCloud.getRadiusPerTick() < 0 && plainCloud.getRadiusOnUse() < 0, "A plain cloud shrinks");
        test.assertTrue(potentCloud.getRadiusPerTick() == 0 && potentCloud.getRadiusOnUse() == 0, "A potent cloud does not");
        test.assertTrue(potentCloud.getRadius() == plainCloud.getRadius() && potentCloud.getDuration() == plainCloud.getDuration(),
            "Same size and time to start with");
        test.succeed();
    }
}
