package dev.meow.alchemy;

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
        AlchemyPotions.init();
        StandPlan.register();
        AlchemyNotebook.init();
        StandUpgrades.init();
        AlchemyStandMenu.init();
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
            for (var plan : StandPlan.values()) entries.accept(plan.item());
            entries.accept(AlchemyNotebook.ITEM);
        });
        LOGGER.info("Meow Alchemy loaded");
    }
}
