package dev.meow.alchemy.animal;

import com.mojang.serialization.Codec;
import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.mixin.MobTargetsAccessor;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * The transformation and Youth at work. The form lives in a synced attachment so the client draws the animal and
 * both sides agree on the body's size; the effect only says how long it lasts. A transformed body has the animal's
 * health (as a share of the old one, both ways), its drop and its sounds; a player also falls, heals and is hunted
 * like it, and as a hen lays an egg when crouching (every 30 s at most).
 */
public final class AnimalForms {
    public static final AttachmentType<AnimalForm> FORM = AttachmentRegistry.create(MeowAlchemy.id("animal_form"),
        builder -> builder.persistent(Codec.STRING.xmap(AnimalForm::byId, f -> f.id))
            .syncWith(ByteBufCodecs.VAR_INT.map(n -> AnimalForm.values()[n], AnimalForm::ordinal), AttachmentSyncPredicate.all()));
    /** Set on an adult made young by Youth: it grows back when the effect ends. */
    public static final AttachmentType<Boolean> YOUNG = AttachmentRegistry.create(MeowAlchemy.id("youth"),
        builder -> builder.persistent(Codec.BOOL));
    /** Game time when a hen-player may lay the next egg (not saved: a new session starts ready). */
    public static final AttachmentType<Long> NEXT_EGG = AttachmentRegistry.create(MeowAlchemy.id("next_egg"));
    public static final TagKey<Block> GRAZING = TagKey.create(Registries.BLOCK, MeowAlchemy.id("animal_form_grazing"));
    private static final Identifier HEALTH = MeowAlchemy.id("animal_form_health");
    public static final int EGG_COOLDOWN = 30 * 20;
    private static final float TREAT_HEAL = 2, GRASS_HEAL = 1;

    private AnimalForms() {}

    public static AnimalForm form(Entity entity) {
        return entity.getAttached(FORM);
    }

    /** Players and animals can be transformed, but not into what they already are. */
    public static boolean canTransform(LivingEntity entity, AnimalForm form) {
        return (entity instanceof Player || entity instanceof Animal) && entity.getType() != form.type;
    }

