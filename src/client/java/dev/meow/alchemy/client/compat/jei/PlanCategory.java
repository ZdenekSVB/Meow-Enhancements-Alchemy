package dev.meow.alchemy.client.compat.jei;

import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.StandPlan;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Brews only a stand with a plan makes: Potency (glowstone makes a level II potion level III) and Mixing (a potion
 * poured on the bottle, brewed with slime). The plan sits in the first slot, as it sits in the stand.
 */
final class PlanCategory extends AbstractRecipeCategory<PlanCategory.Recipe> {
    /** addition is empty for Potency; for Mixing it is the potion poured on the bottle. */
    record Recipe(StandPlan plan, ItemStack input, ItemStack addition, ItemStack reagent, ItemStack output) {}

    static final IRecipeType<Recipe> TYPE = IRecipeType.create(MeowAlchemy.id("stand_plans"), Recipe.class);

    private final mezz.jei.api.gui.drawable.IDrawableStatic arrow;

    PlanCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("jei.meow_alchemy.stand_plans"), gui.createDrawableItemLike(StandPlan.STRONG.item()), 124, 40);
        arrow = gui.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, 1, 12).add(recipe.plan().item()).setStandardSlotBackground();
        builder.addInputSlot(25, recipe.addition().isEmpty() ? 12 : 2).add(recipe.input()).setStandardSlotBackground();
        if (!recipe.addition().isEmpty()) builder.addInputSlot(25, 22).add(recipe.addition()).setStandardSlotBackground();
        builder.addInputSlot(47, 12).add(recipe.reagent()).setStandardSlotBackground();
        builder.addOutputSlot(103, 12).add(recipe.output()).setOutputSlotBackground();
    }

    @Override
    public void draw(Recipe recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphicsExtractor g, double mouseX, double mouseY) {
        arrow.draw(g, 71, 12);
    }
}
