package dev.meow.alchemy.flask;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.HitResult;

/** Drinks like a bottle, one dose at a time; fills at water and takes bottles of the same potion. */
public final class FlaskItem extends Item {
    private static final int DRINK_TICKS = 32;

    public FlaskItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var flask = player.getItemInHand(hand);
        if (fillWithWater(level, player, flask)) return InteractionResult.SUCCESS;
        if (AlchemyFlask.doses(flask) == 0) return InteractionResult.PASS;
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    /** An empty flask, or one of water that is not full, fills to the top at a water source. */
    private static boolean fillWithWater(Level level, Player player, ItemStack flask) {
        var water = new PotionContents(Potions.WATER);
        int doses = AlchemyFlask.doses(flask);
        if (doses == AlchemyFlask.MAX_DOSES || doses > 0 && !water.equals(AlchemyFlask.contents(flask))) return false;
        var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) return false;
        if (!level.mayInteract(player, hit.getBlockPos())) return false;
        level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, hit.getBlockPos());
        if (!level.isClientSide()) AlchemyFlask.fill(flask, water, AlchemyFlask.MAX_DOSES);
        return true;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.DRINK; }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return AlchemyFlask.doses(stack) > 0 ? DRINK_TICKS : 0; }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof Player player) AlchemyFlask.drink(level, player, stack);
        return stack;
    }

    /** A carried bottle clicked onto the flask is poured in; the empty bottle stays on the cursor. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack flask, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (action != ClickAction.PRIMARY || !carried.is(Items.POTION) || !slot.allowModification(player)) return false;
        if (!AlchemyFlask.pour(flask, carried)) {
            player.playSound(SoundEvents.BUNDLE_INSERT_FAIL, 1.0F, 1.0F);
            return true;
        }
        carried.shrink(1);
        var empty = new ItemStack(Items.GLASS_BOTTLE);
        if (carried.isEmpty()) access.set(empty);
        else if (!player.getInventory().add(empty)) player.drop(empty, false, net.minecraft.util.Prediction.SERVER_ONLY);
        player.playSound(SoundEvents.BOTTLE_FILL, 1.0F, 1.0F);
        slot.setChanged();
        return true;
    }

    /** The flask carried onto a potion slot takes that bottle in and leaves an empty one. */
    @Override
    public boolean overrideStackedOnOther(ItemStack flask, Slot slot, ClickAction action, Player player) {
        var bottle = slot.getItem();
        if (action != ClickAction.PRIMARY || !bottle.is(Items.POTION) || !slot.allowModification(player)) return false;
        if (!AlchemyFlask.canPour(flask, bottle)) return false;
        var taken = slot.safeTake(1, 1, player);
        AlchemyFlask.pour(flask, taken);
        var empty = new ItemStack(Items.GLASS_BOTTLE);
        if (slot.mayPlace(empty)) slot.setByPlayer(empty);
        else if (!player.getInventory().add(empty)) player.drop(empty, false, net.minecraft.util.Prediction.SERVER_ONLY);
        player.playSound(SoundEvents.BOTTLE_FILL, 1.0F, 1.0F);
        return true;
    }

    @Override
    public Component getName(ItemStack stack) {
        var contents = AlchemyFlask.contents(stack);
        if (contents == null) return super.getName(stack);
        return Component.translatable("item.meow_alchemy.flask.filled", contents.getName("item.minecraft.potion.effect."));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) { return AlchemyFlask.doses(stack) > 0; }

    @Override
    public int getBarWidth(ItemStack stack) { return Math.round(MAX_BAR_WIDTH * AlchemyFlask.doses(stack) / (float) AlchemyFlask.MAX_DOSES); }

    @Override
    public int getBarColor(ItemStack stack) {
        var contents = AlchemyFlask.contents(stack);
        return contents == null ? 0x55FF55 : contents.getColor() & 0xFFFFFF;
    }
}
