package dev.meow.alchemy.animal;

import java.util.Set;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariant;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariants;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * What a transformation potion turns an animal or a player into. The body (model, size, health, drop) is the
 * animal's; a player keeps their hands and gets the animal's ways: how it falls, what heals it and who hunts it.
 */
public enum AnimalForm {
    HEN("hen", EntityTypes.CHICKEN, true, true, Sounds.HEN.ambientSound().orElseThrow().value(), Sounds.HEN.hurtSound().orElseThrow().value(),
        Set.of(Items.WHEAT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.BEETROOT_SEEDS, Items.TORCHFLOWER_SEEDS),
        Set.of(EntityTypes.FOX, EntityTypes.OCELOT, EntityTypes.CAT)),
    RABBIT("rabbit", EntityTypes.RABBIT, false, true, SoundEvents.RABBIT_AMBIENT, SoundEvents.RABBIT_HURT,
        Set.of(Items.CARROT, Items.GOLDEN_CARROT, Items.DANDELION),
        Set.of(EntityTypes.FOX, EntityTypes.WOLF, EntityTypes.CAT)),
    PARROT("parrot", EntityTypes.PARROT, true, false, SoundEvents.PARROT_AMBIENT, SoundEvents.PARROT_HURT,
        Set.of(Items.WHEAT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.BEETROOT_SEEDS, Items.TORCHFLOWER_SEEDS),
        Set.of(EntityTypes.CAT, EntityTypes.OCELOT));

    public final String id;
    public final EntityType<? extends LivingEntity> type;
    /** Falls slowly and takes no fall damage, like a chicken or a parrot. */
    public final boolean flutters;
    /** Breaking grass heals it. */
    public final boolean grazes;
    public final SoundEvent ambient, hurt;
    /** Items that heal it when used in the air. */
    public final Set<Item> treats;
    /** Who hunts it (tamed cats and wolves leave it alone). */
    public final Set<EntityType<?>> hunters;

    AnimalForm(String id, EntityType<? extends LivingEntity> type, boolean flutters, boolean grazes, SoundEvent ambient, SoundEvent hurt,
               Set<Item> treats, Set<EntityType<?>> hunters) {
        this.id = id;
        this.type = type;
        this.flutters = flutters;
        this.grazes = grazes;
        this.ambient = ambient;
        this.hurt = hurt;
        this.treats = treats;
        this.hunters = hunters;
    }

    private static final class Sounds {
        static final ChickenSoundVariant.ChickenSoundSet HEN = SoundEvents.CHICKEN_SOUNDS.get(ChickenSoundVariants.SoundSet.CLASSIC).adultSounds();
    }

    /** The animal's own maximum health. */
    public double maxHealth() {
        return DefaultAttributes.getSupplier(type).getBaseValue(Attributes.MAX_HEALTH);
    }

    public static AnimalForm byId(String id) {
        for (var form : values()) if (form.id.equals(id)) return form;
        return HEN;
    }
}
