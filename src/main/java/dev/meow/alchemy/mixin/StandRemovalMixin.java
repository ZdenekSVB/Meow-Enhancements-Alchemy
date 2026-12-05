package dev.meow.alchemy.mixin;

import dev.meow.alchemy.StandUpgrades;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A broken brewing stand drops its plans, storage and poured potions next to the vanilla items. */
@Mixin(BlockEntity.class)
abstract class StandRemovalMixin {
    @Inject(method = "preRemoveSideEffects", at = @At("HEAD"))
    private void meow$dropUpgrades(BlockPos pos, BlockState state, CallbackInfo ci) {
        if ((Object) this instanceof BrewingStandBlockEntity stand && stand.getLevel() != null && !stand.getLevel().isClientSide())
            StandUpgrades.dropFrom(stand, stand.getLevel(), pos);
    }
}
