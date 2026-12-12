package dev.meow.alchemy.pouch;

import dev.meow.alchemy.MeowAlchemy;
import io.netty.buffer.ByteBuf;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The opened pouch: its bottles in a 2×2 or 3×N grid, the player inventory below, and the self-drinking settings. */
public final class PouchMenu extends AbstractContainerMenu {
    public record OpeningData(int inventorySlot, int slots, int sets, boolean upgraded) {
        static final StreamCodec<ByteBuf, OpeningData> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpeningData::inventorySlot,
            ByteBufCodecs.VAR_INT, OpeningData::slots,
            ByteBufCodecs.VAR_INT, OpeningData::sets,
            ByteBufCodecs.BOOL, OpeningData::upgraded,
            OpeningData::new);
    }

    public static final MenuType<PouchMenu> TYPE = Registry.register(BuiltInRegistries.MENU, MeowAlchemy.id("potion_pouch"),
        new ExtendedMenuType<>(PouchMenu::new, OpeningData.CODEC));

    /** Menu buttons. Mark toggles are FIRST_TOGGLE + mode * 16 + slot. */
    public static final int THRESHOLD_LESS = 1, THRESHOLD_MORE = 2, BATTLE_SWITCH = 3, FIRST_TOGGLE = 100;
    public static final int GRID_X = 15, GRID_Y = 23, CELL_X = 20, CELL_Y = 24, INVENTORY_Y = 140;

    private final Inventory inventory;
    private final OpeningData data;
    private final ItemStack opened;
    private final DataSlot rescue, battle, set0, set1, set2, threshold, battleOn, selected;

    public PouchMenu(int id, Inventory inventory, OpeningData data) {
        super(TYPE, id);
        this.inventory = inventory;
        this.data = data;
        boolean server = !inventory.player.level().isClientSide();
        opened = server ? inventory.getItem(data.inventorySlot()) : ItemStack.EMPTY;
        Container bottles = server ? new Live(opened, data.slots()) : new SimpleContainer(data.slots());
        int columns = columns(data.slots());
        for (int i = 0; i < data.slots(); i++) {
            addSlot(new Slot(bottles, i, GRID_X + i % columns * CELL_X, GRID_Y + i / columns * CELL_Y, Slot.Section.CONTAINER) {
                @Override public boolean mayPlace(ItemStack stack) { return PotionPouch.fits(stack); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        rescue = addDataSlot(value(server, () -> settings().rescue()));
        battle = addDataSlot(value(server, () -> settings().battle()));
        set0 = addDataSlot(value(server, () -> settings().sets().get(0)));
        set1 = addDataSlot(value(server, () -> settings().sets().get(1)));
        set2 = addDataSlot(value(server, () -> settings().sets().get(2)));
        threshold = addDataSlot(value(server, () -> settings().threshold()));
        battleOn = addDataSlot(value(server, () -> settings().battleOn() ? 1 : 0));
        selected = addDataSlot(value(server, () -> PotionPouch.selected(opened)));
    }

    static void init() {}

    public static int columns(int slots) { return slots == 4 ? 2 : 3; }

    private static DataSlot value(boolean server, IntSupplier getter) {
        if (!server) return DataSlot.standalone();
        return new DataSlot() {
            @Override public int get() { return getter.getAsInt(); }
            @Override public void set(int value) {}
        };
    }

    private PotionPouch.Settings settings() { return PotionPouch.settings(opened); }

    public int bottleSlots() { return data.slots(); }
    public int sets() { return data.sets(); }
    public boolean upgraded() { return data.upgraded(); }
    public int inventorySlot() { return data.inventorySlot(); }
    public int threshold() { return threshold.get(); }
    public boolean battleOn() { return battleOn.get() != 0; }
    public int selected() { return selected.get(); }

    /** The client view of the settings, from the synced values. */
    public PotionPouch.Settings clientSettings() {
        return new PotionPouch.Settings(rescue.get(), battle.get(), java.util.List.of(set0.get(), set1.get(), set2.get()),
            Math.max(PotionPouch.MIN_THRESHOLD, threshold.get()), battleOn());
    }

    private boolean isOpenPouchSlot(Slot slot) {
        return slot.container == inventory && slot.getContainerSlot() == data.inventorySlot();
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level().isClientSide()) return true;
        return player == inventory.player && player.isAlive() && inventory.getItem(data.inventorySlot()) == opened
            && PotionPouch.isPouch(opened) && PotionPouch.slots(opened) == data.slots();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!stillValid(player) || !PotionPouch.upgraded(opened)) return false;
        var settings = settings();
        if (id == THRESHOLD_LESS || id == THRESHOLD_MORE) {
            PotionPouch.setSettings(opened, settings.withThreshold(settings.threshold() + (id == THRESHOLD_MORE ? 2 : -2)));
            return true;
        }
        if (id == BATTLE_SWITCH) {
            PotionPouch.setSettings(opened, settings.withBattle(!settings.battleOn()));
            return true;
        }
        if (id < FIRST_TOGGLE) return false;
        int mode = (id - FIRST_TOGGLE) / 16, slot = (id - FIRST_TOGGLE) % 16;
        if (slot >= data.slots() || mode >= PotionPouch.FIRST_SET + PotionPouch.sets(opened)) return false;
        // Rescue only takes bottles that have a sure moment to be drunk.
        if (mode == PotionPouch.RESCUE && !settings.marked(mode, slot)
            && !PouchAutomation.canRescue(PotionPouch.bottle(opened, slot))) return false;
        PotionPouch.setSettings(opened, settings.toggle(mode, slot));
        return true;
    }

    @Override
    public void clicked(int index, int button, ContainerInput action, Player player) {
        if (index >= slots.size() || (index >= 0 && isOpenPouchSlot(getSlot(index)))) return;
        if (action == ContainerInput.SWAP && button == data.inventorySlot()) return;
        super.clicked(index, button, action, player);
    }

    @Override
    public boolean canDragTo(Slot slot) { return !isOpenPouchSlot(slot) && super.canDragTo(slot); }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !isOpenPouchSlot(slot) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (isOpenPouchSlot(slot) || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < data.slots()
            ? moveItemStackTo(stack, data.slots(), slots.size(), true)
            : PotionPouch.fits(stack) && moveItemStackTo(stack, 0, data.slots(), false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    /** A container that reads and writes the pouch's own contents, so drinking while it is open stays in step. */
    private static final class Live implements Container {
        private final ItemStack pouch;
        private final int size;

        Live(ItemStack pouch, int size) {
            this.pouch = pouch;
            this.size = size;
        }

        @Override public int getContainerSize() { return size; }
        @Override public boolean isEmpty() { return PotionPouch.contents(pouch).stream().allMatch(ItemStack::isEmpty); }
        @Override public ItemStack getItem(int slot) { return PotionPouch.contents(pouch).get(slot); }

        @Override
        public ItemStack removeItem(int slot, int count) {
            var items = PotionPouch.contents(pouch);
            var taken = items.get(slot).split(count);
            PotionPouch.store(pouch, items);
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            var items = PotionPouch.contents(pouch);
            var taken = items.get(slot);
            items.set(slot, ItemStack.EMPTY);
            PotionPouch.store(pouch, items);
            return taken;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            var items = PotionPouch.contents(pouch);
            items.set(slot, stack);
            PotionPouch.store(pouch, items);
        }

        @Override public int getMaxStackSize() { return 1; }
        @Override public void setChanged() {}
        @Override public boolean stillValid(Player player) { return true; }
        @Override public void clearContent() { PotionPouch.store(pouch, java.util.List.of()); }
    }
}
