package dev.meow.alchemy.client.settings;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Loaded only when Mod Menu is installed: its mod list then opens the Cloth Config screen. */
public final class AlchemyModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return AlchemyConfigScreen::create;
    }
}
