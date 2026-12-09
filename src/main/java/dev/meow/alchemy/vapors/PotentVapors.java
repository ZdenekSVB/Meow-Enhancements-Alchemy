package dev.meow.alchemy.vapors;

import dev.meow.alchemy.MeowAlchemy;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * Potent lingering potions (item f, "Výpary V-A M-B"): a lingering potion brewed once more with dragon's breath,
 * in the stand or the great kettle. Its cloud keeps its full size for all 30 s instead of shrinking with time
 * and with every use; the bottle shows it by a glint and a "Potent" name.
 */
public final class PotentVapors {
    public static final DataComponentType<Unit> POTENT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        MeowAlchemy.id("potent_vapors"), DataComponentType.<Unit>builder().persistent(Unit.CODEC)
            .networkSynchronized(StreamCodec.unit(Unit.INSTANCE)).build());
    /** Name of a potent potion per potion name, like the vanilla "item.minecraft.lingering_potion.effect." keys. */
    public static final String NAME_KEY = "item.meow_alchemy.potent_lingering.effect.";
    /** Name for potions of other mods, which have no key of their own: "Potent %s". */
    public static final String FALLBACK_KEY = "item.meow_alchemy.potent_lingering";

    private PotentVapors() {}

    public static void init() {}

    public static boolean isPotent(ItemStack stack) {
        return stack.has(POTENT);
    }

    /** Dragon's breath makes a lingering potion with an effect potent, once. */
    public static boolean canStrengthen(ItemStack potion, ItemStack ingredient) {
        if (!ingredient.is(Items.DRAGON_BREATH) || !potion.is(Items.LINGERING_POTION) || isPotent(potion)) return false;
        var contents = potion.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.hasEffects();
    }

    public static ItemStack strengthen(ItemStack potion) {
        var result = potion.copy();
        result.set(POTENT, Unit.INSTANCE);
        result.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return result;
    }

    /** The cloud of a potent potion neither shrinks over time nor when it gives someone its effects. */
    public static void steady(AreaEffectCloud cloud) {
        cloud.setRadiusOnUse(0);
        cloud.setRadiusPerTick(0);
    }

    public static Component name(PotionContents contents, Component vanilla) {
        String potion = contents.customName().or(() -> contents.potion().map(holder -> holder.value().name())).orElse("empty");
        String key = NAME_KEY + potion;
        return Language.getInstance().has(key) ? Component.translatable(key) : Component.translatable(FALLBACK_KEY, vanilla);
    }
}
