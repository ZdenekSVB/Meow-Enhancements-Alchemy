package dev.meow.alchemy.client.settings;

import dev.meow.alchemy.AlchemyConfig;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

/** The server's gameplay values while connected, and the settings button in Options for players without Mod Menu. */
public final class AlchemySettings {
    private AlchemySettings() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(AlchemyConfig.Sync.TYPE, (packet, context) -> AlchemyConfig.useServerValues(packet.values()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> AlchemyConfig.useOwnValues());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof OptionsScreen)) return;
            var label = Component.translatable("meow_alchemy.settings.open");
            int buttonWidth = client.font.width(label) + 16;
            // The other Meow mods put their button in the same corner: this one goes below theirs.
            int taken = 0;
            for (var widget : Screens.getWidgets(screen))
                if (widget.getY() < 5 + 22 * 6 && widget.getX() + widget.getWidth() >= width - 8 && widget.getX() > width / 2) taken++;
            int y = 5 + 22 * taken;
            Screens.getWidgets(screen).add(Button.builder(label, b -> client.gui.setScreen(AlchemyConfigScreen.create(screen)))
                .bounds(width - buttonWidth - 6, y, buttonWidth, 20).build());
        });
    }
}
