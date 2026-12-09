package dev.meow.alchemy.mixin;

import dev.meow.alchemy.vapors.PotentVapors;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A potent lingering potion leaves a cloud that keeps its size. */
@Mixin(ThrownLingeringPotion.class)
abstract class PotentCloudMixin {
    @ModifyArg(method = "onHitAsPotion", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private Entity meow$steadyCloud(Entity entity) {
        if (entity instanceof AreaEffectCloud cloud && PotentVapors.isPotent(((ThrownLingeringPotion) (Object) this).getItem()))
            PotentVapors.steady(cloud);
        return entity;
    }
}
