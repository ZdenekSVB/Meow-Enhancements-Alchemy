package dev.meow.alchemy.client.settings;

import dev.meow.alchemy.AlchemyConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Cloth Config screen (Standard 3.6), opened from Mod Menu or from the button in Options. */
public final class AlchemyConfigScreen {
    private AlchemyConfigScreen() {}

    private static Component text(String key) {
        return Component.translatable("meow_alchemy.config." + key);
    }

    private static Component seconds(int value) { return Component.translatable("meow_alchemy.config.seconds", value); }

    public static Screen create(Screen parent) {
        var config = AlchemyConfig.local();
        var client = config.client;
        var game = config.gameplay;
        var defaults = new AlchemyConfig();
        var c = defaults.client;
        var g = defaults.gameplay;
        var builder = ConfigBuilder.create().setParentScreen(parent).setTitle(text("title")).setSavingRunnable(AlchemyConfigScreen::saved);
        ConfigEntryBuilder entries = builder.entryBuilder();

        ConfigCategory own = builder.getOrCreateCategory(text("client"));
        own.addEntry(entries.startBooleanToggle(text("kettle_particles"), client.kettleParticles).setDefaultValue(c.kettleParticles)
            .setTooltip(text("kettle_particles.tip")).setSaveConsumer(v -> client.kettleParticles = v).build());
        own.addEntry(entries.startBooleanToggle(text("pouch_row"), client.pouchRow).setDefaultValue(c.pouchRow)
            .setTooltip(text("pouch_row.tip")).setSaveConsumer(v -> client.pouchRow = v).build());

        ConfigCategory play = builder.getOrCreateCategory(text("gameplay"));
        play.addEntry(entries.startTextDescription(text("gameplay.note")).build());
        play.addEntry(entries.startIntSlider(text("kettle_brew"), game.kettleBrewSeconds, 5, 600).setDefaultValue(g.kettleBrewSeconds)
            .setTextGetter(AlchemyConfigScreen::seconds).setSaveConsumer(v -> game.kettleBrewSeconds = v).build());
        play.addEntry(entries.startIntSlider(text("soul_kettle_brew"), game.soulKettleBrewSeconds, 5, 600).setDefaultValue(g.soulKettleBrewSeconds)
            .setTextGetter(AlchemyConfigScreen::seconds).setSaveConsumer(v -> game.soulKettleBrewSeconds = v).build());
        play.addEntry(entries.startIntSlider(text("chain_easy"), game.chainEasy, 1, 64).setDefaultValue(g.chainEasy)
            .setTooltip(text("chain.tip")).setSaveConsumer(v -> game.chainEasy = v).build());
        play.addEntry(entries.startIntSlider(text("chain_medium"), game.chainMedium, 1, 64).setDefaultValue(g.chainMedium)
            .setTooltip(text("chain.tip")).setSaveConsumer(v -> game.chainMedium = v).build());
        play.addEntry(entries.startIntSlider(text("chain_hard"), game.chainHard, 1, 64).setDefaultValue(g.chainHard)
            .setTooltip(text("chain.tip")).setSaveConsumer(v -> game.chainHard = v).build());
        play.addEntry(entries.startIntSlider(text("coating_per_hit"), game.coatingSecondsPerHit, 1, 30).setDefaultValue(g.coatingSecondsPerHit)
            .setTextGetter(AlchemyConfigScreen::seconds).setSaveConsumer(v -> game.coatingSecondsPerHit = v).build());
        play.addEntry(entries.startIntSlider(text("censer_fuel"), game.censerFuelMinutes, 1, 30).setDefaultValue(g.censerFuelMinutes)
            .setTextGetter(v -> Component.translatable("meow_alchemy.config.minutes", v)).setSaveConsumer(v -> game.censerFuelMinutes = v).build());
        play.addEntry(entries.startIntSlider(text("bath_per_level"), game.bathSecondsPerLevel, 5, 300).setDefaultValue(g.bathSecondsPerLevel)
            .setTextGetter(AlchemyConfigScreen::seconds).setSaveConsumer(v -> game.bathSecondsPerLevel = v).build());
        play.addEntry(entries.startBooleanToggle(text("player_forms"), game.playerForms).setDefaultValue(g.playerForms)
            .setTooltip(text("player_forms.tip")).setSaveConsumer(v -> game.playerForms = v).build());
        return builder.build();
    }

    private static void saved() {
        AlchemyConfig.save();
        // In singleplayer and LAN this game hosts the world, so its gameplay values apply to everyone in it.
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            var values = AlchemyConfig.local().gameplay;
            server.execute(() -> server.getPlayerList().getPlayers().forEach(player ->
                ServerPlayNetworking.send(player, new AlchemyConfig.Sync(values))));
        }
    }
}
