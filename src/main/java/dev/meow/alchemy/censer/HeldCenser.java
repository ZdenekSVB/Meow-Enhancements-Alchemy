package dev.meow.alchemy.censer;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.AABB;

/**
 * The censer held in the off hand ("H-A"): whatever bottle it holds, it keeps a cloud of 2 blocks around its holder
 * while it has a bottle and blaze powder; a bottle lasts 2 minutes. Its screen settings for who it works on still
 * count. The burning progress is kept in memory and written to the item only when a bottle or fuel runs out, so
 * the item in the hand does not change every second.
 */
public final class HeldCenser {
    private record Progress(ItemStack stack, int[] left) {}

    private static final Map<UUID, Progress> PROGRESS = new java.util.HashMap<>();

    private HeldCenser() {}

    /** Runs once a second (Censer.APPLY_TICKS) for every player. */
    public static void tick(ServerLevel level, Player player) {
        var stack = player.getOffhandItem();
        if (!stack.is(Censer.ITEM)) {
            PROGRESS.remove(player.getUUID());
            return;
        }
        var items = NonNullList.withSize(Censer.SLOTS, ItemStack.EMPTY);
        stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        int slot = -1;
        for (int i = 0; i < Censer.POTION_SLOTS && slot < 0; i++) if (Censer.burns(items.get(i))) slot = i;
        if (slot < 0) return;
        var state = stack.getOrDefault(Censer.STATE, Censer.State.DEFAULT);
        var progress = PROGRESS.get(player.getUUID());
        if (progress == null || progress.stack() != stack) {
            progress = new Progress(stack, new int[] {state.fuel(), state.bottle()});
            PROGRESS.put(player.getUUID(), progress);
        }
        int[] left = progress.left();
        boolean changed = false;
        if (left[0] <= 0) {
            if (!Censer.isFuel(items.get(Censer.FUEL_SLOT))) return;
            items.get(Censer.FUEL_SLOT).shrink(1);
            left[0] = Censer.fuelTicks();
            changed = true;
        }
        if (left[1] <= 0) {
            left[1] = Censer.BOTTLE_TICKS[0];
            changed = true;
        }
        var contents = items.get(slot).get(DataComponents.POTION_CONTENTS);
        var center = player.position().add(0, player.getBbHeight() / 2, 0);
        Censer.apply(level, contents, new AABB(center, center).inflate(Censer.HELD_RANGE + 0.5), state.targets(),
            entity -> entity.distanceToSqr(center) <= (Censer.HELD_RANGE + 0.5) * (Censer.HELD_RANGE + 0.5) ? Censer.SMOKE_SCALE : 0, player);
        level.sendParticles(Censer.particle(contents), center.x, player.getY() + 0.4, center.z, 10, 1.0, 0.3, 1.0, 0);
        level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.9, player.getZ(), 1, 0.2, 0.1, 0.2, 0.01);
        left[0] -= Censer.APPLY_TICKS;
        left[1] -= Censer.APPLY_TICKS;
        if (left[1] <= 0) {
            items.set(slot, new ItemStack(Items.GLASS_BOTTLE));
            left[1] = 0;
            changed = true;
        }
        if (left[0] < 0) left[0] = 0;
        if (changed) {
            stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
            stack.set(Censer.STATE, new Censer.State(state.range(), state.targets(), left[0], left[1]));
        }
    }

    /** For tests: forgets the progress kept in memory, as after a restart. */
    public static void forget(Player player) {
        PROGRESS.remove(player.getUUID());
    }
}
