package dev.meow.alchemy.client.compat.jei;

import dev.meow.alchemy.AlchemyBrewing;
import dev.meow.alchemy.AlchemyNotebook;
import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.StandPlan;
import dev.meow.alchemy.censer.Censer;
import dev.meow.alchemy.client.AlchemyStandScreen;
import dev.meow.alchemy.client.censer.CenserScreen;
import dev.meow.alchemy.client.gui.ExtraAreas;
import dev.meow.alchemy.client.pouch.PouchScreen;
import dev.meow.alchemy.coating.WeaponCoating;
import dev.meow.alchemy.flask.AlchemyFlask;
import dev.meow.alchemy.pouch.PotionPouch;
import dev.meow.alchemy.vapors.PotentVapors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.vanilla.IJeiBrewingRecipe;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ItemLike;

/**
 * JEI (optional, entry point "jei_mod_plugin"): the mod's brewing recipes are ordinary minecraft:brewing recipes,
 * which JEI lists by itself. This adds what JEI cannot know: the plan-only brews (Potency, Mixing), potent vapors
 * from dragon's breath, the book's pages about the mod's tools as information, and keeps JEI clear of the tabs and
 * notes the mod's screens draw beside their frame.
 */
@JeiPlugin
public final class AlchemyJeiPlugin implements IModPlugin {
    private static final List<Item> BOTTLES = List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);

    /** JEI's runtime once it is ready (the client test looks into it). */
    public static mezz.jei.api.runtime.IJeiRuntime runtime;

    @Override
    public Identifier getPluginUid() { return MeowAlchemy.id("jei"); }

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime jeiRuntime) { runtime = jeiRuntime; }

    @Override
    public void onRuntimeUnavailable() { runtime = null; }

    /** The plan brews' recipe type, for the client test. */
    public static mezz.jei.api.recipe.types.IRecipeType<?> planType() { return PlanCategory.TYPE; }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new PlanCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var plans = new ArrayList<PlanCategory.Recipe>();
        var potent = new ArrayList<IJeiBrewingRecipe>();
        var factory = registration.getVanillaRecipeFactory();
        BuiltInRegistries.POTION.listElements().forEach(potion -> {
            for (var bottle : BOTTLES) {
                var stack = PotionContents.createItemStack(bottle, potion);
                if (AlchemyBrewing.canAmplify(stack))
                    plans.add(new PlanCategory.Recipe(StandPlan.STRONG, stack, ItemStack.EMPTY, new ItemStack(Items.GLOWSTONE_DUST), AlchemyBrewing.amplify(stack)));
                var breath = new ItemStack(Items.DRAGON_BREATH);
                if (PotentVapors.canStrengthen(stack, breath))
                    potent.add(factory.createBrewingRecipe(List.of(breath), stack, PotentVapors.strengthen(stack),
                        MeowAlchemy.id("jei/potent/" + potion.key().identifier().getPath())));
            }
        });
        // Mixing works with any two potions: a few examples show how.
        for (var pair : List.of(List.of(Potions.SWIFTNESS, Potions.STRENGTH), List.of(Potions.NIGHT_VISION, Potions.WATER_BREATHING),
            List.of(Potions.FIRE_RESISTANCE, Potions.REGENERATION))) {
            var bottle = PotionContents.createItemStack(Items.POTION, pair.get(0));
            var addition = PotionContents.createItemStack(Items.POTION, pair.get(1));
            plans.add(new PlanCategory.Recipe(StandPlan.MIX, bottle, addition, new ItemStack(Items.SLIME_BALL), AlchemyBrewing.mix(bottle, addition)));
        }
        registration.addRecipes(PlanCategory.TYPE, plans);
        registration.addRecipes(RecipeTypes.BREWING, potent);

        info(registration, "pouch", PotionPouch.LEATHER, PotionPouch.IRON, PotionPouch.GOLD, PotionPouch.PLAN);
        info(registration, "flask", AlchemyFlask.ITEM);
        info(registration, "cauldron", Items.CAULDRON);
        info(registration, "kettle", Items.CAULDRON, Items.CAMPFIRE, Items.SOUL_CAMPFIRE);
        info(registration, "potent", Items.DRAGON_BREATH);
        info(registration, "censer", Censer.ITEM);
        info(registration, "plans", Arrays.stream(StandPlan.values()).map(StandPlan::item).toArray(ItemLike[]::new));
        info(registration, "notebook", AlchemyNotebook.ITEM);
        info(registration, "coating", BuiltInRegistries.ITEM.stream().filter(item -> WeaponCoating.coatable(new ItemStack(item))).toArray(ItemLike[]::new));
        effects(registration);
    }

    /** What each of the mod's own effects does, on every bottle and arrow that carries it (keys effect.meow_alchemy.<id>.description). */
    private static void effects(IRecipeRegistration registration) {
        for (var effect : BuiltInRegistries.MOB_EFFECT.listElements().toList()) {
            var id = effect.key().identifier();
            if (!id.getNamespace().equals(MeowAlchemy.MOD_ID)) continue;
            var stacks = new ArrayList<ItemStack>();
            for (var potion : BuiltInRegistries.POTION.listElements().toList()) {
                if (potion.value().getEffects().stream().noneMatch(instance -> instance.getEffect().is(effect))) continue;
                for (var item : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW))
                    stacks.add(PotionContents.createItemStack(item, potion));
            }
            if (stacks.isEmpty()) continue;
            registration.addItemStackInfo(stacks,
                Component.translatable("jei.meow_alchemy.effect", Component.translatable(effect.value().getDescriptionId())).withStyle(net.minecraft.ChatFormatting.BOLD),
                Component.translatable(effect.value().getDescriptionId() + ".description"));
        }
    }

    /** The book's page about a tool, a paragraph per line, as JEI information on these items. */
    private static void info(IRecipeRegistration registration, String tool, ItemLike... items) {
        var title = Component.translatable("gui.meow_alchemy.book.tool." + tool).withStyle(net.minecraft.ChatFormatting.BOLD);
        var lines = new ArrayList<Component>();
        lines.add(title);
        for (var paragraph : Component.translatable("gui.meow_alchemy.book.tool." + tool + ".text").getString().split("\n"))
            lines.add(Component.literal(paragraph));
        var stacks = Arrays.stream(items).map(ItemStack::new).toList();
        registration.addItemStackInfo(stacks, lines.toArray(Component[]::new));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(PlanCategory.TYPE, Items.BREWING_STAND);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(AlchemyStandScreen.class, new Areas<>());
        registration.addGuiContainerHandler(CenserScreen.class, new Areas<>());
        registration.addGuiContainerHandler(PouchScreen.class, new Areas<>());
    }

    private static final class Areas<T extends AbstractContainerScreen<?>> implements IGuiContainerHandler<T> {
        @Override
        public List<Rect2i> getGuiExtraAreas(T screen) {
            return screen instanceof ExtraAreas areas ? areas.extraAreas() : List.of();
        }
    }
}
