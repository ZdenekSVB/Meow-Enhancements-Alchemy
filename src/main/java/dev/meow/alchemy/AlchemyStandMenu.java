package dev.meow.alchemy;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.PotionIngredient;
import net.minecraft.world.item.crafting.RecipePropertySet;

/**
 * The vanilla brewing stand menu plus plan badges, the Storage panel, poured potions and the
 * Chain panel. Slot indexes 0–40 stay exactly vanilla.
 */
public class AlchemyStandMenu extends BrewingStandMenu {
    public static final MenuType<AlchemyStandMenu> TYPE = Registry.register(BuiltInRegistries.MENU,
        MeowAlchemy.id("brewing_stand"), new MenuType<>(AlchemyStandMenu::new, FeatureFlags.VANILLA_SET));

    public static final int INGREDIENT = 3;
    public static final int FIRST_INVENTORY = 5;
    public static final int INVENTORY_END = 41;
    public static final int FIRST_STORAGE = 41;
    public static final int FIRST_ADDITION = FIRST_STORAGE + StandUpgrades.STORAGE_SIZE;
    public static final int NOTEBOOK = FIRST_ADDITION + 3;
    /** Hidden slots that carry the Chain's steps (0–5) and target (6) to the client. */
    public static final int FIRST_STEP = NOTEBOOK + 1;
    public static final int STEP_COUNT = AlchemyChain.MAX_STEPS;
    public static final int TARGET = FIRST_STEP + STEP_COUNT;
    public static final int SLOT_END = TARGET + 1;

    /** Menu buttons: 0–4 plan badges, then the Chain controls, then one per notebook entry. */
    public static final int BATCH_LESS = 5, BATCH_MORE = 6, START_STOP = 7, FIRST_ENTRY = 20;

    /** Client panels on the right. */
    public static final int PANEL_NONE = 0, PANEL_STORAGE = 1, PANEL_CHAIN = 2;
    /** Where the panels' slots sit, relative to the stand window. */
    public static final int STORAGE_X = 205, STORAGE_Y = 22;
    public static final int NOTEBOOK_X = 269, NOTEBOOK_Y = 8;
    private static final int[][] BOTTLES = {{56, 51}, {79, 58}, {102, 51}};
    private static final Identifier EMPTY_POTION = Identifier.withDefaultNamespace("container/slot/potion");

    private final Container stand;
    private final Container upgrades;
    private final StandUpgrades serverUpgrades;
    private final SimpleContainer chain = new SimpleContainer(STEP_COUNT + 1);
    private final DataSlot plans, batches, left, status, step;
    private final boolean client;
    private final ServerLevel level;
    /** Client only: which panel is open. */
    public int panel = PANEL_NONE;

