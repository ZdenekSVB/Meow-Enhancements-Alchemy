package dev.meow.alchemy;

import dev.meow.alchemy.client.compat.jei.AlchemyJeiPlugin;
import dev.meow.alchemy.vapors.PotentVapors;
import java.util.List;
import mezz.jei.api.constants.RecipeTypes;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Run only with JEI loaded (-PwithJei): the plugin's recipes are in JEI and its plan page shows. */
final class JeiCheck {
    private JeiCheck() {}

    static void run(ClientGameTestContext context) {
        context.waitFor(client -> AlchemyJeiPlugin.runtime != null, 1200);
        context.runOnClient(client -> {
            var recipes = AlchemyJeiPlugin.runtime.getRecipeManager();
            long plans = recipes.createRecipeLookup(AlchemyJeiPlugin.planType()).get().count();
            if (plans < 4) throw new AssertionError("JEI holds " + plans + " plan recipes");
            long potent = recipes.createRecipeLookup(RecipeTypes.BREWING).get()
                .filter(recipe -> PotentVapors.isPotent(recipe.getPotionOutput())).count();
            if (potent == 0) throw new AssertionError("JEI has no potent vapors brews");
            long mod = recipes.createRecipeLookup(RecipeTypes.BREWING).get()
                .filter(recipe -> recipe.getUid() != null && recipe.getUid().getNamespace().equals(MeowAlchemy.MOD_ID)).count();
            System.out.println("[JeiCheck] plan recipes " + plans + ", potent " + potent + ", meow_alchemy brewing " + mod);
            AlchemyJeiPlugin.runtime.getRecipesGui().showTypes(List.of(AlchemyJeiPlugin.planType()));
        });
        context.waitTicks(10);
        context.takeScreenshot("jei-stand-plans");
        context.setScreen(() -> null);
    }
}
