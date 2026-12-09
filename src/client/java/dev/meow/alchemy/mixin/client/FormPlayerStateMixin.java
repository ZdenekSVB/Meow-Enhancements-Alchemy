package dev.meow.alchemy.mixin.client;

import dev.meow.alchemy.client.animal.FormStandIns;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The local player's own state (first-person hands, camera) stays a player's even when the body is an animal. */
@Mixin(LevelExtractor.class)
abstract class FormPlayerStateMixin {
    @Inject(method = "extractPlayerState", at = @At("HEAD"))
    private void meowAlchemy$playerStateStart(CallbackInfo ci) {
        FormStandIns.extractingPlayerState = true;
    }

    @Inject(method = "extractPlayerState", at = @At("RETURN"))
    private void meowAlchemy$playerStateEnd(CallbackInfo ci) {
        FormStandIns.extractingPlayerState = false;
    }
}