    public AlchemyStandMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(5), new SimpleContainerData(4),
            new SimpleContainer(StandUpgrades.SIZE), null);
    }

    public AlchemyStandMenu(int containerId, Inventory inventory, Container stand, ContainerData data, StandUpgrades upgrades) {
        this(containerId, inventory, stand, data, upgrades, upgrades);
    }

    private AlchemyStandMenu(int containerId, Inventory inventory, Container stand, ContainerData data,
                             Container upgrades, StandUpgrades serverUpgrades) {
        super(containerId, inventory, stand, data);
        this.stand = stand;
        this.upgrades = upgrades;
        this.serverUpgrades = serverUpgrades;
        this.client = inventory.player.level().isClientSide();
        this.level = inventory.player.level() instanceof ServerLevel server ? server : null;
        var recipes = inventory.player.level().recipeAccess();
        var reagents = recipes.propertySet(RecipePropertySet.BREWING_REAGENTS);
        for (int i = 0; i < 3; i++) {
            int bottle = i;
            Slot slot = new Slot(stand, i, BOTTLES[i][0], BOTTLES[i][1]) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return PotionIngredient.isPotionInput(stack, recipes) || dev.meow.alchemy.flask.AlchemyFlask.isFlask(stack);
                }
                @Override public int getMaxStackSize() { return 1; }
                @Override public Identifier getNoItemIcon() { return EMPTY_POTION; }
                @Override public void onTake(Player player, ItemStack taken) {
                    var contents = taken.get(DataComponents.POTION_CONTENTS);
                    if (contents != null && player instanceof ServerPlayer serverPlayer) CriteriaTriggers.BREWED_POTION.trigger(serverPlayer, contents);
                    countBrewed(bottle, taken);
                    super.onTake(player, taken);
                }
            };
            replace(i, slot);
        }
        replace(INGREDIENT, new Slot(stand, INGREDIENT, 79, 17) {
            @Override public boolean mayPlace(ItemStack stack) {
                return reagents.test(stack) || stack.is(Items.SLIME_BALL) && has(StandPlan.MIX);
            }
        });
        for (int i = 0; i < StandUpgrades.STORAGE_SIZE; i++) {
            addSlot(new Slot(upgrades, i, STORAGE_X + i % 3 * 18, STORAGE_Y + i / 3 * 18) {
                @Override public boolean isActive() { return has(StandPlan.STORAGE) && (!client || panel == PANEL_STORAGE); }
                @Override public boolean mayPlace(ItemStack stack) { return has(StandPlan.STORAGE); }
            });
        }
        for (int i = 0; i < 3; i++) addSlot(hidden(upgrades, StandUpgrades.FIRST_ADDITION + i, BOTTLES[i][0], BOTTLES[i][1]));
        addSlot(new Slot(upgrades, StandUpgrades.NOTEBOOK, NOTEBOOK_X, NOTEBOOK_Y) {
            @Override public boolean isActive() { return has(StandPlan.CHAIN) && (!client || panel == PANEL_CHAIN); }
            @Override public boolean mayPlace(ItemStack stack) { return has(StandPlan.CHAIN) && stack.is(AlchemyNotebook.ITEM); }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int i = 0; i <= STEP_COUNT; i++) addSlot(hidden(chain, i, 0, 0));

        plans = addDataSlot(serverUpgrades == null ? DataSlot.standalone() : value(serverUpgrades::plans));
        batches = addDataSlot(serverUpgrades == null ? DataSlot.standalone() : value(serverUpgrades::batches));
        left = addDataSlot(serverUpgrades == null ? DataSlot.standalone() : value(serverUpgrades::left));
        status = addDataSlot(serverUpgrades == null ? DataSlot.standalone() : value(() -> serverUpgrades.status));
        step = addDataSlot(serverUpgrades == null ? DataSlot.standalone() : value(() -> serverUpgrades.step));
        refreshChain();
    }

    private void replace(int index, Slot slot) {
        slot.index = index;
        slots.set(index, slot);
    }

    private static Slot hidden(Container container, int index, int x, int y) {
        return new Slot(container, index, x, y) {
            @Override public boolean isActive() { return false; }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        };
    }

    private static DataSlot value(java.util.function.IntSupplier getter) {
        return new DataSlot() {
            @Override public int get() { return getter.getAsInt(); }
            @Override public void set(int value) {}
        };
    }

    static void init() {}

    @Override
    public MenuType<?> getType() { return TYPE; }

    public boolean has(StandPlan plan) { return (plans.get() & plan.bit()) != 0; }

    /** The potion poured onto a bottle, shown in the bottle's corner. */
    public ItemStack addition(int bottle) { return upgrades.getItem(StandUpgrades.FIRST_ADDITION + bottle); }

    public ItemStack notebook() { return upgrades.getItem(StandUpgrades.NOTEBOOK); }

    public ItemStack chainTarget() { return chain.getItem(STEP_COUNT); }

    /** The Chain's ingredients from water to the target; empty stacks past the end. */
    public ItemStack chainStep(int index) { return chain.getItem(index); }

    public int batches() { return batches.get(); }

    public int batchesLeft() { return left.get(); }

    public int chainStatus() { return status.get(); }

    public int chainStepIndex() { return step.get(); }

    public ItemStack storageItem(int index) { return upgrades.getItem(index); }

    /** Server: copies the Chain's target and route into the hidden slots the client reads. */
    private void refreshChain() {
        if (serverUpgrades == null || level == null) return;
        var path = serverUpgrades.path(level);
        for (int i = 0; i < STEP_COUNT; i++) {
            chain.setItem(i, path != null && i < path.ingredients().size() ? new ItemStack(path.ingredients().get(i)) : ItemStack.EMPTY);
        }
        chain.setItem(STEP_COUNT, serverUpgrades.target().copy());
    }

    @Override
    public void broadcastChanges() {
        refreshChain();
        super.broadcastChanges();
    }

    private void countBrewed(int bottle, ItemStack taken) {
        if (serverUpgrades == null || !serverUpgrades.has(StandPlan.CHAIN)) return;
        var brewed = serverUpgrades.brewed(bottle);
        if (brewed.isEmpty() || !ItemStack.isSameItemSameComponents(brewed, taken)) return;
        serverUpgrades.setBrewed(bottle, ItemStack.EMPTY);
        var notebook = serverUpgrades.notebook();
        if (notebook.is(AlchemyNotebook.ITEM)) AlchemyNotebook.record(notebook, taken);
        serverUpgrades.setChanged();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (serverUpgrades == null) return false;
        if (id >= 0 && id < StandPlan.values().length) return clickBadge(player, StandPlan.values()[id]);
        if (!serverUpgrades.has(StandPlan.CHAIN)) return false;
        switch (id) {
            case BATCH_LESS -> serverUpgrades.setBatches(serverUpgrades.batches() - 1);
            case BATCH_MORE -> serverUpgrades.setBatches(serverUpgrades.batches() + 1);
            case START_STOP -> {
                if (serverUpgrades.running()) serverUpgrades.stop(AlchemyChain.IDLE);
                else if (!serverUpgrades.has(StandPlan.STORAGE)) serverUpgrades.status = AlchemyChain.NO_STORAGE;
                else if (serverUpgrades.target().isEmpty()) return false;
                else serverUpgrades.start();
            }
            default -> {
                int entry = id - FIRST_ENTRY;
                var entries = AlchemyNotebook.log(serverUpgrades.notebook()).entries();
                if (entry < 0 || entry >= entries.size() || serverUpgrades.running() || !entries.get(entry).recorded()) return false;
                serverUpgrades.setTarget(entries.get(entry).stack());
                serverUpgrades.status = AlchemyChain.IDLE;
            }
        }
        return true;
    }

    /** Badge clicks: a plan on the cursor goes in, an empty hand takes an installed plan out. */
    private boolean clickBadge(Player player, StandPlan plan) {
        var carried = getCarried();
        if (!serverUpgrades.has(plan)) {
            if (!carried.is(plan.item())) return false;
            carried.shrink(1);
            serverUpgrades.install(plan);
            return true;
        }
        if (!carried.isEmpty()) return false;
        serverUpgrades.uninstall(plan);
        setCarried(new ItemStack(plan.item()));
        switch (plan) {
            case STORAGE -> { for (int i = 0; i < StandUpgrades.STORAGE_SIZE; i++) giveBack(player, serverUpgrades.removeItemNoUpdate(i)); }
            case MIX -> { for (int i = 0; i < 3; i++) giveBack(player, serverUpgrades.removeItemNoUpdate(StandUpgrades.FIRST_ADDITION + i)); }
            case CHAIN -> giveBack(player, serverUpgrades.removeItemNoUpdate(StandUpgrades.NOTEBOOK));
            default -> {}
        }
        serverUpgrades.setChanged();
        return true;
    }

    /** With Mixing and a slime ball ready, clicking a potion onto a bottle pours one onto it. */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < 3 && input == ContainerInput.PICKUP && canPour(slotIndex)) {
            upgrades.setItem(StandUpgrades.FIRST_ADDITION + slotIndex, getCarried().split(1));
            upgrades.setChanged();
            return;
        }
        super.clicked(slotIndex, button, input, player);
        if (serverUpgrades == null) return;
        for (int i = 0; i < 3; i++) {
            if (stand.getItem(i).isEmpty() && !serverUpgrades.addition(i).isEmpty()) {
                giveBack(player, serverUpgrades.addition(i));
                serverUpgrades.setAddition(i, ItemStack.EMPTY);
            }
        }
    }

    public boolean canPour(int bottle) {
        return has(StandPlan.MIX) && stand.getItem(INGREDIENT).is(Items.SLIME_BALL)
            && AlchemyBrewing.isMixable(getCarried()) && AlchemyBrewing.isMixable(stand.getItem(bottle))
            && addition(bottle).isEmpty();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex >= FIRST_STORAGE && slotIndex < FIRST_ADDITION || slotIndex == NOTEBOOK)
            return moveTo(slotIndex, FIRST_INVENTORY, INVENTORY_END, true);
        if (slotIndex >= FIRST_INVENTORY && slotIndex < INVENTORY_END) {
            var stack = slots.get(slotIndex).getItem();
            if (stack.is(Items.SLIME_BALL) && has(StandPlan.MIX)) return moveTo(slotIndex, INGREDIENT, INGREDIENT + 1, false);
            if (stack.is(AlchemyNotebook.ITEM) && has(StandPlan.CHAIN)) return moveTo(slotIndex, NOTEBOOK, NOTEBOOK + 1, false);
        }
        return super.quickMoveStack(player, slotIndex);
    }

    private ItemStack moveTo(int slotIndex, int from, int to, boolean backwards) {
        var slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var moved = stack.copy();
        if (!moveItemStackTo(stack, from, to, backwards)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return moved;
    }

    private static void giveBack(Player player, ItemStack stack) {
        if (!stack.isEmpty()) player.getInventory().placeItemBackInInventory(stack, Prediction.PREDICTED);
    }
}
