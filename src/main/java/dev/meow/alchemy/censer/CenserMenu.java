package dev.meow.alchemy.censer;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The censer's screen ("O-B"): three bottle slots, the fuel slot, and buttons for the range and the targets. */
public final class CenserMenu extends AbstractContainerMenu {
    /** Buttons: FIRST_RANGE + 0..2 sets the range, TARGETS switches who it works on. */
    public static final int FIRST_RANGE = 0, TARGETS = 10;
    public static final int BOTTLE_X = 15, BOTTLE_Y = 23, BOTTLE_STEP = 20, FUEL_X = 35, FUEL_Y = 53, INVENTORY_Y = 140;

    private final Container container;
    private final ContainerData data;
    private final CenserBlockEntity censer;

    public CenserMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(Censer.SLOTS), new SimpleContainerData(5), null);
    }

    CenserMenu(int id, Inventory inventory, CenserBlockEntity censer, ContainerData data) {
        this(id, inventory, censer, data, censer);
    }

    private CenserMenu(int id, Inventory inventory, Container container, ContainerData data, CenserBlockEntity censer) {
        super(Censer.MENU, id);
        this.container = container;
        this.data = data;
        this.censer = censer;
        checkContainerSize(container, Censer.SLOTS);
        container.startOpen(inventory.player);
        for (int slot = 0; slot < Censer.POTION_SLOTS; slot++) {
            int index = slot;
            addSlot(new Slot(container, slot, BOTTLE_X + slot * BOTTLE_STEP, BOTTLE_Y, Slot.Section.CONTAINER) {
                @Override public boolean mayPlace(ItemStack stack) { return accepts(index, stack); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        addSlot(new Slot(container, Censer.FUEL_SLOT, FUEL_X, FUEL_Y, Slot.Section.FUEL) {
            @Override public boolean mayPlace(ItemStack stack) { return Censer.isFuel(stack); }
        });
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    /** Same rule as the block: bottles only of one potion. The client checks the slots it sees. */
    private boolean accepts(int slot, ItemStack stack) {
        if (censer != null) return censer.accepts(slot, stack);
        if (!Censer.burns(stack)) return false;
        for (int other = 0; other < Censer.POTION_SLOTS; other++) {
            var bottle = container.getItem(other);
            if (other != slot && Censer.burns(bottle) && !ItemStack.isSameItemSameComponents(bottle, stack)) return false;
        }
        return true;
    }

    public int range() { return data.get(0); }
    public int targets() { return data.get(1); }
    public int fuel() { return data.get(2); }
    public int bottle() { return data.get(3); }
    public int status() { return data.get(4); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (censer == null || !stillValid(player)) return false;
        if (id >= FIRST_RANGE && id < FIRST_RANGE + Censer.RANGES.length) {
            censer.setRange(id - FIRST_RANGE);
            return true;
        }
        if (id == TARGETS) {
            censer.setTargets(censer.state().targets() == Censer.TARGETS_EVERYONE ? Censer.TARGETS_BY_POTION : Censer.TARGETS_EVERYONE);
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (index < Censer.SLOTS) moved = moveItemStackTo(stack, Censer.SLOTS, slots.size(), true);
        else if (Censer.isFuel(stack)) moved = moveItemStackTo(stack, Censer.FUEL_SLOT, Censer.FUEL_SLOT + 1, false);
        else {
            moved = false;
            for (int bottle = 0; bottle < Censer.POTION_SLOTS && !moved; bottle++)
                if (!getSlot(bottle).hasItem() && accepts(bottle, stack)) moved = moveItemStackTo(stack, bottle, bottle + 1, false);
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
