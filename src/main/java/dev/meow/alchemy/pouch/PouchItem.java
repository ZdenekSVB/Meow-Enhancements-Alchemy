package dev.meow.alchemy.pouch;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** Right click opens the pouch like the Fletching quiver; Shift + right click drinks the selected bottle. */
public final class PouchItem extends Item {
    private static final int DRINK_TICKS = 32;
    private final int slots, sets;

    public PouchItem(Properties properties, int slots, int sets) {
        super(properties);
        this.slots = slots;
        this.sets = sets;
    }

    public int slots() { return slots; }

    public int sets() { return sets; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var pouch = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            if (PotionPouch.bottle(pouch, PotionPouch.selected(pouch)).isEmpty()) return InteractionResult.FAIL;
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer server) open(server, hand == InteractionHand.OFF_HAND
            ? Inventory.SLOT_OFFHAND : player.getInventory().getSelectedSlot());
        return InteractionResult.SUCCESS;
    }

    public static void open(ServerPlayer player, int inventorySlot) {
        var pouch = player.getInventory().getItem(inventorySlot);
        if (!PotionPouch.isPouch(pouch)) return;
        var data = new PouchMenu.OpeningData(inventorySlot, PotionPouch.slots(pouch), PotionPouch.sets(pouch), PotionPouch.upgraded(pouch));
        player.openMenu(new ExtendedMenuProvider<PouchMenu.OpeningData>() {
            @Override public Component getDisplayName() { return pouch.getHoverName(); }
            @Override public PouchMenu.OpeningData getScreenOpeningData(ServerPlayer user) { return data; }
            @Override public PouchMenu createMenu(int id, Inventory inventory, Player user) { return new PouchMenu(id, inventory, data); }
        });
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.DRINK; }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return PotionPouch.bottle(stack, PotionPouch.selected(stack)).isEmpty() ? 0 : DRINK_TICKS;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack pouch, Level level, LivingEntity entity) {
        if (entity instanceof Player player) PotionPouch.drink(level, player, pouch, PotionPouch.selected(pouch));
        return pouch;
    }

    /** A potion clicked onto the pouch goes in. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack pouch, ItemStack carried, Slot slot, ClickAction action,
                                           Player player, SlotAccess cursor) {
        if (action != ClickAction.PRIMARY || !slot.isActive() || !PotionPouch.fits(carried)) return false;
        if (slot.allowModification(player) && PotionPouch.insert(pouch, carried)) {
            carried.shrink(1);
            slot.setChanged();
            player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.getRandom().nextFloat() * 0.4F);
        } else {
            player.playSound(SoundEvents.BUNDLE_INSERT_FAIL, 1.0F, 1.0F);
        }
        return true;
    }

    /** The pouch on the cursor picks a potion up from a slot, or right-click puts the selected bottle into an empty slot. */
    @Override
    public boolean overrideStackedOnOther(ItemStack pouch, Slot slot, ClickAction action, Player player) {
        if (!slot.isActive()) return false;
        var item = slot.getItem();
        if (action == ClickAction.SECONDARY && item.isEmpty()) {
            var bottle = PotionPouch.bottle(pouch, PotionPouch.selected(pouch));
            if (!bottle.isEmpty() && slot.mayPlace(bottle)) {
                slot.safeInsert(PotionPouch.takeSelected(pouch));
                player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + player.getRandom().nextFloat() * 0.4F);
            }
            return true;
        }
        if (action != ClickAction.PRIMARY || !PotionPouch.fits(item)) return false;
        if (!PotionPouch.hasRoom(pouch)) {
            player.playSound(SoundEvents.BUNDLE_INSERT_FAIL, 1.0F, 1.0F);
            return true;
        }
        var taken = slot.safeTake(1, 1, player);
        if (taken.isEmpty()) return true;
        if (PotionPouch.insert(pouch, taken)) player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.getRandom().nextFloat() * 0.4F);
        else slot.safeInsert(taken);
        return true;
    }
}