    static void init() {
        ServerMobEffectEvents.AFTER_ADD.register((effect, entity, context) -> added(effect, entity));
        ServerMobEffectEvents.AFTER_REMOVE.register((effect, entity, context) -> removed(effect, entity));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && huntsAny(mob)) addHunt(mob);
        });
        UseItemCallback.EVENT.register((player, level, hand) -> treat(player, player.getItemInHand(hand)));
        UseEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (!(target instanceof LivingEntity living)) return InteractionResult.PASS;
            var stack = player.getItemInHand(hand);
            if (stack.is(Items.MILK_BUCKET) && !(living instanceof Player) && (form(living) != null || living.getAttached(YOUNG) != null)) {
                if (!level.isClientSide()) {
                    for (var holder : AnimalPotions.FORMS.values()) living.removeEffect(holder);
                    living.removeEffect(AnimalPotions.YOUTH);
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
                }
                return InteractionResult.SUCCESS;
            }
            // A transformed horse cannot be ridden, nor anything else used on it but the milk.
            return form(living) != null && !(living instanceof Player) ? InteractionResult.FAIL : InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            var form = form(player);
            if (form != null && form.grazes && state.is(GRAZING)) heal(player, GRASS_HEAL);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> entity.removeAttached(YOUNG));
    }

    // ---------- effects ----------

    private static void added(MobEffectInstance effect, LivingEntity entity) {
        if (effect.getEffect().is(AnimalPotions.YOUTH)) {
            if (entity instanceof AgeableMob mob && !mob.isBaby() && entity.getAttached(YOUNG) == null) {
                entity.setAttached(YOUNG, true);
                mob.setAge(-effect.getDuration());
            }
            return;
        }
        var form = AnimalPotions.formOf(effect.getEffect());
        if (form == null || !canTransform(entity, form)) return;
        // Turned off in the settings: the effect stays, the body does not change.
        if (entity instanceof Player && !dev.meow.alchemy.AlchemyConfig.gameplay().playerForms) return;
        for (var other : AnimalPotions.FORMS.entrySet())
            if (other.getKey() != form && entity.hasEffect(other.getValue())) entity.removeEffect(other.getValue());
        if (form(entity) == form) return;
        float share = entity.getHealth() / entity.getMaxHealth();
        var health = entity.getAttribute(Attributes.MAX_HEALTH);
        health.removeModifier(HEALTH);
        health.addPermanentModifier(new AttributeModifier(HEALTH, form.maxHealth() - health.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
        entity.setAttached(FORM, form);
        entity.setHealth(Math.max(1, share * entity.getMaxHealth()));
        entity.ejectPassengers();
        if (!(entity instanceof Player)) entity.stopRiding();
        entity.refreshDimensions();
        poof(entity);
    }

    private static void removed(MobEffectInstance effect, LivingEntity entity) {
        if (effect.getEffect().is(AnimalPotions.YOUTH)) {
            if (entity.removeAttached(YOUNG) != null && entity instanceof AgeableMob mob) mob.setAge(0);
            return;
        }
        var form = AnimalPotions.formOf(effect.getEffect());
        if (form == null || form(entity) != form) return;
        float share = entity.getHealth() / entity.getMaxHealth();
        entity.getAttribute(Attributes.MAX_HEALTH).removeModifier(HEALTH);
        entity.removeAttached(FORM);
        if (entity.isAlive()) entity.setHealth(Math.max(1, share * entity.getMaxHealth()));
        entity.refreshDimensions();
        poof(entity);
    }

    /** Called every tick on both sides (LivingEntity.aiStep): falling, Youth's age, the hen's egg. */
    public static void tick(LivingEntity entity, boolean crouchStarted) {
        var form = form(entity);
        if (form != null && form.flutters && !entity.onGround()) {
            var motion = entity.getDeltaMovement();
            if (motion.y < 0) entity.setDeltaMovement(motion.multiply(1, 0.6, 1));
        }
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (entity instanceof AgeableMob mob && entity.getAttached(YOUNG) != null) {
            var youth = entity.getEffect(AnimalPotions.YOUTH);
            if (youth != null) mob.setAge(-Math.max(1, youth.getDuration()));
        }
        if (form == AnimalForm.HEN && crouchStarted && entity instanceof Player player) {
            long now = level.getGameTime();
            Long next = player.getAttached(NEXT_EGG);
            if (next != null && now < next) return;
            player.setAttached(NEXT_EGG, now + EGG_COOLDOWN);
            player.spawnAtLocation(level, new ItemStack(Items.EGG));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 1,
                (player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.2f + 1);
        }
    }

    // ---------- player as an animal ----------

    private static InteractionResult treat(Player player, ItemStack stack) {
        var form = form(player);
        if (form == null || !form.treats.contains(stack.getItem())) return InteractionResult.PASS;
        if (player.getHealth() >= player.getMaxHealth() || player.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;
        if (!player.level().isClientSide()) {
            heal(player, TREAT_HEAL);
            stack.consume(1, player);
            player.getCooldowns().addCooldown(stack, 10);
        }
        return InteractionResult.SUCCESS;
    }

    private static void heal(Player player, float amount) {
        if (player.getHealth() >= player.getMaxHealth() || !(player.level() instanceof ServerLevel level)) return;
        player.heal(amount);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
        level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + player.getBbHeight() + 0.2, player.getZ(), 1, 0.1, 0, 0.1, 0);
    }

    // ---------- hunters ----------

    private static boolean huntsAny(Mob mob) {
        for (var form : AnimalForm.values()) if (form.hunters.contains(mob.getType())) return true;
        return false;
    }

    private static void addHunt(Mob mob) {
        ((MobTargetsAccessor) mob).meowAlchemy$targetSelector().addGoal(4, new NearestAttackableTargetGoal<>(mob, LivingEntity.class, 10, false, false,
            (target, level) -> hunts(mob, target)));
    }

    private static boolean hunts(Mob mob, LivingEntity target) {
        var form = form(target);
        if (form == null || !form.hunters.contains(mob.getType())) return false;
        return !(mob instanceof TamableAnimal tame && tame.isTame());
    }

    private static void poof(LivingEntity entity) {
        if (entity.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + entity.getBbHeight() / 2, entity.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
    }
}
