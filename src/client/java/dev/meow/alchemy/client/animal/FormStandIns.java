package dev.meow.alchemy.client.animal;

import dev.meow.alchemy.animal.AnimalForm;
import dev.meow.alchemy.animal.AnimalForms;
import dev.meow.alchemy.mixin.client.WalkAnimationAccessor;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Client-only animals that stand in for transformed bodies when drawing: never added to the world, they copy the
 * body's place, turn, walk and age each frame, so the animal's own renderer draws them.
 */
public final class FormStandIns {
    private record StandIn(AnimalForm form, LivingEntity entity) {}

    private static final Map<Entity, StandIn> STAND_INS = new WeakHashMap<>();

    /** Set while the local player's own state is extracted: that must stay a player's. */
    public static boolean extractingPlayerState;

    private FormStandIns() {}

    /** The animal to draw instead of this entity, or null to draw it as it is. */
    public static LivingEntity standIn(Entity entity) {
        if (extractingPlayerState || !(entity instanceof LivingEntity body)) return null;
        var form = AnimalForms.form(body);
        if (form == null) {
            STAND_INS.remove(entity);
            return null;
        }
        var standIn = STAND_INS.get(entity);
        if (standIn == null || standIn.form() != form || standIn.entity().level() != body.level()) {
            var created = form.type.create(body.level(), EntitySpawnReason.LOAD);
            if (created == null) return null;
            standIn = new StandIn(form, created);
            STAND_INS.put(entity, standIn);
        }
        copy(body, standIn.entity());
        return standIn.entity();
    }

    private static void copy(LivingEntity from, LivingEntity to) {
        to.setId(from.getId());
        to.setPos(from.getX(), from.getY(), from.getZ());
        to.xo = from.xo;
        to.yo = from.yo;
        to.zo = from.zo;
        to.xOld = from.xOld;
        to.yOld = from.yOld;
        to.zOld = from.zOld;
        to.setYRot(from.getYRot());
        to.yRotO = from.yRotO;
        to.setXRot(from.getXRot());
        to.xRotO = from.xRotO;
        to.yBodyRot = from.yBodyRot;
        to.yBodyRotO = from.yBodyRotO;
        to.yHeadRot = from.yHeadRot;
        to.yHeadRotO = from.yHeadRotO;
        to.tickCount = from.tickCount;
        to.setOnGround(from.onGround());
        to.hurtTime = from.hurtTime;
        to.deathTime = from.deathTime;
        to.setInvisible(from.isInvisible());
        to.setSharedFlagOnFire(from.isOnFire());
        if (to instanceof AgeableMob young) young.setBaby(from.isBaby());
        if (from instanceof Player player) {
            to.setCustomName(player.getDisplayName());
            to.setCustomNameVisible(true);
        } else {
            to.setCustomName(from.getCustomName());
            to.setCustomNameVisible(from.isCustomNameVisible());
        }
        var walkFrom = (WalkAnimationAccessor) from.walkAnimation;
        var walkTo = (WalkAnimationAccessor) to.walkAnimation;
        to.walkAnimation.setSpeed(walkFrom.meowAlchemy$speed());
        walkTo.meowAlchemy$setSpeedOld(walkFrom.meowAlchemy$speedOld());
        walkTo.meowAlchemy$setPosition(from.walkAnimation.position());
    }
}
