package dev.meow.alchemy;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Plans that upgrade a brewing stand. The order is the order of the badges in the stand's title row. */
public enum StandPlan {
    STORAGE("storage_plan"),
    STRONG("strong_plan"),
    FAST("fast_plan"),
    MIX("mix_plan"),
    CHAIN("chain_plan");

    public final String id;
    private Item item;

    StandPlan(String id) { this.id = id; }

    public Item item() { return item; }

    public int bit() { return 1 << ordinal(); }

    /** The plan this stack is, or null. */
    public static StandPlan of(ItemStack stack) {
        for (var plan : values()) if (stack.is(plan.item)) return plan;
        return null;
    }

    static void register() {
        for (var plan : values()) {
            var id = MeowAlchemy.id(plan.id);
            plan.item = Registry.register(BuiltInRegistries.ITEM, id,
                new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(16)));
        }
    }
}
