package dev.meow.alchemy.mixin.client;

import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Copies the walk of a transformed body onto the animal drawn for it. */
@Mixin(WalkAnimationState.class)
public interface WalkAnimationAccessor {
    @Accessor("speedOld") float meowAlchemy$speedOld();
    @Accessor("speedOld") void meowAlchemy$setSpeedOld(float value);
    @Accessor("speed") float meowAlchemy$speed();
    @Accessor("position") void meowAlchemy$setPosition(float value);
}
