package dev.meow.alchemy.cauldron;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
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
    /** Ticks the brew takes in all, and the colour of what it will make: the bubbles show it ("Info I-B"). */
    private int brewTotal, resultColor = PotionCauldron.WATER_COLOR;
    /** Game time the last brew ended; ingredients waiting in the kettle get a moment to start the next one ("Info N-C"). */
    private long idleSince = Long.MIN_VALUE / 2;
    /** P2-C (Farmer's Delight): ingredients of a meal gathered on the water, and when the last of them came in. */
    private final java.util.List<ItemStack> gathered = new java.util.ArrayList<>();
    private long lastGathered;
    /** The one meal the gathered ingredients can still become (empty while it could be several), for the look info. */
    private ItemStack target = ItemStack.EMPTY;
    /** The brew is a meal (the ingredient is the meal itself); the meal is taken out with the container; experience of one serving. */
    private boolean cooking;
    private ItemStack container = ItemStack.EMPTY;
    private float experience;

    public GreatKettleBlockEntity(BlockPos pos, BlockState state) {
        super(GreatKettle.BLOCK_ENTITY, pos, state);
    }

    public ItemStack liquid() { return liquid; }

    public int doses() { return doses; }

    public boolean brewing() { return !ingredient.isEmpty(); }

    public int brewLeft() { return brewLeft; }

    /** How far the brew has got, 0 at the start and 1 when done. */
    public float progress() { return brewing() && brewTotal > 0 ? Math.clamp(1 - (float) brewLeft / brewTotal, 0F, 1F) : 0F; }

    public ItemStack ingredient() { return ingredient; }

    public int resultColor() { return resultColor; }

    /** The ingredients of a meal gathered so far (P2-C). */
    public java.util.List<ItemStack> gathered() { return gathered; }

    public ItemStack target() { return target; }

    /** The brew in progress is a meal. */
    public boolean cooking() { return cooking && brewing(); }

    /** The kettle holds a cooked meal, taken out with this container; empty when it holds a potion or water. */
    public ItemStack container() { return doses > 0 && !brewing() ? container : ItemStack.EMPTY; }

    long lastGathered() { return lastGathered; }

    void gather(ItemStack stack) {
        var merged = dev.meow.alchemy.compat.KettleCooking.with(gathered, stack);
        gathered.clear();
        gathered.addAll(merged);
        lastGathered = level == null ? 0 : level.getGameTime();
        sync();
    }

    /** Takes all gathered ingredients out of the kettle. */
    java.util.List<ItemStack> takeGathered() {
        var taken = new java.util.ArrayList<>(gathered);
        gathered.clear();
        target = ItemStack.EMPTY;
        sync();
        return taken;
    }

    void setTarget(ItemStack target) {
        if (ItemStack.isSameItemSameComponents(target, this.target)) return;
        this.target = target.copyWithCount(1);
        sync();
    }

    /** The gathered ingredients make the meal: the cooking starts like a brew, with the meal floating on the surface. */
    void startCooking(dev.meow.alchemy.compat.KettleCooking.Meal meal) {
        gathered.clear();
        target = ItemStack.EMPTY;
        cooking = true;
        container = meal.container().copyWithCount(1);
        experience = meal.experience();
        startBrew(meal.result().copyWithCount(1), ItemStack.EMPTY);
        resultColor = dev.meow.alchemy.compat.KettleCooking.color(meal.result().getItem());
        sync();
    }

    /** The kettle has been without a brew for this many ticks (a large number when it never brewed since it was loaded). */
    public long idleTicks() { return brewing() || level == null ? 0 : level.getGameTime() - idleSince; }

    /** Sets the liquid and doses; 0 doses empties the kettle. Updates the level shown by all four quarters. */
    public void set(ItemStack liquid, int doses) {
        this.doses = Math.max(0, Math.min(doses, GreatKettle.MAX_DOSES));
        this.liquid = this.doses == 0 ? ItemStack.EMPTY : liquid.copyWithCount(1);
        if (this.doses == 0) container = ItemStack.EMPTY;
        updateParts();
        sync();
    }

    void startBrew(ItemStack ingredient, ItemStack result) {
        this.ingredient = ingredient;
        int ticks = GreatKettle.brewTicks(level, worldPosition);
        brewLeft = ticks > 0 ? ticks : 20 * dev.meow.alchemy.AlchemyConfig.gameplay().kettleBrewSeconds;
        brewTotal = brewLeft;
        var contents = result.get(DataComponents.POTION_CONTENTS);
        resultColor = contents == null ? PotionCauldron.WATER_COLOR : contents.getColorOr(PotionCauldron.WATER_COLOR);
        updateParts();
        sync();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GreatKettleBlockEntity kettle) {
        if (level.getGameTime() % 20 == 0) GreatKettle.ensureFire(level, pos);
        if (!kettle.brewing() && !kettle.gathered.isEmpty() && level.getGameTime() % 5 == 0 && level instanceof ServerLevel server)
            GreatKettle.settle(server, kettle);
        if (!kettle.brewing() || !(level instanceof ServerLevel server)) return;
        int full = GreatKettle.brewTicks(level, pos);
        boolean heated = full > 0;
        if (heated) {
            // A fire relit after the brew started never makes it wait longer than a full brew there.
            kettle.brewLeft = Math.min(kettle.brewLeft - 1, full);
            kettle.setChanged();
            // The ingredient on the surface shrinks as the brew goes on: the clients hear how far it is once a second.
            if (kettle.brewLeft > 0 && kettle.brewLeft % 20 == 0) kettle.sync();
        }
        if (heated != state.getValue(GreatKettleBlock.BREWING)) kettle.updateParts(heated);
        if (kettle.brewLeft > 0) return;
        if (kettle.cooking) {
            // P2-C: the water has become the meal, one serving for every dose; the cook's experience floats up.
            kettle.liquid = kettle.ingredient.copyWithCount(1);
            kettle.cooking = false;
            int xp = Math.round(kettle.experience * kettle.doses);
            if (xp > 0) net.minecraft.world.entity.ExperienceOrb.award(server, net.minecraft.world.phys.Vec3.atCenterOf(pos.offset(1, 1, 1)), xp);
        } else {
            var result = GreatKettle.brewResult(server, kettle.liquid, kettle.ingredient);
            if (result == null) Containers.dropItemStack(level, pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1, kettle.ingredient);
            else kettle.liquid = result.copyWithCount(1);
        }
        kettle.ingredient = ItemStack.EMPTY;
        kettle.brewLeft = 0;
        kettle.idleSince = level.getGameTime();
        kettle.updateParts();
        kettle.sync();
        level.playSound(null, pos.offset(1, 0, 1), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 0.8F);
        // Done: sparkles rise from the surface.
        double surface = pos.getY() + (2 * GreatKettle.fillLevel(kettle.doses) - 4) / 16.0 + 0.1;
        server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 1, surface, pos.getZ() + 1, 14, 0.4, 0.05, 0.4, 0.03);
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
        if (!container().isEmpty()) return dev.meow.alchemy.compat.KettleCooking.color(liquid.getItem());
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
        brewTotal = input.getIntOr("brew_total", brewLeft);
        resultColor = input.getIntOr("result_color", PotionCauldron.WATER_COLOR);
        gathered.clear();
        input.read("gathered", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> list.stream().filter(s -> !s.isEmpty()).forEach(gathered::add));
        lastGathered = input.getLongOr("last_gathered", 0L);
        target = input.read("target", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        cooking = input.getBooleanOr("cooking", false);
        container = input.read("container", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        experience = input.getFloatOr("experience", 0F);
        // On the client: redraw all four quarters when the colour of what arrived is another (not on every progress update).
        int color = (int) getRenderData();
        if (color != shownColor) {
            shownColor = color;
            if (level != null && level.isClientSide()) redraw();
        }
    }

    /** The liquid colour the client last drew the quarters in. */
    private int shownColor = Integer.MIN_VALUE;

    private void redraw() {
        if (level != null)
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
        output.putInt("brew_total", brewTotal);
        output.putInt("result_color", resultColor);
        if (!gathered.isEmpty()) output.store("gathered", ItemStack.OPTIONAL_CODEC.listOf(), java.util.List.copyOf(gathered));
        output.putLong("last_gathered", lastGathered);
        output.store("target", ItemStack.OPTIONAL_CODEC, target);
        output.putBoolean("cooking", cooking);
        output.store("container", ItemStack.OPTIONAL_CODEC, container);
        output.putFloat("experience", experience);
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
