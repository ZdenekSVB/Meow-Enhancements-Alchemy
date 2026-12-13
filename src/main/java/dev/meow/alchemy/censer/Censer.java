package dev.meow.alchemy.censer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.meow.alchemy.MeowAlchemy;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;

/**
 * The censer (item f, "Výpary K-C P-A D-C N-C R-B", round 2 "Kadidelnice S-B V-B L-B O-B N-C P-A H-A"): a stone urn
 * with amethysts that burns up to three bottles of one potion with blaze powder as fuel. What it does depends on
 * the bottle: a drinkable potion makes a column of smoke above it, a splash potion splashes now and then, a
 * lingering potion keeps one steady cloud around it. Its screen sets the range (bigger burns a bottle faster) and
 * who it works on; a redstone signal stops it. Broken, it keeps its bottles, fuel and settings, and held in the
 * off hand it smokes around its holder.
 */
public final class Censer {
    /** Range 2, 4 or 6 blocks; the bottle lasts 2 min, 1 min or 30 s. */
    public static final int[] RANGES = {2, 4, 6};
    public static final int[] BOTTLE_TICKS = {2400, 1200, 600};
    /** A drinkable potion: the column above the urn is 3, 5 or 8 blocks high. */
    public static final int[] COLUMN_HEIGHTS = {3, 5, 8};
    /** A splash potion splashes every 2, 4 or 8 s. */
    public static final int[] SPLASH_TICKS = {40, 80, 160};
    public static final int FUEL_TICKS = 4800, APPLY_TICKS = 20, HELD_RANGE = 2;
    /** Effects from the column, the cloud and the held censer last a quarter, topped up every second, as in a vanilla cloud. */
    public static final float SMOKE_SCALE = 0.25f;
    public static final int TARGETS_BY_POTION = 0, TARGETS_EVERYONE = 1;
    public static final int POTION_SLOTS = 3, FUEL_SLOT = 3, SLOTS = 4;

