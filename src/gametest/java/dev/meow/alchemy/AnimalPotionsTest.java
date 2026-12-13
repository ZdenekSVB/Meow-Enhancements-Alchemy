package dev.meow.alchemy;

import dev.meow.alchemy.animal.AnimalForm;
import dev.meow.alchemy.animal.AnimalForms;
import dev.meow.alchemy.animal.AnimalPotions;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;

public final class AnimalPotionsTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private static Holder<Potion> potion(String id) {
        return BuiltInRegistries.POTION.get(MeowAlchemy.id(id)).orElseThrow();
    }

    private static Cow cow(GameTestHelper test) {
        var cow = test.spawn(EntityTypes.COW, AT);
        cow.setNoAi(true);
        return cow;
    }

    @GameTest
    public void animalPotionsHaveRecipes(GameTestHelper test) {
        expect(test, Items.BONE_MEAL, "growth");
        expect(test, Items.WHEAT, "fertility");
        expect(test, Items.GOLDEN_DANDELION, "youth");
        expect(test, Items.FEATHER, "hen_form");
        expect(test, Items.RABBIT_HIDE, "rabbit_form");
        expect(test, Items.WHEAT_SEEDS, "parrot_form");
        var level = test.getLevel();
        var longer = new BrewingInput(PotionContents.createItemStack(Items.POTION, potion("hen_form")), new ItemStack(Items.REDSTONE));
        test.assertTrue(level.getServer().getRecipeManager().getRecipeFor(RecipeType.BREWING, longer, level).isPresent(), "Hen Form lasts longer with redstone");
        // Sex Change exists only with Animal Genetics (-PwithMods loads it): potion and chorus fruit recipe come and go together.
        boolean genetics = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("meow_genetics");
        test.assertTrue(BuiltInRegistries.POTION.get(MeowAlchemy.id("sex_change")).isPresent() == genetics, "Sex Change only with Animal Genetics");
        var chorus = new BrewingInput(PotionContents.createItemStack(Items.POTION, Potions.AWKWARD), new ItemStack(Items.CHORUS_FRUIT));
        test.assertTrue(level.getServer().getRecipeManager().getRecipeFor(RecipeType.BREWING, chorus, level).isPresent() == genetics,
            "Chorus fruit brews Sex Change only with Animal Genetics");
        test.succeed();
    }

    private static void expect(GameTestHelper test, Item reagent, String id) {
        var level = test.getLevel();
        var input = new BrewingInput(PotionContents.createItemStack(Items.POTION, Potions.AWKWARD), new ItemStack(reagent));
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.BREWING, input, level);
        test.assertTrue(recipe.isPresent(), "Awkward + " + reagent + " has a recipe");
        var contents = recipe.get().value().assemble(input).get(DataComponents.POTION_CONTENTS);
        test.assertTrue(contents != null && contents.is(potion(id)), "Awkward + " + reagent + " gives " + id);
    }

    @GameTest
    public void growthAndFertility(GameTestHelper test) {
        var calf = cow(test);
        calf.setAge(-24000);
        AnimalPotions.GROWTH.value().applyInstantaneousEffect(test.getLevel(), null, null, calf, 0, 1);
        test.assertFalse(calf.isBaby(), "Growth makes the calf an adult");
        var mother = cow(test);
        mother.setAge(6000);
        AnimalPotions.FERTILITY.value().applyInstantaneousEffect(test.getLevel(), null, null, mother, 0, 1);
        test.assertTrue(mother.getAge() == 0 && mother.canFallInLove(), "Fertility ends the breeding cooldown");
        test.succeed();
    }

    @GameTest
    public void youthMakesAnAdultYoungForAWhile(GameTestHelper test) {
        var cow = cow(test);
        cow.addEffect(new MobEffectInstance(AnimalPotions.YOUTH, 100));
        test.assertTrue(cow.isBaby(), "Youth makes the cow a calf");
        cow.removeEffect(AnimalPotions.YOUTH);
        test.assertFalse(cow.isBaby(), "Without Youth it is an adult again");
        test.assertTrue(cow.getAttached(AnimalForms.YOUNG) == null, "The mark is gone");
        test.succeed();
    }

    @GameTest
    public void henFormChangesBodyAndComesBack(GameTestHelper test) {
        var cow = cow(test);
        cow.setHealth(5);
        cow.addEffect(new MobEffectInstance(AnimalPotions.FORMS.get(AnimalForm.HEN), 200));
        test.assertTrue(AnimalForms.form(cow) == AnimalForm.HEN, "The cow is a hen");
        test.assertTrue(cow.getMaxHealth() == 4, "It has a hen's health, not " + cow.getMaxHealth());
        test.assertTrue(cow.getHealth() == 2, "Half hurt stays half hurt: " + cow.getHealth());
        test.assertTrue(cow.getBbHeight() == EntityTypes.CHICKEN.getDimensions().height(), "It is hen-sized");
        test.assertFalse(cow.canFallInLove(), "A transformed cow does not breed");
        cow.removeEffect(AnimalPotions.FORMS.get(AnimalForm.HEN));
        test.assertTrue(AnimalForms.form(cow) == null && cow.getMaxHealth() == 10 && cow.getHealth() == 5, "Back to a half-hurt cow");
        test.assertTrue(cow.getBbHeight() == EntityTypes.COW.getDimensions().height(), "Cow-sized again");
        test.succeed();
    }

    @GameTest
    public void transformedCowDropsHenLoot(GameTestHelper test) {
        var cow = cow(test);
        cow.addEffect(new MobEffectInstance(AnimalPotions.FORMS.get(AnimalForm.HEN), 200));
        cow.kill(test.getLevel());
        test.assertItemEntityNotPresent(Items.BEEF, AT, 3);
        test.assertItemEntityNotPresent(Items.LEATHER, AT, 3);
        test.assertItemEntityPresent(Items.CHICKEN, AT, 3);
        test.succeed();
    }

    @GameTest
    public void anotherFormReplacesTheFirst(GameTestHelper test) {
        var cow = cow(test);
        cow.addEffect(new MobEffectInstance(AnimalPotions.FORMS.get(AnimalForm.HEN), 200));
        cow.addEffect(new MobEffectInstance(AnimalPotions.FORMS.get(AnimalForm.RABBIT), 200));
        test.assertTrue(AnimalForms.form(cow) == AnimalForm.RABBIT, "The latest potion wins");
        test.assertFalse(cow.hasEffect(AnimalPotions.FORMS.get(AnimalForm.HEN)), "The hen effect is gone");
        test.assertTrue(cow.getMaxHealth() == 3, "A rabbit's health");
        var chicken = test.spawn(EntityTypes.CHICKEN, AT);
        chicken.addEffect(new MobEffectInstance(AnimalPotions.FORMS.get(AnimalForm.HEN), 200));
        test.assertTrue(AnimalForms.form(chicken) == null, "A chicken stays a chicken");
        test.succeed();
    }

    @GameTest(maxTicks = 200)
    public void foxesHuntTransformedHens(GameTestHelper test) {
        var cow = cow(test);
        cow.addEffect(new MobEffectInstance(AnimalPotions.FORMS.get(AnimalForm.HEN), 400));
        var fox = test.spawn(EntityTypes.FOX, new BlockPos(3, 2, 3));
        test.succeedWhen(() -> test.assertTrue(fox.getTarget() == cow, "The fox goes for the hen-cow"));
    }

    @GameTest
    public void playerHenLaysEggsWithACooldown(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var at = test.absolutePos(AT);
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        player.addEffect(new MobEffectInstance(AnimalPotions.FORMS.get(AnimalForm.HEN), 1800));
        test.assertTrue(player.getMaxHealth() == 4, "A hen-player has two hearts");
        AnimalForms.tick(player, true);
        AnimalForms.tick(player, true);
        int eggs = test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(3),
            e -> e.getItem().is(Items.EGG)).size();
        test.assertTrue(eggs == 1, "One egg, then the cooldown: " + eggs);
        player.removeEffect(AnimalPotions.FORMS.get(AnimalForm.HEN));
        test.assertTrue(player.getMaxHealth() == 20, "Back to ten hearts");
        var rabbit = AnimalPotions.FORMS.get(AnimalForm.RABBIT);
        player.addEffect(new MobEffectInstance(rabbit, 200));
        test.assertTrue(player.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.42 + 0.2, "A rabbit-player jumps higher");
        test.succeed();
    }
}
