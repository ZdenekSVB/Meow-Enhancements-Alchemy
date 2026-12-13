package dev.meow.alchemy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import dev.meow.alchemy.flask.AlchemyFlask;
import dev.meow.alchemy.vapors.PotentVapors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

/** What the Potency and Mixing plans brew where vanilla has no recipe. */
public final class AlchemyBrewing {
    public static final String MIXED_NAME = MeowAlchemy.MOD_ID + ".mixed";
    private static final int INGREDIENT = 3;

    private AlchemyBrewing() {}

    /** True when a plan can brew something the vanilla recipes cannot. */
    public static boolean canBrew(ServerLevel level, BrewingStandBlockEntity stand) {
        var upgrades = StandUpgrades.peek(stand);
        var ingredient = stand.getItem(INGREDIENT);
        for (int bottle = 0; bottle < 3; bottle++)
            if (flaskResult(level, upgrades, stand.getItem(bottle), ingredient) != null) return true;
        for (int bottle = 0; bottle < 3; bottle++)
            if (PotentVapors.canStrengthen(stand.getItem(bottle), ingredient)) return true;
        if (upgrades == null) return false;
        for (int bottle = 0; bottle < 3; bottle++) {
            var potion = stand.getItem(bottle);
            if (potion.isEmpty()) continue;
            if (mixes(upgrades, ingredient, bottle, potion)) return true;
            if (upgrades.has(StandPlan.STRONG) && ingredient.is(Items.GLOWSTONE_DUST) && canAmplify(potion)) return true;
        }
        return false;
    }

