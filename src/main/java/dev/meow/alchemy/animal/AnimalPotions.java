package dev.meow.alchemy.animal;

import dev.meow.alchemy.MeowAlchemy;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.InstantaneousMobEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.alchemy.Potion;

/**
 * Potions for animals: Growth, Fertility, Youth, the three transformations and, with Animal Genetics, Sex Change.
 * Recipes are data (tools/gen_brewing.py); Sex Change's recipe loads only with meow_genetics, which reacts to the
 * effect by its id, so neither mod needs the other.
 */
public final class AnimalPotions {
    public static final String GENETICS = "meow_genetics";
    private static final int SEC = 20;

    /** A baby grows up at once. */
    public static final Holder<MobEffect> GROWTH = effect("growth", new Instant(MobEffectCategory.BENEFICIAL, 0x9CCC3C, (level, mob) -> {
        if (!(mob instanceof AgeableMob ageable) || !ageable.isBaby()) return;
        ageable.setAge(0);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 8, 0.4, 0.4, 0.4, 0);
    }));
    /** An adult animal may breed again right away. */
    public static final Holder<MobEffect> FERTILITY = effect("fertility", new Instant(MobEffectCategory.BENEFICIAL, 0xFF6F9C, (level, mob) -> {
        if (!(mob instanceof Animal animal) || animal.isBaby() || animal.getAge() <= 0) return;
        animal.setAge(0);
        level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 3, 0.3, 0.2, 0.3, 0);
    }));
    /** An adult is a baby for the effect's time (AnimalForms keeps its age in step with the time left). */
    public static final Holder<MobEffect> YOUTH = effect("youth", new Timed(MobEffectCategory.NEUTRAL, 0x8FD3FF));
    public static final Map<AnimalForm, Holder<MobEffect>> FORMS = new EnumMap<>(AnimalForm.class);

    static {
        FORMS.put(AnimalForm.HEN, effect("hen_form", new Timed(MobEffectCategory.NEUTRAL, 0xEFE3C0)));
        FORMS.put(AnimalForm.RABBIT, effect("rabbit_form", new Timed(MobEffectCategory.NEUTRAL, 0xA8865C)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, MeowAlchemy.id("rabbit_form_jump"), 0.3, AttributeModifier.Operation.ADD_VALUE)
            .addAttributeModifier(Attributes.SAFE_FALL_DISTANCE, MeowAlchemy.id("rabbit_form_fall"), 4, AttributeModifier.Operation.ADD_VALUE)));
        FORMS.put(AnimalForm.PARROT, effect("parrot_form", new Timed(MobEffectCategory.NEUTRAL, 0x2FC33A)));
    }

    /** Flips a horse's sex; does nothing by itself, Animal Genetics watches for it. Lasts a minute so a cloud flips once. */
    public static final Holder<MobEffect> SEX_CHANGE = FabricLoader.getInstance().isModLoaded(GENETICS)
        ? effect("sex_change", new Timed(MobEffectCategory.NEUTRAL, 0xD870C8)) : null;

    static {
        potion("growth", "growth", GROWTH, 1);
        potion("fertility", "fertility", FERTILITY, 1);
        potion("youth", "youth", YOUTH, 90 * SEC);
        potion("long_youth", "youth", YOUTH, 240 * SEC);
        for (var entry : FORMS.entrySet()) {
            String name = entry.getKey().id + "_form";
            potion(name, name, entry.getValue(), 90 * SEC);
            potion("long_" + name, name, entry.getValue(), 240 * SEC);
        }
        if (SEX_CHANGE != null) potion("sex_change", "sex_change", SEX_CHANGE, 60 * SEC);
    }

    private AnimalPotions() {}

    /** Whether the effect is one of these potions' (the censer gives them to animals). */
    public static boolean isAnimalEffect(Holder<MobEffect> effect) {
        return effect.is(GROWTH) || effect.is(FERTILITY) || effect.is(YOUTH) || SEX_CHANGE != null && effect.is(SEX_CHANGE)
            || formOf(effect) != null;
    }

    /** The form an effect gives, or null. */
    public static AnimalForm formOf(Holder<MobEffect> effect) {
        for (var entry : FORMS.entrySet()) if (effect.is(entry.getValue())) return entry.getKey();
        return null;
    }

    private static Holder<MobEffect> effect(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, MeowAlchemy.id(id), effect);
    }

    private static void potion(String id, String name, Holder<MobEffect> effect, int ticks) {
        Registry.registerForHolder(BuiltInRegistries.POTION, MeowAlchemy.id(id),
            new Potion(MeowAlchemy.MOD_ID + "." + name, new MobEffectInstance(effect, ticks)));
    }

    public static void init() {
        AnimalForms.init();
    }

    private static final class Instant extends InstantaneousMobEffect {
        private final BiConsumer<ServerLevel, LivingEntity> action;

        Instant(MobEffectCategory category, int color, BiConsumer<ServerLevel, LivingEntity> action) {
            super(category, color);
            this.action = action;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplifier) {
            action.accept(level, mob);
            return true;
        }
    }

    private static final class Timed extends MobEffect {
        Timed(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
