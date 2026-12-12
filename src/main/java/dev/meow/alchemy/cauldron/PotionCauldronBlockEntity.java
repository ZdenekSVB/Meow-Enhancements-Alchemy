package dev.meow.alchemy.cauldron;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Holds the potion of a potion cauldron and how long someone has bathed in the current level. */
public class PotionCauldronBlockEntity extends BlockEntity {
    private PotionContents contents = PotionContents.EMPTY;
    private int bathTicks;
    private long lastBathTick = -1;

    public PotionCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(PotionCauldron.BLOCK_ENTITY, pos, state);
    }

    public PotionContents contents() { return contents; }

    public void setContents(PotionContents contents) {
        this.contents = contents == null ? PotionContents.EMPTY : contents;
        bathTicks = 0;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    /** Counts a game tick with someone inside (once per tick, however many are inside); returns the total. */
    int countBathTick(long gameTime) {
        if (gameTime != lastBathTick) {
            lastBathTick = gameTime;
            bathTicks++;
            setChanged();
        }
        return bathTicks;
    }

    void resetBath() {
        bathTicks = 0;
        setChanged();
    }

    public int bathTicks() { return bathTicks; }

    /** The liquid colour, read by the client tint while the chunk is drawn. */
    @Override
    public Object getRenderData() {
        return contents.getColorOr(PotionCauldron.WATER_COLOR);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        contents = input.read("potion", PotionContents.CODEC).orElse(PotionContents.EMPTY);
        bathTicks = input.getIntOr("bath_ticks", 0);
        // On the client a new potion arrives here: redraw the liquid in its colour.
        if (level != null && level.isClientSide())
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("potion", PotionContents.CODEC, contents);
        output.putInt("bath_ticks", bathTicks);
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
