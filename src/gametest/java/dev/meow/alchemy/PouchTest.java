package dev.meow.alchemy;

import dev.meow.alchemy.pouch.PotionPouch;
import dev.meow.alchemy.pouch.PouchAutomation;
import dev.meow.alchemy.pouch.PouchMenu;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.GameType;

public final class PouchTest {
    private static ItemStack potion(Holder<Potion> potion) {
        return PotionContents.createItemStack(Items.POTION, potion);
    }

    private static ItemStack pouch(Item item, boolean upgraded, ItemStack... bottles) {
        var pouch = new ItemStack(item);
        if (upgraded) pouch.set(PotionPouch.UPGRADE, Unit.INSTANCE);
        for (var bottle : bottles) PotionPouch.insert(pouch, bottle);
        return pouch;
    }

    /** A survival player that has lived a while, so combat timestamps count. */
    private static Player player(GameTestHelper test, ItemStack pouch) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.tickCount = 1000;
        player.getInventory().setItem(3, pouch);
        return player;
    }

    private static ItemStack smith(GameTestHelper test, ItemStack template, ItemStack base, ItemStack addition) {
        var input = new SmithingRecipeInput(template, base, addition);
        var recipe = test.getLevel().recipeAccess().getRecipeFor(RecipeType.SMITHING, input, test.getLevel());
        return recipe.map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    @GameTest
    public void pouchAndPlanAreCraftable(GameTestHelper test) {
        var grid = new ArrayList<ItemStack>();
        for (var item : List.of(Items.AIR, Items.STRING, Items.AIR, Items.LEATHER, Items.AIR, Items.LEATHER,
            Items.LEATHER, Items.GLASS_BOTTLE, Items.LEATHER)) grid.add(item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item));
        var input = CraftingInput.of(3, 3, grid);
        var recipe = test.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, test.getLevel());
        test.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(PotionPouch.LEATHER), "Leather pouch is craftable");
        var plan = CraftingInput.of(3, 2, List.of(new ItemStack(Items.REDSTONE), new ItemStack(Items.CLOCK), new ItemStack(Items.REDSTONE),
            new ItemStack(Items.PAPER), new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.PAPER)));
        var planRecipe = test.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, plan, test.getLevel());
        test.assertTrue(planRecipe.isPresent() && planRecipe.get().value().assemble(plan).is(PotionPouch.PLAN), "Plan is craftable");
        test.succeed();
    }

    @GameTest
    public void smithingRaisesTierAndKeepsBottles(GameTestHelper test) {
        var leather = pouch(PotionPouch.LEATHER, true, potion(Potions.SWIFTNESS), potion(Potions.HEALING));
        var iron = smith(test, ItemStack.EMPTY, leather, new ItemStack(Items.IRON_INGOT));
        test.assertTrue(iron.is(PotionPouch.IRON), "Leather + iron ingot makes an iron pouch");
        test.assertTrue(PotionPouch.slots(iron) == 6 && PotionPouch.sets(iron) == 2, "Iron pouch holds 6 bottles and 2 sets");
        test.assertTrue(PotionPouch.contents(iron).stream().filter(s -> !s.isEmpty()).count() == 2, "Bottles stay in");
        test.assertTrue(PotionPouch.upgraded(iron), "The upgrade stays");
        var gold = smith(test, ItemStack.EMPTY, iron, new ItemStack(Items.GOLD_INGOT));
        test.assertTrue(gold.is(PotionPouch.GOLD) && PotionPouch.slots(gold) == 9, "Iron + gold ingot makes a gold pouch of 9");
        var plain = new ItemStack(PotionPouch.IRON);
        var upgraded = smith(test, new ItemStack(PotionPouch.PLAN), plain, new ItemStack(Items.REDSTONE));
        test.assertTrue(upgraded.is(PotionPouch.IRON) && PotionPouch.upgraded(upgraded), "The plan adds self-drinking");
        test.assertTrue(smith(test, ItemStack.EMPTY, plain, new ItemStack(Items.REDSTONE)).isEmpty(), "No plan, no upgrade");
        test.succeed();
    }

    @GameTest
    public void onlyDrinkablePotionsFit(GameTestHelper test) {
        var pouch = new ItemStack(PotionPouch.LEATHER);
        test.assertFalse(PotionPouch.insert(pouch, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING)), "Splash stays out");
        test.assertFalse(PotionPouch.insert(pouch, new ItemStack(Items.GLASS_BOTTLE)), "Empty bottle stays out");
        for (int i = 0; i < 4; i++) test.assertTrue(PotionPouch.insert(pouch, potion(Potions.HEALING)), "Bottle " + i + " fits");
        test.assertFalse(PotionPouch.insert(pouch, potion(Potions.HEALING)), "Leather pouch holds 4");
        test.succeed();
    }

    @GameTest
    public void drinkingGivesEffectAndBottle(GameTestHelper test) {
        var pouch = pouch(PotionPouch.LEATHER, false, potion(Potions.SWIFTNESS));
        var player = player(test, pouch);
        test.assertTrue(PotionPouch.drink(test.getLevel(), player, pouch, 0), "The bottle is drunk");
        test.assertTrue(player.hasEffect(MobEffects.SPEED), "Swiftness works");
        test.assertTrue(PotionPouch.bottle(pouch, 0).isEmpty(), "The slot is empty");
        test.assertTrue(player.getInventory().contains(new ItemStack(Items.GLASS_BOTTLE)), "The empty bottle is given back");
        test.succeed();
    }

    @GameTest
    public void cycleSkipsEmptySlots(GameTestHelper test) {
        var pouch = new ItemStack(PotionPouch.IRON);
        var items = PotionPouch.contents(pouch);
        items.set(1, potion(Potions.HEALING));
        items.set(4, potion(Potions.SWIFTNESS));
        PotionPouch.store(pouch, items);
        pouch.set(PotionPouch.SELECTED, 1);
        test.assertTrue(PotionPouch.cycle(pouch, true) && PotionPouch.selected(pouch) == 4, "Forward goes to the next bottle");
        test.assertTrue(PotionPouch.cycle(pouch, true) && PotionPouch.selected(pouch) == 1, "And wraps around");
        test.succeed();
    }

    @GameTest
    public void rescueDrinksOnlyWhenNeeded(GameTestHelper test) {
        var pouch = pouch(PotionPouch.LEATHER, true, potion(Potions.HEALING), potion(Potions.FIRE_RESISTANCE));
        PotionPouch.setSettings(pouch, PotionPouch.settings(pouch).toggle(PotionPouch.RESCUE, 0).toggle(PotionPouch.RESCUE, 1));
        var player = player(test, pouch);
        test.assertFalse(PouchAutomation.tick(player), "Healthy and not burning: nothing is drunk");
        player.setHealth(4);
        test.assertTrue(PouchAutomation.tick(player), "Low health drinks");
        test.assertTrue(PotionPouch.bottle(pouch, 0).isEmpty() && !PotionPouch.bottle(pouch, 1).isEmpty(), "The healing bottle went first");
        player.tickCount += PouchAutomation.AUTO_COOLDOWN;
        test.assertFalse(PouchAutomation.tick(player), "Fire resistance waits for fire");
        player.igniteForSeconds(5);
        test.assertTrue(PouchAutomation.tick(player) && player.hasEffect(MobEffects.FIRE_RESISTANCE), "Burning drinks fire resistance");
        test.succeed();
    }

    @GameTest
    public void rescueRefusesBottlesWithoutASureMoment(GameTestHelper test) {
        var pouch = pouch(PotionPouch.LEATHER, true, potion(Potions.STRENGTH), potion(Potions.HEALING));
        var player = player(test, pouch);
        var menu = new PouchMenu(1, player.getInventory(), new PouchMenu.OpeningData(3, 4, 1, true));
        test.assertFalse(menu.clickMenuButton(player, PouchMenu.FIRST_TOGGLE + PotionPouch.RESCUE * 16), "Strength has no sure moment");
        test.assertTrue(menu.clickMenuButton(player, PouchMenu.FIRST_TOGGLE + PotionPouch.RESCUE * 16 + 1), "Healing can be marked");
        test.assertTrue(menu.clickMenuButton(player, PouchMenu.FIRST_TOGGLE + PotionPouch.BATTLE * 16), "Strength can go to battle");
        test.assertFalse(menu.clickMenuButton(player, PouchMenu.FIRST_TOGGLE + (PotionPouch.FIRST_SET + 1) * 16), "Leather has one set");
        var settings = PotionPouch.settings(pouch);
        test.assertTrue(settings.marked(PotionPouch.RESCUE, 1) && settings.marked(PotionPouch.BATTLE, 0), "Marks are saved on the pouch");
        test.succeed();
    }

    @GameTest
    public void battleDrinksOnlyInCombat(GameTestHelper test) {
        var pouch = pouch(PotionPouch.LEATHER, true, potion(Potions.STRENGTH));
        PotionPouch.setSettings(pouch, PotionPouch.settings(pouch).toggle(PotionPouch.BATTLE, 0));
        var player = player(test, pouch);
        var zombie = test.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new net.minecraft.core.BlockPos(1, 1, 1));
        player.setLastHurtByMob(zombie);
        test.assertFalse(PouchAutomation.tick(player), "Battle mode is off");
        PotionPouch.setSettings(pouch, PotionPouch.settings(pouch).withBattle(true));
        player.tickCount += PouchAutomation.COMBAT_TICKS + 1;
        test.assertFalse(PouchAutomation.tick(player), "The fight is over");
        player.setLastHurtByMob(zombie);
        test.assertTrue(PouchAutomation.tick(player) && player.hasEffect(MobEffects.STRENGTH), "In combat strength is drunk");
        test.succeed();
    }

    @GameTest
    public void keySetDrinksAllItsBottles(GameTestHelper test) {
        var pouch = pouch(PotionPouch.IRON, true, potion(Potions.STRENGTH), potion(Potions.SWIFTNESS), potion(Potions.LEAPING));
        int set = PotionPouch.FIRST_SET + 1;
        PotionPouch.setSettings(pouch, PotionPouch.settings(pouch).toggle(set, 0).toggle(set, 2));
        var player = player(test, pouch);
        test.assertTrue(PouchAutomation.useSet(player, 0) == 0, "Set 1 is empty");
        test.assertTrue(PouchAutomation.useSet(player, 1) == 2, "Set 2 drinks both its bottles");
        test.assertTrue(player.hasEffect(MobEffects.STRENGTH) && player.hasEffect(MobEffects.JUMP_BOOST)
            && !player.hasEffect(MobEffects.SPEED), "Only the set's effects");
        test.assertTrue(PouchAutomation.useSet(player, 2) == 0, "Iron has no third set");
        test.succeed();
    }

    @GameTest
    public void plainPouchDrinksNothingOnItsOwn(GameTestHelper test) {
        var pouch = pouch(PotionPouch.GOLD, false, potion(Potions.HEALING));
        PotionPouch.setSettings(pouch, PotionPouch.settings(pouch).toggle(PotionPouch.RESCUE, 0).toggle(PotionPouch.FIRST_SET, 0));
        var player = player(test, pouch);
        player.setHealth(2);
        test.assertFalse(PouchAutomation.tick(player), "No upgrade, no rescue");
        test.assertTrue(PouchAutomation.useSet(player, 0) == 0, "No upgrade, no sets");
        test.succeed();
    }
}
