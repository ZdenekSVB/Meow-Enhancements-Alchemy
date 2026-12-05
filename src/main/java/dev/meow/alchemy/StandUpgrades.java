package dev.meow.alchemy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

/**
 * Everything a plan adds to one brewing stand: the installed plans, the 9 storage slots,
 * the potion poured onto each of the 3 bottles (Mixing), the Alchemist's Notebook and the
 * Chain's target and batches. Kept as a data attachment on the vanilla block entity, so the
 * stand itself stays vanilla.
 */
public final class StandUpgrades extends SimpleContainer {
    public static final int STORAGE_SIZE = 9;
    public static final int FIRST_ADDITION = STORAGE_SIZE;
    public static final int NOTEBOOK = FIRST_ADDITION + 3;
    /** Copies of the bottles the stand brewed by hand: taking one out counts it in the notebook. Never dropped. */
    public static final int FIRST_BREWED = NOTEBOOK + 1;
    public static final int SIZE = FIRST_BREWED + 3;
    public static final int MAX_BATCHES = 9;

    public static final Codec<StandUpgrades> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.optionalFieldOf("plans", 0).forGetter(s -> s.plans),
        ItemContainerContents.CODEC.optionalFieldOf("items", ItemContainerContents.EMPTY)
            .forGetter(s -> ItemContainerContents.fromItems(s.getItems())),
        ItemStack.OPTIONAL_CODEC.optionalFieldOf("chain_target", ItemStack.EMPTY).forGetter(s -> s.target),
        Codec.INT.optionalFieldOf("chain_batches", 1).forGetter(s -> s.batches),
        Codec.INT.optionalFieldOf("chain_left", 0).forGetter(s -> s.left)
    ).apply(i, StandUpgrades::new));

    private static final AttachmentType<StandUpgrades> TYPE = AttachmentRegistry.create(
        MeowAlchemy.id("stand_upgrades"), builder -> builder.persistent(CODEC));

    private int plans;
    private ItemStack target = ItemStack.EMPTY;
    private int batches = 1;
    private int left;
    /** Not saved: what the Chain is doing right now and on which step. */
    public int status = AlchemyChain.IDLE;
    public int step;
    private AlchemyChain.Path path;
    private ItemStack pathTarget = ItemStack.EMPTY;
    private int pathPlans = -1;
    private BrewingStandBlockEntity owner;

    public StandUpgrades() { super(SIZE); }

    private StandUpgrades(int plans, ItemContainerContents items, ItemStack target, int batches, int left) {
        this();
        this.plans = plans;
        items.copyInto(getItems());
        this.target = target;
        this.batches = Math.clamp(batches, 1, MAX_BATCHES);
        this.left = Math.clamp(left, 0, MAX_BATCHES);
    }

    static void init() {}

    /** The stand's upgrades, created on first use. */
    public static StandUpgrades of(BrewingStandBlockEntity stand) {
        var upgrades = stand.getAttachedOrCreate(TYPE, StandUpgrades::new);
        upgrades.owner = stand;
        return upgrades;
    }

    /** The stand's upgrades, or null for a plain stand. Use in ticks so plain stands get no data. */
    public static StandUpgrades peek(BrewingStandBlockEntity stand) {
        var upgrades = stand.getAttached(TYPE);
        if (upgrades != null) upgrades.owner = stand;
        return upgrades;
    }

    public static boolean has(BrewingStandBlockEntity stand, StandPlan plan) {
        var upgrades = peek(stand);
        return upgrades != null && upgrades.has(plan);
    }

    public int plans() { return plans; }

    public boolean has(StandPlan plan) { return (plans & plan.bit()) != 0; }

    public void install(StandPlan plan) {
        plans |= plan.bit();
        setChanged();
    }

    public void uninstall(StandPlan plan) {
        plans &= ~plan.bit();
        if (plan == StandPlan.CHAIN || plan == StandPlan.STORAGE) stop(AlchemyChain.IDLE);
        setChanged();
    }

    public ItemStack addition(int bottle) { return getItem(FIRST_ADDITION + bottle); }

    public void setAddition(int bottle, ItemStack stack) { setItem(FIRST_ADDITION + bottle, stack); }

    public ItemStack notebook() { return getItem(NOTEBOOK); }

    public ItemStack brewed(int bottle) { return getItem(FIRST_BREWED + bottle); }

    public void setBrewed(int bottle, ItemStack stack) { setItem(FIRST_BREWED + bottle, stack); }

    // ---- Chain ----

    public ItemStack target() { return target; }

    public void setTarget(ItemStack potion) {
        target = potion.copyWithCount(1);
        setChanged();
    }

    public int batches() { return batches; }

    public void setBatches(int value) {
        batches = Math.clamp(value, 1, MAX_BATCHES);
        setChanged();
    }

    /** Batches still to brew; 0 when the Chain is not running. */
    public int left() { return left; }

    public boolean running() { return left > 0; }

    public void start() {
        left = batches;
        status = AlchemyChain.RUNNING;
        setChanged();
    }

    public void finishBatch() {
        left = Math.max(0, left - 1);
        if (left == 0) status = AlchemyChain.DONE;
        setChanged();
    }

    public void stop(int reason) {
        left = 0;
        status = reason;
        setChanged();
    }

    /** The route from a water bottle to the target, found once and kept until the target or the plans change. */
    public AlchemyChain.Path path(ServerLevel level) {
        if (target.isEmpty()) return null;
        if (pathPlans != plans || !ItemStack.isSameItemSameComponents(pathTarget, target)) {
            path = AlchemyChain.find(level, this, target);
            pathTarget = target.copy();
            pathPlans = plans;
        }
        return path;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (owner != null) owner.setChanged();
    }

    /** Drops plans, storage, poured potions and the notebook when the stand is broken. */
    public static void dropFrom(BrewingStandBlockEntity stand, Level level, BlockPos pos) {
        var upgrades = peek(stand);
        if (upgrades == null) return;
        stand.removeAttached(TYPE);
        for (int i = 0; i < 3; i++) upgrades.setBrewed(i, ItemStack.EMPTY);
        Containers.dropContents(level, pos, upgrades);
        for (var plan : StandPlan.values()) {
            if (upgrades.has(plan)) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(plan.item()));
        }
    }
}