    /** Brews one round with the plans. Returns false to leave the round to vanilla. */
    public static boolean brew(ServerLevel level, BlockPos pos, BrewingStandBlockEntity stand) {
        if (!canBrew(level, stand)) return false;
        var upgrades = StandUpgrades.peek(stand);
        var ingredient = stand.getItem(INGREDIENT);
        for (int bottle = 0; bottle < 3; bottle++) {
            var potion = stand.getItem(bottle);
            if (potion.isEmpty()) continue;
            if (AlchemyFlask.isFlask(potion)) {
                var flask = flaskResult(level, upgrades, potion, ingredient);
                if (flask != null) stand.setItem(bottle, flask);
                continue;
            }
            if (upgrades != null && mixes(upgrades, ingredient, bottle, potion)) {
                stand.setItem(bottle, mix(potion, upgrades.addition(bottle)));
                upgrades.setAddition(bottle, ItemStack.EMPTY);
                continue;
            }
            var result = result(level, upgrades, potion, ingredient);
            if (result != null) stand.setItem(bottle, result);
        }
        // Like vanilla: dragon's breath leaves its bottle in the slot, or drops it when more breath is left.
        var remainder = ingredient.getItem().getCraftingRemainder();
        ingredient.shrink(1);
        if (remainder != null) {
            if (ingredient.isEmpty()) ingredient = remainder.create();
            else Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), remainder.create());
        }
        stand.setItem(INGREDIENT, ingredient);
        level.levelEvent(1035, pos, 0);
        return true;
    }

    /**
     * What one round makes of a bottle (vanilla recipe, else potent vapors, else Potency), or null when nothing
     * happens. Mixing is left out.
     */
    public static ItemStack result(ServerLevel level, StandUpgrades upgrades, ItemStack potion, ItemStack ingredient) {
        var input = new BrewingInput(potion, ingredient);
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.BREWING, input, level);
        if (recipe.isPresent()) return recipe.get().value().assemble(input);
        if (PotentVapors.canStrengthen(potion, ingredient)) return PotentVapors.strengthen(potion);
        if (ingredient.is(Items.GLOWSTONE_DUST) && upgrades != null && upgrades.has(StandPlan.STRONG) && canAmplify(potion))
            return amplify(potion);
        return null;
    }

    /**
     * A flask brews all its doses in one round, as if it were one bottle. Only into another drinkable potion:
     * gunpowder and dragon's breath leave it alone.
     */
    public static ItemStack flaskResult(ServerLevel level, StandUpgrades upgrades, ItemStack flask, ItemStack ingredient) {
        int doses = AlchemyFlask.doses(flask);
        if (doses == 0 || ingredient.isEmpty()) return null;
        var result = result(level, upgrades, AlchemyFlask.asBottle(flask), ingredient);
        if (result == null || !result.is(Items.POTION) || !result.has(DataComponents.POTION_CONTENTS)) return null;
        var brewed = flask.copy();
        AlchemyFlask.fill(brewed, result.get(DataComponents.POTION_CONTENTS), doses);
        return brewed;
    }

    private static boolean mixes(StandUpgrades upgrades, ItemStack ingredient, int bottle, ItemStack potion) {
        return upgrades.has(StandPlan.MIX) && ingredient.is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags.SLIME_BALLS) && isMixable(potion)
            && !upgrades.addition(bottle).isEmpty();
    }

    /** A potion bottle (drinkable, splash or lingering) that can take or give a mix. */
    public static boolean isMixable(ItemStack stack) {
        return (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION))
            && stack.has(DataComponents.POTION_CONTENTS);
    }

    /** A level II potion that has a name to keep: glowstone makes it level III. */
    public static boolean canAmplify(ItemStack stack) {
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null || (contents.potion().isEmpty() && contents.customName().isEmpty())) return false;
        boolean any = false;
        for (var effect : contents.getAllEffects()) {
            if (effect.getAmplifier() != 1) return false;
            any = true;
        }
        return any;
    }

    public static ItemStack amplify(ItemStack stack) {
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        List<MobEffectInstance> effects = new ArrayList<>();
        for (var effect : contents.getAllEffects()) {
            effects.add(new MobEffectInstance(effect.getEffect(), effect.getDuration(), 2,
                effect.isAmbient(), effect.isVisible(), effect.showIcon()));
        }
        String name = contents.customName().orElseGet(() -> contents.potion().get().value().name());
        var result = stack.copy();
        result.set(DataComponents.POTION_CONTENTS,
            new PotionContents(Optional.empty(), Optional.of(contents.getColor()), effects, Optional.of(name)));
        return result;
    }

    /** Both potions' effects in the bottle's container, each lasting half as long. */
    public static ItemStack mix(ItemStack bottle, ItemStack addition) {
        List<MobEffectInstance> effects = new ArrayList<>();
        for (var source : List.of(bottle, addition)) {
            var contents = source.get(DataComponents.POTION_CONTENTS);
            if (contents == null) continue;
            for (var effect : contents.getAllEffects()) add(effects, halved(effect));
        }
        var result = bottle.copy();
        int color = PotionContents.getColorOptional(effects).orElse(PotionContents.BASE_POTION_COLOR);
        result.set(DataComponents.POTION_CONTENTS,
            new PotionContents(Optional.empty(), Optional.of(color), effects, Optional.of(MIXED_NAME)));
        return result;
    }

    private static MobEffectInstance halved(MobEffectInstance effect) {
        int duration = effect.isInfiniteDuration() || effect.getEffect().value().isInstantaneous()
            ? effect.getDuration() : Math.max(1, effect.getDuration() / 2);
        return new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier(),
            effect.isAmbient(), effect.isVisible(), effect.showIcon());
    }

    /** The same effect twice keeps the stronger, then the longer one. */
    private static void add(List<MobEffectInstance> effects, MobEffectInstance effect) {
        for (int i = 0; i < effects.size(); i++) {
            var old = effects.get(i);
            if (!old.getEffect().equals(effect.getEffect())) continue;
            boolean better = effect.getAmplifier() > old.getAmplifier()
                || effect.getAmplifier() == old.getAmplifier() && effect.getDuration() > old.getDuration();
            if (better) effects.set(i, effect);
            return;
        }
        effects.add(effect);
    }
}
