package dev.meow.alchemy.client.compat;

import dev.isxander.controlify.api.ControlifyEntrypoint;
import dev.isxander.controlify.api.screenop.ScreenBehaviour;
import dev.isxander.controlify.api.screenop.ScreenopEvents;
import dev.isxander.controlify.api.screenop.SnapPoint;
import dev.meow.alchemy.client.AlchemyStandScreen;
import dev.meow.alchemy.client.book.AlchemyBookScreen;
import dev.meow.alchemy.client.censer.CenserScreen;
import dev.meow.alchemy.client.gui.SnapPoints;
import dev.meow.alchemy.client.pouch.PouchScreen;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;

/**
 * Controlify (POP P8-A): slots and buttons already work with a gamepad and our key mappings (battle mode, pouch
 * key sets) become controller actions by themselves. This adds snap points for what we draw ourselves: the tabs,
 * the plan sockets and Chain controls of the stand, the censer's buttons, the pouch's settings and the book's rows.
 */
public final class ControlifyPlugin implements ControlifyEntrypoint {
    @Override
    public void onControlifyInitialize() {
        ScreenopEvents.REGISTER_SCREEN_BEHAVIOURS.subscribeForever(registry -> {
            registry.register(AlchemyStandScreen.class, context -> behaviour(context.screen()));
            registry.register(CenserScreen.class, context -> behaviour(context.screen()));
            registry.register(PouchScreen.class, context -> behaviour(context.screen()));
            registry.register(AlchemyBookScreen.class, context -> behaviour(context.screen()));
        });
    }

    private static ScreenBehaviour behaviour(Screen screen) {
        return new ScreenBehaviour() {
            @Override
            public void collectSnapPoints(Consumer<SnapPoint> sink, Runnable next) {
                next.run();
                if (screen instanceof SnapPoints points)
                    for (int[] point : points.snapPoints()) sink.accept(new SnapPoint(point[0], point[1], 12));
            }
        };
    }
}
