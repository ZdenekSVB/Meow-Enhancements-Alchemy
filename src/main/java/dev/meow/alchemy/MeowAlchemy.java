package dev.meow.alchemy;

import dev.meow.alchemy.pouch.PotionPouch;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MeowAlchemy implements ModInitializer {
    public static final String MOD_ID = "meow_alchemy";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        AlchemyConfig.init();
        AlchemyPotions.init();
        dev.meow.alchemy.animal.AnimalPotions.init();
        StandPlan.register();
        AlchemyNotebook.init();
        dev.meow.alchemy.book.RecipeBook.init();
        StandUpgrades.init();
        AlchemyStandMenu.init();
        PotionPouch.init();
        dev.meow.alchemy.flask.AlchemyFlask.init();
        dev.meow.alchemy.cauldron.PotionCauldron.init();
        dev.meow.alchemy.cauldron.GreatKettle.init();
        dev.meow.alchemy.coating.WeaponCoating.init();
        dev.meow.alchemy.vapors.PotentVapors.init();
        dev.meow.alchemy.censer.Censer.init();
        AlchemyCreativeTab.init();
        dev.meow.alchemy.compat.StructureLoot.init();
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
            for (var plan : StandPlan.values()) entries.accept(plan.item());
            entries.accept(PotionPouch.PLAN);
            entries.accept(AlchemyNotebook.ITEM);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(PotionPouch.LEATHER);
            entries.accept(PotionPouch.IRON);
            entries.accept(PotionPouch.GOLD);
            entries.accept(dev.meow.alchemy.flask.AlchemyFlask.ITEM);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries ->
            entries.accept(dev.meow.alchemy.censer.Censer.ITEM));
        LOGGER.info("Meow Alchemy loaded");
    }
}
