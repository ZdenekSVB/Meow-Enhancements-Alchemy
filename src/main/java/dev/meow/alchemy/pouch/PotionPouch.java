package dev.meow.alchemy.pouch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.flask.AlchemyFlask;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

/**
 * The potion pouch: a leather bag that keeps drinkable potions together. Leather holds 4, iron 6,
 * gold 9. The Self-Drinking plan unlocks rescue drinking, battle drinking and key sets.
 */
public final class PotionPouch {
    public static final int MAX_SETS = 3;
    /** Settings marks: 0 rescue, 1 battle, 2.. the key sets. */
    public static final int RESCUE = 0, BATTLE = 1, FIRST_SET = 2;
    public static final int DEFAULT_THRESHOLD = 8, MIN_THRESHOLD = 2, MAX_THRESHOLD = 18;

    /** Which slots belong to which mode, the health (in half hearts) that starts rescue drinking, and the battle switch. */
    public record Settings(int rescue, int battle, List<Integer> sets, int threshold, boolean battleOn) {
        public static final Settings DEFAULT = new Settings(0, 0, List.of(0, 0, 0), DEFAULT_THRESHOLD, false);
        public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("rescue", 0).forGetter(Settings::rescue),
            Codec.INT.optionalFieldOf("battle", 0).forGetter(Settings::battle),
            Codec.INT.listOf().optionalFieldOf("sets", List.of(0, 0, 0)).forGetter(Settings::sets),
            Codec.intRange(MIN_THRESHOLD, MAX_THRESHOLD).optionalFieldOf("threshold", DEFAULT_THRESHOLD).forGetter(Settings::threshold),
            Codec.BOOL.optionalFieldOf("battle_on", false).forGetter(Settings::battleOn)
        ).apply(i, Settings::new));
        public static final StreamCodec<ByteBuf, Settings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Settings::rescue,
            ByteBufCodecs.VAR_INT, Settings::battle,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Settings::sets,
            ByteBufCodecs.VAR_INT, Settings::threshold,
            ByteBufCodecs.BOOL, Settings::battleOn,
            Settings::new);

        public Settings {
            var padded = new ArrayList<>(sets);
            while (padded.size() < MAX_SETS) padded.add(0);
            sets = List.copyOf(padded.subList(0, MAX_SETS));
        }

        /** The slot mask of a mode. */
        public int mask(int mode) {
            return switch (mode) {
                case RESCUE -> rescue;
                case BATTLE -> battle;
                default -> sets.get(mode - FIRST_SET);
            };
        }

        public boolean marked(int mode, int slot) { return (mask(mode) & (1 << slot)) != 0; }

        public Settings toggle(int mode, int slot) {
            int mask = mask(mode) ^ (1 << slot);
            return switch (mode) {
                case RESCUE -> new Settings(mask, battle, sets, threshold, battleOn);
                case BATTLE -> new Settings(rescue, mask, sets, threshold, battleOn);
                default -> {
                    var list = new ArrayList<>(sets);
                    list.set(mode - FIRST_SET, mask);
                    yield new Settings(rescue, battle, list, threshold, battleOn);
                }
            };
        }

        public Settings withThreshold(int value) {
            return new Settings(rescue, battle, sets, Math.clamp(value, MIN_THRESHOLD, MAX_THRESHOLD), battleOn);
        }

        public Settings withBattle(boolean on) { return new Settings(rescue, battle, sets, threshold, on); }
    }

    public static final DataComponentType<Integer> SELECTED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        MeowAlchemy.id("pouch_selected"), DataComponentType.<Integer>builder()
            .persistent(Codec.intRange(0, 8)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** Present on a pouch that has the Self-Drinking upgrade. */
    public static final DataComponentType<Unit> UPGRADE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        MeowAlchemy.id("self_drinking"), DataComponentType.<Unit>builder()
            .persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)).build());
    public static final DataComponentType<Settings> SETTINGS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        MeowAlchemy.id("pouch_settings"), DataComponentType.<Settings>builder()
            .persistent(Settings.CODEC).networkSynchronized(Settings.STREAM_CODEC).build());

    public static final PouchItem LEATHER = pouch("leather_potion_pouch", 4, 1);
    public static final PouchItem IRON = pouch("iron_potion_pouch", 6, 2);
    public static final PouchItem GOLD = pouch("gold_potion_pouch", 9, 3);
    public static final Item PLAN = Registry.register(BuiltInRegistries.ITEM, MeowAlchemy.id("self_drinking_plan"),
        new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, MeowAlchemy.id("self_drinking_plan"))).stacksTo(16)));

    private PotionPouch() {}

    private static PouchItem pouch(String name, int slots, int sets) {
        var id = MeowAlchemy.id(name);
        return Registry.register(BuiltInRegistries.ITEM, id, new PouchItem(new Item.Properties()
            .setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1)
            .component(DataComponents.CONTAINER, ItemContainerContents.EMPTY), slots, sets));
    }

    public static void init() {
        PouchMenu.init();
        PouchNetworking.init();
        PouchAutomation.init();
    }

    public static boolean isPouch(ItemStack stack) { return stack.getItem() instanceof PouchItem; }

    public static int slots(ItemStack pouch) { return pouch.getItem() instanceof PouchItem item ? item.slots() : 0; }

    public static int sets(ItemStack pouch) { return pouch.getItem() instanceof PouchItem item ? item.sets() : 0; }

    public static boolean upgraded(ItemStack pouch) { return pouch.has(UPGRADE); }

    public static Settings settings(ItemStack pouch) { return pouch.getOrDefault(SETTINGS, Settings.DEFAULT); }

    public static void setSettings(ItemStack pouch, Settings settings) { pouch.set(SETTINGS, settings); }

    /** Only potions you drink go in (later also the multi-sip flask). */
    public static boolean fits(ItemStack stack) {
        return stack.is(Items.POTION) && stack.has(DataComponents.POTION_CONTENTS) || AlchemyFlask.doses(stack) > 0;
    }

    public static NonNullList<ItemStack> contents(ItemStack pouch) {
        var items = NonNullList.withSize(slots(pouch), ItemStack.EMPTY);
        pouch.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        return items;
    }

    public static void store(ItemStack pouch, List<ItemStack> items) {
        pouch.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
    }

    public static ItemStack bottle(ItemStack pouch, int slot) {
        var items = contents(pouch);
        return slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
    }

    public static int selected(ItemStack pouch) {
        return Math.clamp(pouch.getOrDefault(SELECTED, 0), 0, Math.max(0, slots(pouch) - 1));
    }

    public static boolean hasRoom(ItemStack pouch) {
        return contents(pouch).stream().anyMatch(ItemStack::isEmpty);
    }

    /** Puts one bottle in the first free slot; false when it does not fit or the pouch is full. */
    public static boolean insert(ItemStack pouch, ItemStack bottle) {
        if (!fits(bottle)) return false;
        var items = contents(pouch);
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).isEmpty()) continue;
            items.set(i, bottle.copyWithCount(1));
            store(pouch, items);
            if (contents(pouch).stream().filter(s -> !s.isEmpty()).count() == 1) pouch.set(SELECTED, i);
            return true;
        }
        return false;
    }

    /** Takes the selected bottle out. */
    public static ItemStack takeSelected(ItemStack pouch) {
        var items = contents(pouch);
        int slot = selected(pouch);
        var bottle = items.get(slot);
        if (bottle.isEmpty()) return ItemStack.EMPTY;
        items.set(slot, ItemStack.EMPTY);
        store(pouch, items);
        return bottle;
    }

    /** Moves the selection to the next (or previous) slot that holds a bottle. */
    public static boolean cycle(ItemStack pouch, boolean forward) {
        if (!isPouch(pouch)) return false;
        var items = contents(pouch);
        int size = items.size(), from = selected(pouch);
        for (int step = 1; step < size; step++) {
            int slot = Math.floorMod(from + (forward ? step : -step), size);
            if (items.get(slot).isEmpty()) continue;
            pouch.set(SELECTED, slot);
            return true;
        }
        return false;
    }

    /**
     * Drinks the bottle in a slot exactly as if it were drunk by hand: effects, sounds, stats.
     * The empty bottle goes to the inventory. In creative the bottle stays, as with any potion.
     */
    public static boolean drink(Level level, Player player, ItemStack pouch, int slot) {
        if (level.isClientSide()) return false;
        var items = contents(pouch);
        if (slot < 0 || slot >= items.size() || items.get(slot).isEmpty()) return false;
        var bottle = items.get(slot);
        if (AlchemyFlask.isFlask(bottle)) {
            // A flask gives one dose and stays; when it runs dry it goes to the inventory like an empty bottle.
            var flask = bottle.copy();
            AlchemyFlask.drink(level, player, flask);
            boolean dry = AlchemyFlask.doses(flask) == 0;
            items.set(slot, dry ? ItemStack.EMPTY : flask);
            store(pouch, items);
            if (dry && !player.getInventory().add(flask)) player.drop(flask, false, net.minecraft.util.Prediction.SERVER_ONLY);
            return true;
        }
        var leftover = bottle.copy().finishUsingItem(level, player);
        if (player.hasInfiniteMaterials()) return true;
        items.set(slot, ItemStack.EMPTY);
        store(pouch, items);
        if (!leftover.isEmpty() && !ItemStack.isSameItemSameComponents(leftover, bottle) && !player.getInventory().add(leftover))
            player.drop(leftover, false, net.minecraft.util.Prediction.SERVER_ONLY);
        return true;
    }

    /** The slot of a pouch in the inventory (offhand included), or -1. */
    public static int slotOf(Inventory inventory, ItemStack pouch) {
        if (inventory.getItem(Inventory.SLOT_OFFHAND) == pouch) return Inventory.SLOT_OFFHAND;
        return inventory.getNonEquipmentItems().indexOf(pouch);
    }

    /** A pouch in hand, else the first in the inventory, or EMPTY. */
    public static ItemStack find(Player player) {
        for (var stack : candidates(player)) if (isPouch(stack)) return stack;
        return ItemStack.EMPTY;
    }

    /** The pouch that drinks on its own: the first upgraded one, hands first. */
    public static ItemStack active(Player player) {
        for (var stack : candidates(player)) if (isPouch(stack) && upgraded(stack)) return stack;
        return ItemStack.EMPTY;
    }

    public static ItemStack held(Player player) {
        if (isPouch(player.getMainHandItem())) return player.getMainHandItem();
        if (isPouch(player.getOffhandItem())) return player.getOffhandItem();
        return ItemStack.EMPTY;
    }

    private static List<ItemStack> candidates(Player player) {
        var list = new ArrayList<ItemStack>();
        list.add(player.getMainHandItem());
        list.add(player.getOffhandItem());
        list.addAll(player.getInventory().getNonEquipmentItems());
        return list;
    }
}
