package dev.meow.alchemy.censer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bottles, fuel, settings and burning progress of a censer, and what it does each tick. */
public class CenserBlockEntity extends BaseContainerBlockEntity {
    public static final int SMOKING = 0, STOPPED = 1, NO_POTION = 2, NO_FUEL = 3;
    public static final int EMPTY_COLOR = 0x2A2430;

    private NonNullList<ItemStack> items = NonNullList.withSize(Censer.SLOTS, ItemStack.EMPTY);
    private int range = Censer.State.DEFAULT.range(), targets = Censer.State.DEFAULT.targets();
    private int fuel, bottle, splashIn, status = NO_POTION, shownColor = -1;

    final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> range;
                case 1 -> targets;
                case 2 -> fuel;
                case 3 -> bottle;
                default -> status;
            };
        }

        @Override public void set(int index, int value) {}

        @Override public int getCount() { return 5; }
    };

    public CenserBlockEntity(BlockPos pos, BlockState state) {
        super(Censer.BLOCK_ENTITY, pos, state);
    }

    public Censer.State state() { return new Censer.State(range, targets, fuel, bottle); }

    public int status() { return status; }

    public void setRange(int next) {
        next = Math.clamp(next, 0, Censer.RANGES.length - 1);
        // A bottle half burnt stays half burnt: a bigger range burns the rest faster.
        if (bottle > 0) bottle = Math.max(1, bottle * Censer.BOTTLE_TICKS[next] / Censer.BOTTLE_TICKS[range]);
        range = next;
        setChanged();
    }

    public void setTargets(int next) {
        targets = next == Censer.TARGETS_EVERYONE ? Censer.TARGETS_EVERYONE : Censer.TARGETS_BY_POTION;
        setChanged();
    }

    /** For tests: how much of the current fuel and bottle is left, in ticks. */
    public void setProgress(int fuel, int bottle) {
        this.fuel = Math.max(0, fuel);
        this.bottle = Math.max(0, bottle);
        setChanged();
    }

    /** The first slot holding a bottle that can burn, or -1. */
    public int currentSlot() {
        for (int slot = 0; slot < Censer.POTION_SLOTS; slot++) if (Censer.burns(items.get(slot))) return slot;
        return -1;
    }

    /** A bottle may join only bottles of the very same potion. */
    public boolean accepts(int slot, ItemStack stack) {
        if (slot == Censer.FUEL_SLOT) return Censer.isFuel(stack);
        if (slot < 0 || slot >= Censer.POTION_SLOTS || !Censer.burns(stack)) return false;
        for (int other = 0; other < Censer.POTION_SLOTS; other++) {
            var bottle = items.get(other);
            if (other != slot && Censer.burns(bottle) && !ItemStack.isSameItemSameComponents(bottle, stack)) return false;
        }
        return true;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return items.get(slot).isEmpty() && accepts(slot, stack);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CenserBlockEntity censer) {
        if (!(level instanceof ServerLevel server)) return;
        int slot = censer.currentSlot();
        censer.status = state.getValue(CenserBlock.POWERED) ? STOPPED : slot < 0 ? NO_POTION
            : censer.fuel == 0 && !Censer.isFuel(censer.items.get(Censer.FUEL_SLOT)) ? NO_FUEL : SMOKING;
        boolean lit = censer.status == SMOKING;
        if (lit != state.getValue(CenserBlock.LIT)) level.setBlock(pos, state.setValue(CenserBlock.LIT, lit), Block.UPDATE_CLIENTS);
        if (!lit) return;
        if (censer.fuel == 0) {
            censer.items.get(Censer.FUEL_SLOT).shrink(1);
            censer.fuel = Censer.fuelTicks();
        }
        if (censer.bottle == 0) censer.bottle = Censer.BOTTLE_TICKS[censer.range];
        var potion = censer.items.get(slot);
        censer.smoke(server, pos, potion, potion.get(DataComponents.POTION_CONTENTS));
        censer.fuel--;
        if (--censer.bottle == 0) {
            censer.items.set(slot, new ItemStack(Items.GLASS_BOTTLE));
            censer.sync();
        }
        censer.setChanged();
    }

    private void smoke(ServerLevel level, BlockPos pos, ItemStack potion, PotionContents contents) {
        long time = level.getGameTime();
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5, top = pos.getY() + 0.9;
        var particle = Censer.particle(contents);
        if (time % 4 == 0) level.sendParticles(ParticleTypes.SMOKE, x, top, z, 1, 0.08, 0.02, 0.08, 0.01);
        int radius = Censer.RANGES[range];
        if (potion.is(Items.SPLASH_POTION)) {
            if (splashIn > 0) {
                splashIn--;
                return;
            }
            splashIn = Censer.SPLASH_TICKS[range] - 1;
            var center = new Vec3(x, pos.getY() + 1, z);
            Censer.apply(level, contents, new AABB(center, center).inflate(radius), targets, entity -> {
                double distance = Math.sqrt(entity.distanceToSqr(center));
                return distance > radius ? 0 : 1 - 0.75 * distance / radius;
            });
            boolean instant = false;
            for (var effect : contents.getAllEffects()) instant |= effect.getEffect().value().isInstantaneous();
            level.levelEvent(instant ? 2007 : 2002, pos.above(), contents.getColor());
            level.sendParticles(particle, x, pos.getY() + 1.2, z, radius * radius * 3, radius / 2.5, 0.3, radius / 2.5, 0);
        } else if (potion.is(Items.LINGERING_POTION)) {
            if (time % 2 == 0) level.sendParticles(particle, x, pos.getY() + 0.6, z, Math.max(4, radius * radius), radius * 0.45, 0.05, radius * 0.45, 0);
            if (time % Censer.APPLY_TICKS == 0)
                Censer.apply(level, contents, new AABB(x - radius, pos.getY() - 0.5, z - radius, x + radius, pos.getY() + 2.5, z + radius), targets,
                    entity -> Math.hypot(entity.getX() - x, entity.getZ() - z) <= radius ? Censer.SMOKE_SCALE : 0);
        } else {
            int height = Censer.COLUMN_HEIGHTS[range];
            if (time % 3 == 0) level.sendParticles(particle, x, top + height / 2.0, z, height * 2, 0.15, height / 4.0, 0.15, 0);
            if (time % Censer.APPLY_TICKS == 0)
                Censer.apply(level, contents, new AABB(pos.getX(), pos.getY() + 0.8, pos.getZ(), pos.getX() + 1, pos.getY() + 1 + height, pos.getZ() + 1),
                    targets, entity -> Censer.SMOKE_SCALE);
        }
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        super.setItem(slot, stack);
        sync();
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        var taken = super.removeItem(slot, count);
        sync();
        return taken;
    }

    /** Sends the colour of the burning potion to the client when it changes. */
    private void sync() {
        int color = color();
        if (level == null || level.isClientSide() || color == shownColor) return;
        shownColor = color;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    private int color() {
        int slot = currentSlot();
        if (slot < 0) return EMPTY_COLOR;
        var contents = items.get(slot).get(DataComponents.POTION_CONTENTS);
        return contents == null ? EMPTY_COLOR : contents.getColor() & 0xFFFFFF;
    }

    /** The colour of the urn's top, read by the client tint. */
    @Override
    public Object getRenderData() {
        return color();
    }

    /** Broken, it keeps its bottles and fuel (the loot copies them) and they go with it into the off hand. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {}

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.meow_alchemy.censer");
    }

    @Override
    protected NonNullList<ItemStack> getItems() { return items; }

    @Override
    protected void setItems(NonNullList<ItemStack> items) { this.items = items; }

    @Override
    public int getContainerSize() { return Censer.SLOTS; }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new CenserMenu(id, inventory, this, data);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        var state = components.getOrDefault(Censer.STATE, Censer.State.DEFAULT);
        range = state.range();
        targets = state.targets();
        fuel = state.fuel();
        bottle = state.bottle();
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(Censer.STATE, state());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(Censer.SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        var state = input.read("censer", Censer.State.CODEC).orElse(Censer.State.DEFAULT);
        range = state.range();
        targets = state.targets();
        fuel = state.fuel();
        bottle = state.bottle();
        if (level != null && level.isClientSide())
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        output.store("censer", Censer.State.CODEC, state());
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }
}
