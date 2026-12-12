package dev.meow.alchemy.cauldron;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The contents of a great kettle, kept by its north-west quarter: the liquid, its doses and a brew in progress. */
public class GreatKettleBlockEntity extends BlockEntity {
    private ItemStack liquid = ItemStack.EMPTY;
    private int doses;
    private ItemStack ingredient = ItemStack.EMPTY;
    private int brewLeft;

    public GreatKettleBlockEntity(BlockPos pos, BlockState state) {
        super(GreatKettle.BLOCK_ENTITY, pos, state);
    }

    public ItemStack liquid() { return liquid; }

    public int doses() { return doses; }

    public boolean brewing() { return !ingredient.isEmpty(); }

    public int brewLeft() { return brewLeft; }

    /** Sets the liquid and doses; 0 doses empties the kettle. Updates the level shown by all four quarters. */
    public void set(ItemStack liquid, int doses) {
        this.doses = Math.max(0, Math.min(doses, GreatKettle.MAX_DOSES));
        this.liquid = this.doses == 0 ? ItemStack.EMPTY : liquid.copyWithCount(1);
        updateParts();
        sync();
    }

    void startBrew(ItemStack ingredient) {
        this.ingredient = ingredient;
        int ticks = GreatKettle.brewTicks(level, worldPosition);
        brewLeft = ticks > 0 ? ticks : GreatKettle.BREW_TICKS;
        updateParts();
        sync();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GreatKettleBlockEntity kettle) {
        if (level.getGameTime() % 20 == 0) GreatKettle.ensureFire(level, pos);
        if (!kettle.brewing() || !(level instanceof ServerLevel server)) return;
        int full = GreatKettle.brewTicks(level, pos);
        boolean heated = full > 0;
        if (heated) {
            // A fire relit after the brew started never makes it wait longer than a full brew there.
            kettle.brewLeft = Math.min(kettle.brewLeft - 1, full);
            kettle.setChanged();
        }
        if (heated != state.getValue(GreatKettleBlock.BREWING)) kettle.updateParts(heated);
        if (kettle.brewLeft > 0) return;
        var result = GreatKettle.brewResult(server, kettle.liquid, kettle.ingredient);
        if (result == null) Containers.dropItemStack(level, pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1, kettle.ingredient);
        else kettle.liquid = result.copyWithCount(1);
        kettle.ingredient = ItemStack.EMPTY;
        kettle.brewLeft = 0;
        kettle.updateParts();
        kettle.sync();
        level.playSound(null, pos.offset(1, 0, 1), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    private void updateParts() {
        updateParts(brewing() && level != null && GreatKettle.brewTicks(level, worldPosition) > 0);
    }

    private void updateParts(boolean bubbling) {
        if (level == null || level.isClientSide()) return;
        int fill = GreatKettle.fillLevel(doses);
        for (var part : GreatKettle.Part.values()) {
            var at = worldPosition.offset(part.dx, 0, part.dz);
            var state = level.getBlockState(at);
            if (!state.is(GreatKettle.BLOCK)) continue;
            var next = state.setValue(GreatKettleBlock.LEVEL, fill).setValue(GreatKettleBlock.BREWING, bubbling);
            if (next != state) level.setBlock(at, next, Block.UPDATE_CLIENTS);
        }
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    /** The liquid colour for the client tint of all four quarters. */
    @Override
    public Object getRenderData() {
        var contents = liquid.get(DataComponents.POTION_CONTENTS);
        return contents == null ? PotionCauldron.WATER_COLOR : contents.getColorOr(PotionCauldron.WATER_COLOR);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        liquid = input.read("liquid", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        doses = input.getIntOr("doses", 0);
        ingredient = input.read("ingredient", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        brewLeft = input.getIntOr("brew_left", 0);
        // On the client: redraw all four quarters in the colour of what arrived.
        if (level != null && level.isClientSide())
            for (var part : GreatKettle.Part.values()) {
                var at = worldPosition.offset(part.dx, 0, part.dz);
                level.sendBlockUpdated(at, level.getBlockState(at), level.getBlockState(at), Block.UPDATE_ALL);
            }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("liquid", ItemStack.OPTIONAL_CODEC, liquid);
        output.putInt("doses", doses);
        output.store("ingredient", ItemStack.OPTIONAL_CODEC, ingredient);
        output.putInt("brew_left", brewLeft);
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
