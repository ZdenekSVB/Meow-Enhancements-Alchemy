package dev.meow.alchemy.compat;

import dev.meow.alchemy.StandPlan;
import dev.meow.alchemy.pouch.PotionPouch;
import java.util.Map;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Brewing stand plans in chests of popular structure mods (POP P4-A): Dungeons and Taverns, Moog's structures,
 * Formations, Villages and Pillages, Towers of the Wild. Matched by loot table id, so nothing happens without the
 * mod. Themes follow the rooms: witches' brewing rooms Potency, brewing cellars Quick Brew, labs and herb rooms
 * Mixing, libraries Chain, houses and towers Storage, rare adventure chests Self-Drinking. Lootr keeps working,
 * it fills its chests from the same tables.
 */
public final class StructureLoot {
    static final float CHANCE = 0.25f;

    private StructureLoot() {}

    private static final Map<String, Character> TABLES = Map.ofEntries(
        // Potency: where witches brew
        Map.entry("nova_structures:chests/witch_villa/potion_brewing", 'S'),
        Map.entry("nova_structures:chests/witch_huts/dappled_witch_hut_chest", 'S'),
        Map.entry("nova_structures:chests/witch_huts/mangrove_witch_hut_chest", 'S'),
        Map.entry("nova_structures:chests/mangrove_witchhud", 'S'),
        Map.entry("minecraft:chests/illager_mansion/witch_chest", 'S'),
        Map.entry("formationsoverworld:witch_tower/potions", 'S'),
        Map.entry("villagesandpillages:village_witch/house/personal_chest", 'S'),
        // Quick Brew: brewing rooms and cellars
        Map.entry("nova_structures:chests/illager_hideout_brewing", 'F'),
        Map.entry("nova_structures:chests/end_castle/castle_brewing", 'F'),
        Map.entry("nova_structures:chests/toxic_lair/brewing", 'F'),
        Map.entry("mvs:houses_brewing", 'F'),
        // Mixing: labs, herb rooms and attics
        Map.entry("nova_structures:chests/witch_villa/lab", 'M'),
        Map.entry("nova_structures:chests/witch_huts/dappled_witch_hut_barrel", 'M'),
        Map.entry("nova_structures:chests/witch_huts/mangrove_witch_hut_barrel", 'M'),
        Map.entry("nova_structures:chests/pale_residence/pale_cleric", 'M'),
        Map.entry("formationsoverworld:witch_tower/botany", 'M'),
        Map.entry("villagesandpillages:village_witch/house/attic_chest", 'M'),
        // Chain: libraries
        Map.entry("nova_structures:chests/witch_villa/library", 'C'),
        Map.entry("nova_structures:chests/illager_hideout_library", 'C'),
        Map.entry("minecraft:chests/illager_mansion/library_chest", 'C'),
        // Storage: houses and towers
        Map.entry("mvs:houses_rare", 'T'),
        Map.entry("mss:houses_rare", 'T'),
        Map.entry("totw_modded:tower_chest", 'T'),
        // Self-Drinking: rare adventure chests
        Map.entry("mes:end_rare", 'D'),
        Map.entry("mss:rare", 'D'),
        Map.entry("mvs:rare", 'D'));

    /** The plan to add to this loot table, or null when it is not a known structure chest. */
    public static Item plan(String table) {
        Character kind = TABLES.get(table);
        if (kind == null) return null;
        return switch (kind) {
            case 'S' -> StandPlan.STRONG.item();
            case 'F' -> StandPlan.FAST.item();
            case 'M' -> StandPlan.MIX.item();
            case 'C' -> StandPlan.CHAIN.item();
            case 'T' -> StandPlan.STORAGE.item();
            default -> PotionPouch.PLAN;
        };
    }

    public static int size() { return TABLES.size(); }

    public static void init() {
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            var plan = plan(key.identifier().toString());
            if (plan != null)
                table.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(CHANCE)).add(LootItem.lootTableItem(plan)));
        });
    }
}