    /** Settings and burning progress, kept by the block and by the item when it is broken. */
    public record State(int range, int targets, int fuel, int bottle) {
        public static final State DEFAULT = new State(1, TARGETS_BY_POTION, 0, 0);
        public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("range", 1).forGetter(State::range),
            Codec.INT.optionalFieldOf("targets", TARGETS_BY_POTION).forGetter(State::targets),
            Codec.INT.optionalFieldOf("fuel", 0).forGetter(State::fuel),
            Codec.INT.optionalFieldOf("bottle", 0).forGetter(State::bottle)).apply(i, State::new));
        public static final StreamCodec<ByteBuf, State> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, State::range, ByteBufCodecs.VAR_INT, State::targets,
            ByteBufCodecs.VAR_INT, State::fuel, ByteBufCodecs.VAR_INT, State::bottle, State::new);

        public State {
            range = Math.clamp(range, 0, RANGES.length - 1);
            targets = targets == TARGETS_EVERYONE ? TARGETS_EVERYONE : TARGETS_BY_POTION;
            fuel = Math.max(0, fuel);
            bottle = Math.max(0, bottle);
        }
    }

    public static final DataComponentType<State> STATE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        MeowAlchemy.id("censer_state"), DataComponentType.<State>builder().persistent(State.CODEC)
            .networkSynchronized(State.STREAM_CODEC).build());

    private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, MeowAlchemy.id("censer"));
    public static final CenserBlock BLOCK = Registry.register(BuiltInRegistries.BLOCK, KEY,
        new CenserBlock(BlockBehaviour.Properties.of().setId(KEY).mapColor(MapColor.COLOR_BLACK).strength(1.5F, 6.0F)
            .requiresCorrectToolForDrops().sound(BlockSoundSets.POLISHED_DEEPSLATE).noOcclusion()
            .lightLevel(state -> state.getValue(CenserBlock.LIT) ? 7 : 0)));
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, MeowAlchemy.id("censer"));
    public static final Item ITEM = Registry.register(BuiltInRegistries.ITEM, ITEM_KEY,
        new BlockItem(BLOCK, new Item.Properties().setId(ITEM_KEY).useBlockDescriptionPrefix()
            .component(DataComponents.CONTAINER, ItemContainerContents.EMPTY)));
    public static final BlockEntityType<CenserBlockEntity> BLOCK_ENTITY = Registry.register(
        BuiltInRegistries.BLOCK_ENTITY_TYPE, MeowAlchemy.id("censer"),
        FabricBlockEntityTypeBuilder.create(CenserBlockEntity::new, BLOCK).build());
    public static final MenuType<CenserMenu> MENU = Registry.register(BuiltInRegistries.MENU, MeowAlchemy.id("censer"),
        new MenuType<>(CenserMenu::new, FeatureFlags.VANILLA_SET));

    private Censer() {}

    public static void init() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.getGameTime() % APPLY_TICKS != 0) return;
            for (var player : level.players()) HeldCenser.tick(level, player);
        });
    }

    /** A potion bottle with an effect: what the censer burns. */
    public static boolean burns(ItemStack stack) {
        if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION) && !stack.is(Items.LINGERING_POTION)) return false;
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.hasEffects();
    }

    public static boolean isFuel(ItemStack stack) { return stack.is(Items.BLAZE_POWDER); }

    /** How long one blaze powder burns (default {@link #FUEL_TICKS}). */
    public static int fuelTicks() { return 1200 * dev.meow.alchemy.AlchemyConfig.gameplay().censerFuelMinutes; }

    /** Whether the effect is for this entity: "by potion" gives good effects to players and tamed animals, bad ones to monsters, animal potions to animals. */
    public static boolean targets(MobEffectInstance effect, LivingEntity target, int mode) {
        if (mode == TARGETS_EVERYONE) return true;
        // Animal potions are for animals: a censer does not turn its owner into a hen.
        if (dev.meow.alchemy.animal.AnimalPotions.isAnimalEffect(effect.getEffect())) return target instanceof net.minecraft.world.entity.animal.Animal;
        if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) return target instanceof Enemy;
        return target instanceof Player || target instanceof OwnableEntity owned && owned.getOwnerReference() != null;
    }

    /** Gives the potion's effects to everyone in the box that the mode allows; scale shortens them (instant ones weaken). */
    public static void apply(ServerLevel level, PotionContents contents, AABB box, int mode, java.util.function.ToDoubleFunction<LivingEntity> scale) {
        apply(level, contents, box, mode, scale, null);
    }

    /** The same, and the holder of a held censer always counts as inside. */
    public static void apply(ServerLevel level, PotionContents contents, AABB box, int mode,
                             java.util.function.ToDoubleFunction<LivingEntity> scale, LivingEntity holder) {
        var inside = new java.util.ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, box,
            entity -> entity.isAlive() && !entity.isSpectator() && entity.isAffectedByPotions()));
        if (holder != null && holder.isAlive() && !holder.isSpectator() && !inside.contains(holder)) inside.add(holder);
        for (var target : inside) {
            double factor = scale.applyAsDouble(target);
            if (factor <= 0) continue;
            for (var effect : contents.getAllEffects()) {
                if (!targets(effect, target, mode)) continue;
                var type = effect.getEffect();
                if (type.value().isInstantaneous()) {
                    type.value().applyInstantaneousEffect(level, null, null, target, effect.getAmplifier(), factor);
                    continue;
                }
                int duration = effect.isInfiniteDuration() ? effect.getDuration() : (int) (effect.getDuration() * factor);
                if (duration > APPLY_TICKS || effect.isInfiniteDuration())
                    target.addEffect(new MobEffectInstance(type, duration, effect.getAmplifier(), effect.isAmbient(),
                        effect.isVisible(), effect.showIcon()), null);
            }
        }
    }

    public static ColorParticleOption particle(PotionContents contents) {
        return ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | contents.getColor());
    }
}
