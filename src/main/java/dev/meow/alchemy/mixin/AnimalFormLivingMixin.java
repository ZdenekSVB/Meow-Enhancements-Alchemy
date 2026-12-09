package dev.meow.alchemy.mixin;

import dev.meow.alchemy.animal.AnimalForm;
import dev.meow.alchemy.animal.AnimalForms;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A transformed body: the animal's size, fall, hurt sound and drop; the per-tick work of AnimalForms. */
@Mixin(LivingEntity.class)
abstract class AnimalFormLivingMixin {
    @Unique private AnimalForm meowAlchemy$lastForm;
    @Unique private boolean meowAlchemy$crouched;

    @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
    private void meowAlchemy$formSize(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        var form = AnimalForms.form((LivingEntity) (Object) this);
        if (form != null) cir.setReturnValue(form.type.getDimensions());
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void meowAlchemy$formTick(CallbackInfo ci) {
        var self = (LivingEntity) (Object) this;
        var form = AnimalForms.form(self);
        // The client learns the form from the synced attachment: resize when it changes.
        if (form != meowAlchemy$lastForm) {
            meowAlchemy$lastForm = form;
            self.refreshDimensions();
        }
        boolean crouching = self instanceof Player player && player.isShiftKeyDown();
        AnimalForms.tick(self, crouching && !meowAlchemy$crouched);
        meowAlchemy$crouched = crouching;
    }

    @Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
    private void meowAlchemy$noFallDamage(double distance, float multiplier, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        var form = AnimalForms.form((LivingEntity) (Object) this);
        if (form != null && form.flutters) cir.setReturnValue(false);
    }

    @Inject(method = "playHurtSound", at = @At("HEAD"), cancellable = true)
    private void meowAlchemy$formHurtSound(DamageSource source, CallbackInfo ci) {
        var self = (LivingEntity) (Object) this;
        var form = AnimalForms.form(self);
        if (form == null) return;
        self.playSound(form.hurt, 1, (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.2f + 1);
        ci.cancel();
    }

    /** A transformed animal drops what the animal drops; a player keeps the usual death. */
    @Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",
        at = @At("HEAD"), cancellable = true)
    private void meowAlchemy$formDrop(ServerLevel level, DamageSource source, boolean playerKilled, CallbackInfo ci) {
        var self = (LivingEntity) (Object) this;
        var form = AnimalForms.form(self);
        if (form == null || self instanceof Player) return;
        form.type.getDefaultLootTable().ifPresent(table -> self.dropFromLootTable(level, source, playerKilled, table));
        ci.cancel();
    }
}
