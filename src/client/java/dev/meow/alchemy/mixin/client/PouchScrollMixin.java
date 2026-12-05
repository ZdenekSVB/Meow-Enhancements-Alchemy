package dev.meow.alchemy.mixin.client;

import dev.meow.alchemy.client.pouch.PouchClient;
import dev.meow.alchemy.pouch.PotionPouch;
import dev.meow.alchemy.pouch.PouchMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Alt + scroll over a pouch in any inventory screen (or over the bottles of an open pouch) picks its bottle. */
@Mixin(AbstractContainerScreen.class)
abstract class PouchScrollMixin {
    @Shadow private Slot getHoveredSlot(double x, double y) { throw new AssertionError(); }
    @Unique private ScrollWheelHandler meowAlchemy$wheel = new ScrollWheelHandler();
    @Unique private int meowAlchemy$lastSlot = Inventory.NOT_FOUND_INDEX;

    @Unique private static int meowAlchemy$target(Inventory inventory, Slot slot) {
        if (slot == null || !slot.isActive()) return Inventory.NOT_FOUND_INDEX;
        if (inventory.player.containerMenu instanceof PouchMenu menu && slot.index < menu.bottleSlots())
            return menu.inventorySlot();
        if (slot.container != inventory || !PotionPouch.isPouch(slot.getItem())) return Inventory.NOT_FOUND_INDEX;
        return slot.getContainerSlot();
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void meowAlchemy$scrollPouch(double x, double y, double horizontal, double vertical,
                                         CallbackInfoReturnable<Boolean> callback) {
        var client = Minecraft.getInstance();
        if (!client.hasAltDown()) {
            meowAlchemy$lastSlot = Inventory.NOT_FOUND_INDEX;
            return;
        }
        var player = client.player;
        if (player == null || vertical == 0) return;
        int target = meowAlchemy$target(player.getInventory(), getHoveredSlot(x, y));
        if (target != meowAlchemy$lastSlot) {
            meowAlchemy$wheel = new ScrollWheelHandler();
            meowAlchemy$lastSlot = target;
        }
        if (target < 0) return;
        int steps = meowAlchemy$wheel.onMouseScroll(0, vertical).y;
        if (steps == 0 || PouchClient.cycle(target, steps < 0)) callback.setReturnValue(true);
    }
}
