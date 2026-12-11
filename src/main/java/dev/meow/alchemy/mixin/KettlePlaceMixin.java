package dev.meow.alchemy.mixin;

import dev.meow.alchemy.cauldron.GreatKettle;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A placed cauldron or campfire may complete a great kettle: it merges right away. */
@Mixin(BlockItem.class)
abstract class KettlePlaceMixin {
    @Inject(method = "placeBlock", at = @At("RETURN"))
    private void meowAlchemy$mergeKettle(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) GreatKettle.placed(context.getLevel(), context.getClickedPos(), state);
    }
}
