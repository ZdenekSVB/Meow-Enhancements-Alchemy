package dev.meow.alchemy.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets hunters get a goal for transformed prey. */
@Mixin(Mob.class)
public interface MobTargetsAccessor {
    @Accessor("targetSelector")
    GoalSelector meowAlchemy$targetSelector();
}
