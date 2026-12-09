package dev.meow.alchemy.mixin.client;

import dev.meow.alchemy.client.animal.FormStandIns;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A transformed animal or player is drawn as the animal it turned into. */
@Mixin(EntityRenderDispatcher.class)
abstract class AnimalFormRenderMixin {
    /** Set while the stand-in itself is extracted, so it is drawn as it is. */
    @Unique private static boolean meowAlchemy$drawingStandIn;

    @Inject(method = "extractEntity", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void meowAlchemy$drawForm(E entity, float partialTicks, CallbackInfoReturnable<EntityRenderState> cir) {
        if (meowAlchemy$drawingStandIn) return;
        var standIn = FormStandIns.standIn(entity);
        if (standIn == null) return;
        meowAlchemy$drawingStandIn = true;
        try {
            cir.setReturnValue(((EntityRenderDispatcher) (Object) this).extractEntity(standIn, partialTicks));
        } finally {
            meowAlchemy$drawingStandIn = false;
        }
    }
}
