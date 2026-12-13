package dev.meow.alchemy.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Alt + scroll over a pouch reaches the pouch before anything else sees the wheel (POP P11-A). Inventory mods that
 * move items with the wheel (Item Scroller through malilib, which listens at the start of onScroll) would otherwise
 * take a bottle out while the pick switches. Without Alt, or away from a pouch, nothing changes; the slot itself
 * picks the bottle ({@link PouchScrollMixin}).
 */
@Mixin(MouseHandler.class)
abstract class PouchScrollFirstMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void meowAlchemy$pouchFirst(long window, double horizontal, double vertical, CallbackInfo callback) {
        var client = Minecraft.getInstance();
        if (vertical == 0 || window != client.getWindow().handle() || client.player == null || !client.hasAltDown()) return;
        if (!(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
        var hovered = ((HoveredSlotAccessor) screen).meowAlchemy$hoveredSlot();
        if (hovered == null || dev.meow.alchemy.client.pouch.PouchClient.scrollTarget(client.player.getInventory(), hovered.slot()) < 0) return;
        double x = ((MouseHandler) (Object) this).getScaledXPos(client.getWindow());
        double y = ((MouseHandler) (Object) this).getScaledYPos(client.getWindow());
        hovered.mouseScrolled(x, y, horizontal, vertical);
        callback.cancel();
    }
}
