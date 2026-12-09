package dev.meow.alchemy.mixin;

import dev.meow.alchemy.animal.AnimalForms;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A transformed animal does not breed. */
@Mixin(Animal.class)
abstract class AnimalFormBreedMixin {
    @Inject(method = "canFallInLove", at = @At("HEAD"), cancellable = true)
    private void meowAlchemy$noLoveAsAnimal(CallbackInfoReturnable<Boolean> cir) {
        if (AnimalForms.form((Animal) (Object) this) != null) cir.setReturnValue(false);
    }
}
