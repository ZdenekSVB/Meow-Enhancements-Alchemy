package dev.meow.alchemy;

import dev.meow.alchemy.cauldron.GreatKettle;
import dev.meow.alchemy.coating.WeaponCoating;
import dev.meow.alchemy.compat.StructureLoot;
import dev.meow.alchemy.flask.AlchemyFlask;
import dev.meow.alchemy.pouch.PotionPouch;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** Other mods (Standard 3.7): convention tags, structure chests, settings. */
public final class CompatTest {
    @GameTest
    public void conventionTagsHoldOurItems(GameTestHelper test) {
        test.assertTrue(new ItemStack(AlchemyFlask.ITEM).is(ConventionalItemTags.MAGIC_DRINKS), "the flask is a magic drink");
        test.assertTrue(new ItemStack(Items.SLIME_BALL).is(ConventionalItemTags.SLIME_BALLS), "slime balls mix as before");
        test.succeed();
    }

    @GameTest
    public void structureChestsGetThemedPlans(GameTestHelper test) {
        test.assertTrue(StructureLoot.plan("nova_structures:chests/witch_villa/potion_brewing") == StandPlan.STRONG.item(), "a witch's brewing room gives Potency");
        test.assertTrue(StructureLoot.plan("mvs:houses_brewing") == StandPlan.FAST.item(), "a brewing cellar gives Quick Brew");
        test.assertTrue(StructureLoot.plan("formationsoverworld:witch_tower/botany") == StandPlan.MIX.item(), "a herb room gives Mixing");
        test.assertTrue(StructureLoot.plan("nova_structures:chests/witch_villa/library") == StandPlan.CHAIN.item(), "a library gives the Chain");
        test.assertTrue(StructureLoot.plan("totw_modded:tower_chest") == StandPlan.STORAGE.item(), "a tower gives Storage");
        test.assertTrue(StructureLoot.plan("mes:end_rare") == PotionPouch.PLAN, "a rare End chest gives Self-Drinking");
        test.assertTrue(StructureLoot.plan("minecraft:chests/simple_dungeon") == null, "vanilla chests are left alone");
        // With the structure mods installed (-PwithMods), their chests really hold the plans.
        var level = test.getLevel();
        int present = 0;
        for (var id : new String[] {"nova_structures:chests/witch_villa/potion_brewing", "mvs:houses_brewing", "totw_modded:tower_chest",
            "villagesandpillages:village_witch/house/personal_chest", "mes:end_rare"}) {
            var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(id)));
            if (table == LootTable.EMPTY) continue;
            present++;
            var plan = StructureLoot.plan(id);
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, test.absoluteVec(net.minecraft.world.phys.Vec3.ZERO))
                .create(LootContextParamSets.CHEST);
            int found = 0;
            for (int roll = 0; roll < 200; roll++)
                for (var stack : table.getRandomItems(params)) if (stack.is(plan)) found++;
            test.assertTrue(found > 0, id + " never held its plan in 200 chests");
        }
        System.out.println("[Compat] structure chests checked " + present);
        test.succeed();
    }

    @GameTest
    public void settingsDefaultsAreTheOldValues(GameTestHelper test) {
        var g = new AlchemyConfig.Gameplay();
        test.assertTrue(20 * g.kettleBrewSeconds == GreatKettle.BREW_TICKS && 20 * g.soulKettleBrewSeconds == GreatKettle.SOUL_BREW_TICKS, "kettle times");
        test.assertTrue(g.chainBrews(0) == 5 && g.chainBrews(1) == 10 && g.chainBrews(2) == 15, "chain counts");
        test.assertTrue(20 * g.coatingSecondsPerHit == WeaponCoating.TICKS_PER_HIT, "coating per hit");
        test.assertTrue(1200 * g.censerFuelMinutes == dev.meow.alchemy.censer.Censer.FUEL_TICKS, "censer fuel");
        // What a server sends arrives the same.
        g.kettleBrewSeconds = 90;
        g.chainHard = 3;
        g.playerForms = false;
        var buf = Unpooled.buffer();
        AlchemyConfig.Gameplay.CODEC.encode(buf, g);
        var back = AlchemyConfig.Gameplay.CODEC.decode(buf);
        test.assertTrue(back.kettleBrewSeconds == 90 && back.chainHard == 3 && !back.playerForms && back.censerFuelMinutes == 4, "sent and received");
        test.succeed();
    }
}
