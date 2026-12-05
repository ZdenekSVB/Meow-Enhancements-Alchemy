package dev.meow.alchemy.mixin.client;

import dev.meow.alchemy.coating.WeaponCoating;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A coated weapon shows its hits left as a bar in the potion's colour along the top of the slot (durability stays at the bottom). */
@Mixin(GuiGraphicsExtractor.class)
abstract class CoatingBarMixin {
    @Shadow
    public abstract void fill(int x0, int y0, int x1, int y1, int color);

    @Inject(method = "itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V", at = @At("TAIL"))
    private void meow_alchemy$coatingBar(Font font, ItemStack stack, int x, int y, String countText, CallbackInfo ci) {
        var coating = stack.isEmpty() ? null : WeaponCoating.coating(stack);
        if (coating == null) return;
        int width = Math.max(1, Math.round(13.0F * coating.hits() / WeaponCoating.MAX_HITS));
        fill(x + 2, y + 1, x + 15, y + 3, 0xFF000000);
        fill(x + 2, y + 1, x + 2 + width, y + 2, ARGB.opaque(coating.potion().getColor()));
    }
}
