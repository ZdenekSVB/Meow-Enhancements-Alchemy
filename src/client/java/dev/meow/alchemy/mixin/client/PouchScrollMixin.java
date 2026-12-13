package dev.meow.alchemy.mixin.client;

import dev.meow.alchemy.client.pouch.PouchClient;
import dev.meow.alchemy.pouch.PotionPouch;
import dev.meow.alchemy.pouch.PouchMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Alt + scroll over a pouch in any inventory screen (or over the bottles of an open pouch) picks its bottle.
 * Since MC 26.4 each slot is a widget that gets the scroll itself; the wheel state is shared, one mouse.
 */
@Mixin(SlotWidget.class)
abstract class PouchScrollMixin {
    @Unique private static ScrollWheelHandler meowAlchemy$wheel = new ScrollWheelHandler();
    @Unique private static int meowAlchemy$lastSlot = Inventory.NOT_FOUND_INDEX;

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
        int target = PouchClient.scrollTarget(player.getInventory(), ((SlotWidget) (Object) this).slot());
        if (target != meowAlchemy$lastSlot) {
            meowAlchemy$wheel = new ScrollWheelHandler();
            meowAlchemy$lastSlot = target;
        }
        if (target < 0) return;
        int steps = meowAlchemy$wheel.onMouseScroll(0, vertical).y;
        if (steps == 0 || PouchClient.cycle(target, steps < 0)) callback.setReturnValue(true);
    }
}
