package dev.meow.alchemy.mixin;

import dev.meow.alchemy.AlchemyBrewing;
import dev.meow.alchemy.AlchemyChain;
import dev.meow.alchemy.AlchemyStandMenu;
import dev.meow.alchemy.StandPlan;
import dev.meow.alchemy.StandUpgrades;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrewingStandBlockEntity.class)
abstract class BrewingStandMixin {
    @Shadow private int brewTime;
    @Shadow private int fuel;
    @Shadow @Final protected ContainerData dataAccess;

    /** Quick Brew: one extra tick of progress per tick, so a round takes half the time. */
    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void meow$quickBrew(ServerLevel level, BlockPos pos, BlockState state, BrewingStandBlockEntity entity, CallbackInfo ci) {
        var self = (BrewingStandMixin) (Object) entity;
        AlchemyChain.tick(level, entity, self.brewTime, self.fuel);
        if (self.brewTime > 1 && StandUpgrades.has(entity, StandPlan.FAST)) self.brewTime--;
    }

    @Inject(method = "isBrewable", at = @At("HEAD"), cancellable = true)
    private static void meow$planBrewable(ServerLevel level, BrewingStandBlockEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (AlchemyBrewing.canBrew(level, entity)) cir.setReturnValue(true);
    }

    @Inject(method = "doBrew", at = @At("HEAD"), cancellable = true)
    private static void meow$planBrew(ServerLevel level, BlockPos pos, BrewingStandBlockEntity entity, CallbackInfo ci) {
        var self = (BrewingStandMixin) (Object) entity;
        // Quick Brew burns a second fuel use for every finished round.
        if (self.fuel > 0 && StandUpgrades.has(entity, StandPlan.FAST)) self.fuel--;
        if (AlchemyBrewing.brew(level, pos, entity)) {
            meow$markBrewed(entity);
            ci.cancel();
        }
    }

    @Inject(method = "doBrew", at = @At("TAIL"))
    private static void meow$vanillaBrewed(ServerLevel level, BlockPos pos, BrewingStandBlockEntity entity, CallbackInfo ci) {
        meow$markBrewed(entity);
    }

    /** Hand-brewed bottles are remembered so that taking one out counts in the notebook; Chain rounds do not count. */
    private static void meow$markBrewed(BrewingStandBlockEntity entity) {
        var upgrades = StandUpgrades.peek(entity);
        if (upgrades == null || !upgrades.has(StandPlan.CHAIN)) return;
        for (int i = 0; i < 3; i++) {
            var bottle = entity.getItem(i);
            upgrades.setBrewed(i, upgrades.running() || bottle.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : bottle.copy());
        }
    }

    @Inject(method = "createMenu", at = @At("HEAD"), cancellable = true)
    private void meow$menu(int containerId, Inventory inventory, CallbackInfoReturnable<AbstractContainerMenu> cir) {
        var stand = (BrewingStandBlockEntity) (Object) this;
        cir.setReturnValue(new AlchemyStandMenu(containerId, inventory, stand, dataAccess, StandUpgrades.of(stand)));
    }
}
