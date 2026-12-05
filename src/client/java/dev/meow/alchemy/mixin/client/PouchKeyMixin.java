package dev.meow.alchemy.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meow.alchemy.client.pouch.PouchKeys;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Watches key presses in play for the pouch key sets; the key still does whatever else it is bound to. */
@Mixin(KeyboardHandler.class)
abstract class PouchKeyMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void meowAlchemy$pouchSet(long window, int action, KeyEvent event, CallbackInfo callback) {
        if (action == InputConstants.PRESS) PouchKeys.onKeyPress(event);
    }
}
