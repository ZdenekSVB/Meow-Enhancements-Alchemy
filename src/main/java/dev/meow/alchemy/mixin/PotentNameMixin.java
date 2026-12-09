package dev.meow.alchemy.mixin;

import dev.meow.alchemy.vapors.PotentVapors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** "Potent Lingering Potion of …" for a potent potion. */
@Mixin(PotionItem.class)
abstract class PotentNameMixin {
    @Inject(method = "getName", at = @At("RETURN"), cancellable = true)
    private void meow$potentName(ItemStack stack, CallbackInfoReturnable<Component> cir) {
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents != null && PotentVapors.isPotent(stack)) cir.setReturnValue(PotentVapors.name(contents, cir.getReturnValue()));
    }
}
