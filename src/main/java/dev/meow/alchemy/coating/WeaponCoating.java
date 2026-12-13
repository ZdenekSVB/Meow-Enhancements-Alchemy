package dev.meow.alchemy.coating;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.meow.alchemy.MeowAlchemy;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ARGB;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * The coated weapon (item d, "Zbraň Z-B L-A P-A E-C V-B K-B"): a melee weapon (sword, axe, spear, mace, trident)
 * takes a potion either by clicking the potion onto it in the inventory (8 hits) or by dipping it into a potion
 * cauldron or great kettle (16 hits). Each hit on a living thing gives it the potion's effects for 3 more seconds,
 * up to the potion's own length; instant ones act in full, as from a tipped arrow. The same potion tops the hits
 * up (to 16 at most), a different one does not go on until the coating is used up or washed off with a bottle of
 * water or a bucket of milk.
 */
public final class WeaponCoating {
    public static final int CLICK_HITS = 8, DIP_HITS = 16, MAX_HITS = 16;
    /** Ticks of each effect one hit adds. */
    /** Default; the time in force comes from {@link #ticksPerHit()}. */
    public static final int TICKS_PER_HIT = 60;

    public static int ticksPerHit() { return 20 * dev.meow.alchemy.AlchemyConfig.gameplay().coatingSecondsPerHit; }

    public record Coating(PotionContents potion, int hits) {
        public static final Codec<Coating> CODEC = RecordCodecBuilder.create(i -> i.group(
            PotionContents.CODEC.fieldOf("potion").forGetter(Coating::potion),
            Codec.intRange(1, MAX_HITS).fieldOf("hits").forGetter(Coating::hits)).apply(i, Coating::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Coating> STREAM_CODEC = StreamCodec.composite(
            PotionContents.STREAM_CODEC, Coating::potion, ByteBufCodecs.VAR_INT, Coating::hits, Coating::new);
    }

    public static final DataComponentType<Coating> COATING = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        MeowAlchemy.id("coating"), DataComponentType.<Coating>builder().persistent(Coating.CODEC).networkSynchronized(Coating.STREAM_CODEC).build());
    /** Swords, axes, spears, the mace and the trident; a tag, so packs and other mods can add their weapons. */
    public static final TagKey<Item> COATABLE = TagKey.create(Registries.ITEM, MeowAlchemy.id("coatable"));

    public enum Result { APPLIED, FULL, OTHER, NO }

    private WeaponCoating() {}

    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> onHit(target, source));
    }

    public static boolean coatable(ItemStack stack) { return stack.is(COATABLE); }

    public static Coating coating(ItemStack weapon) { return weapon.get(COATING); }

    /** A potion with at least one effect; water, awkward, mundane and thick potions give nothing to coat with. */
    public static boolean coatsWith(PotionContents contents) { return contents != null && contents.hasEffects(); }

    /** Puts a coating of the potion on the weapon: a new one, or more hits of the same one. */
    public static Result apply(ItemStack weapon, PotionContents contents, int hits) {
        if (!coatable(weapon) || !coatsWith(contents)) return Result.NO;
        var old = coating(weapon);
        if (old != null && !old.potion().equals(contents)) return Result.OTHER;
        int now = old == null ? 0 : old.hits();
        if (now >= MAX_HITS) return Result.FULL;
        weapon.set(COATING, new Coating(contents, Math.min(MAX_HITS, now + hits)));
        return Result.APPLIED;
    }

    private static boolean washes(ItemStack stack) {
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.MILK_BUCKET) || stack.is(Items.POTION) && contents != null && contents.is(Potions.WATER);
    }

    private static boolean isPotion(ItemStack stack) {
        return (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION))
            && coatsWith(stack.get(DataComponents.POTION_CONTENTS));
    }

    /**
     * Clicking with an item on the cursor onto a weapon in a slot: a potion coats it, water or milk washes it.
     * Returns true when the click was taken (the items are not swapped).
     */
    public static boolean clickedOn(ItemStack weapon, ItemStack carried, Player player, SlotAccess cursor) {
        if (!coatable(weapon) || carried.isEmpty()) return false;
        var server = player.level().isClientSide() ? null : (ServerLevel) player.level();
        if (washes(carried)) {
            if (coating(weapon) == null) return false;
            weapon.remove(COATING);
            emptyOne(carried, carried.is(Items.MILK_BUCKET) ? Items.BUCKET : Items.GLASS_BOTTLE, player, cursor);
            if (server != null) server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.6F, 1.4F);
            return true;
        }
        if (!isPotion(carried)) return false;
        switch (apply(weapon, carried.get(DataComponents.POTION_CONTENTS), CLICK_HITS)) {
            case APPLIED -> {
                emptyOne(carried, Items.GLASS_BOTTLE, player, cursor);
                if (server != null) server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8F, 1.2F);
            }
            case OTHER -> tellOther(player);
            default -> {}
        }
        return true;
    }

    /** One of the carried stack is used up and its empty container goes back onto the cursor or into the inventory. */
    private static void emptyOne(ItemStack carried, Item empty, Player player, SlotAccess cursor) {
        if (player.hasInfiniteMaterials()) return;
        if (carried.getCount() == 1) {
            cursor.set(new ItemStack(empty));
            return;
        }
        carried.shrink(1);
        var rest = new ItemStack(empty);
        if (!player.getInventory().add(rest)) player.drop(rest, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    public static void tellOther(Player player) {
        if (player instanceof ServerPlayer server) server.sendOverlayMessage(Component.translatable("item.meow_alchemy.coating.other"));
    }

    /** A melee hit with a coated weapon: the target gets the effects and the coating loses one hit. */
    public static void onHit(LivingEntity target, DamageSource source) {
        if (!(target.level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity attacker)
            || source.getDirectEntity() != attacker) return;
        var weapon = attacker.getMainHandItem();
        var coating = coating(weapon);
        if (coating == null) return;
        give(level, coating.potion(), attacker, target);
        if (coating.hits() <= 1) weapon.remove(COATING);
        else weapon.set(COATING, new Coating(coating.potion(), coating.hits() - 1));
        level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, ARGB.opaque(coating.potion().getColor())),
            target.getX(), target.getY(0.5), target.getZ(), 8, 0.25, 0.3, 0.25, 0.0);
    }

    /** Each effect for 3 seconds more than the target has left of it, but never longer than the potion gives. */
    public static void give(ServerLevel level, PotionContents potion, LivingEntity attacker, LivingEntity target) {
        for (var effect : potion.getAllEffects()) {
            var type = effect.getEffect();
            if (type.value().isInstantaneous()) {
                type.value().applyInstantaneousEffect(level, attacker, attacker, target, effect.getAmplifier(), 1.0);
                continue;
            }
            var has = target.getEffect(type);
            int left = has != null && has.getAmplifier() == effect.getAmplifier() ? has.getDuration() : 0;
            if (effect.isInfiniteDuration()) left = 0;
            int full = effect.isInfiniteDuration() ? Integer.MAX_VALUE : effect.getDuration();
            int duration = Math.min(full, left + ticksPerHit());
            if (duration <= left) continue;
            target.addEffect(new MobEffectInstance(type, duration, effect.getAmplifier(), effect.isAmbient(), effect.isVisible()), attacker);
        }
    }
}
