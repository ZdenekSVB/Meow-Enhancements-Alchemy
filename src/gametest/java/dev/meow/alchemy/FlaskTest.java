package dev.meow.alchemy;

import dev.meow.alchemy.flask.AlchemyFlask;
import dev.meow.alchemy.pouch.PotionPouch;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

public final class FlaskTest {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static ItemStack potion(Holder<Potion> potion) {
        return PotionContents.createItemStack(Items.POTION, potion);
    }

    private static ItemStack flask(Holder<Potion> potion, int doses) {
        var flask = new ItemStack(AlchemyFlask.ITEM);
        AlchemyFlask.fill(flask, new PotionContents(potion), doses);
        return flask;
    }

    private static boolean holds(ItemStack flask, Holder<Potion> potion) {
        var contents = AlchemyFlask.contents(flask);
        return contents != null && contents.is(potion);
    }

    @GameTest
    public void flaskIsCraftable(GameTestHelper test) {
        var grid = new ArrayList<ItemStack>();
        for (var item : List.of(Items.AIR, Items.STRING, Items.AIR, Items.GLASS, Items.AIR, Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS))
            grid.add(item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item));
        var input = CraftingInput.of(3, 3, grid);
        var recipe = test.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, test.getLevel());
        test.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(AlchemyFlask.ITEM), "Flask is craftable");
        test.succeed();
    }

    @GameTest
    public void bottlesPourInOneDoseEach(GameTestHelper test) {
        var flask = new ItemStack(AlchemyFlask.ITEM);
        test.assertFalse(AlchemyFlask.pour(flask, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SWIFTNESS)), "Splash stays out");
        test.assertTrue(AlchemyFlask.pour(flask, potion(Potions.SWIFTNESS)), "An empty flask takes any potion");
        test.assertFalse(AlchemyFlask.pour(flask, potion(Potions.HEALING)), "Only the same potion goes in");
        test.assertTrue(AlchemyFlask.pour(flask, potion(Potions.SWIFTNESS)) && AlchemyFlask.pour(flask, potion(Potions.SWIFTNESS)), "Up to 3");
        test.assertFalse(AlchemyFlask.pour(flask, potion(Potions.SWIFTNESS)), "A full flask takes no more");
        test.assertTrue(AlchemyFlask.doses(flask) == 3 && holds(flask, Potions.SWIFTNESS), "3 doses of swiftness");
        test.succeed();
    }

    @GameTest
    public void drinkingTakesOneDose(GameTestHelper test) {
        var flask = flask(Potions.SWIFTNESS, 2);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        test.assertTrue(AlchemyFlask.drink(test.getLevel(), player, flask), "First dose");
        test.assertTrue(player.hasEffect(MobEffects.SPEED) && AlchemyFlask.doses(flask) == 1, "Effect and one dose left");
        test.assertTrue(AlchemyFlask.drink(test.getLevel(), player, flask), "Last dose");
        test.assertTrue(AlchemyFlask.doses(flask) == 0 && !flask.has(DataComponents.POTION_CONTENTS), "The flask is empty again");
        test.assertFalse(AlchemyFlask.drink(test.getLevel(), player, flask), "Nothing left to drink");
        test.assertTrue(AlchemyFlask.pour(flask, potion(Potions.HEALING)), "An emptied flask takes a new potion");
        test.succeed();
    }

    @GameTest(maxTicks = 600)
    public void standBrewsTheWholeFlask(GameTestHelper test) {
        test.setBlock(POS, Blocks.BREWING_STAND);
        var stand = test.getBlockEntity(POS, BrewingStandBlockEntity.class);
        stand.setItem(0, flask(Potions.WATER, 3));
        stand.setItem(1, potion(Potions.WATER));
        stand.setItem(3, new ItemStack(Items.NETHER_WART));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        test.succeedWhen(() -> {
            var flask = stand.getItem(0);
            test.assertTrue(flask.is(AlchemyFlask.ITEM) && holds(flask, Potions.AWKWARD), "The flask is awkward");
            test.assertTrue(AlchemyFlask.doses(flask) == 3, "All 3 doses were brewed");
            var bottle = stand.getItem(1).get(DataComponents.POTION_CONTENTS);
            test.assertTrue(bottle != null && bottle.is(Potions.AWKWARD), "The bottle next to it brews too");
            test.assertTrue(stand.getItem(3).isEmpty(), "One nether wart for both");
        });
    }

    @GameTest(maxTicks = 600)
    public void flaskAloneBrewsWithoutPlans(GameTestHelper test) {
        test.setBlock(POS, Blocks.BREWING_STAND);
        var stand = test.getBlockEntity(POS, BrewingStandBlockEntity.class);
        stand.setItem(2, flask(Potions.AWKWARD, 2));
        stand.setItem(3, new ItemStack(Items.SUGAR));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        test.succeedWhen(() -> test.assertTrue(holds(stand.getItem(2), Potions.SWIFTNESS) && AlchemyFlask.doses(stand.getItem(2)) == 2,
            "Awkward flask + sugar = 2 doses of swiftness"));
    }

    @GameTest
    public void gunpowderLeavesTheFlaskAlone(GameTestHelper test) {
        test.setBlock(POS, Blocks.BREWING_STAND);
        var stand = test.getBlockEntity(POS, BrewingStandBlockEntity.class);
        stand.setItem(0, flask(Potions.SWIFTNESS, 3));
        stand.setItem(3, new ItemStack(Items.GUNPOWDER));
        test.assertFalse(AlchemyBrewing.canBrew(test.getLevel(), stand), "A flask does not turn into splash potions");
        test.succeed();
    }

    @GameTest
    public void pouchDrinksAFlaskDoseByDose(GameTestHelper test) {
        var pouch = new ItemStack(PotionPouch.LEATHER);
        test.assertFalse(PotionPouch.insert(pouch, new ItemStack(AlchemyFlask.ITEM)), "An empty flask stays out");
        test.assertTrue(PotionPouch.insert(pouch, flask(Potions.SWIFTNESS, 2)), "A filled flask goes in");
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(3, pouch);
        test.assertTrue(PotionPouch.drink(test.getLevel(), player, pouch, 0), "First dose");
        test.assertTrue(AlchemyFlask.doses(PotionPouch.bottle(pouch, 0)) == 1, "The flask stays with one dose");
        test.assertTrue(PotionPouch.drink(test.getLevel(), player, pouch, 0), "Second dose");
        test.assertTrue(PotionPouch.bottle(pouch, 0).isEmpty(), "The dry flask leaves the pouch");
        test.assertTrue(player.getInventory().contains(new ItemStack(AlchemyFlask.ITEM)), "And goes to the inventory");
        test.succeed();
    }
}
