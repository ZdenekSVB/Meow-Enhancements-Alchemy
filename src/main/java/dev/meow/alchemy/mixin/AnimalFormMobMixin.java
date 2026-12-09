package dev.meow.alchemy.mixin;

import dev.meow.alchemy.animal.AnimalForms;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A transformed animal sounds like the animal. */
@Mixin(Mob.class)
abstract class AnimalFormMobMixin {
    @Inject(method = "playAmbientSound", at = @At("HEAD"), cancellable = true)
    private void meowAlchemy$formAmbient(CallbackInfo ci) {
        var self = (Mob) (Object) this;
        var form = AnimalForms.form(self);
        if (form == null) return;
        self.playSound(form.ambient, 1, (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.2f + 1);
        ci.cancel();
    }
}
