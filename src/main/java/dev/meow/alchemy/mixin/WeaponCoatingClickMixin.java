package dev.meow.alchemy.mixin;

import dev.meow.alchemy.coating.WeaponCoating;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A potion (or water, or milk) on the cursor clicked onto a weapon in a slot coats (or washes) the weapon. */
@Mixin(ItemStack.class)
abstract class WeaponCoatingClickMixin {
    @Inject(method = "overrideOtherStackedOnMe", at = @At("HEAD"), cancellable = true)
    private void meow_alchemy$coat(ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess cursor,
                                   CallbackInfoReturnable<Boolean> cir) {
        var self = (ItemStack) (Object) this;
        if (slot.allowModification(player) && WeaponCoating.clickedOn(self, carried, player, cursor)) {
            slot.setChanged();
            cir.setReturnValue(true);
        }
    }
}
