package dev.meow.alchemy;

import dev.meow.alchemy.client.book.AlchemyBookScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.lwjgl.sdl.SDLVideo;

/**
 * Opens the recipe book in a real singleplayer world (hidden window, no sound, Czech): the notebook's right click on
 * the server opens the book on the client, the pages are clicked with the left button as a player would.
 * Screenshots go to build/run/clientGameTest/screenshots.
 */
public final class AlchemyClientTest implements FabricClientGameTest {
    /** The book's size and where its parts are, as in AlchemyBookScreen. */
    private static final int W = 292, H = 180;

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            if ((SDLVideo.SDL_GetWindowFlags(client.getWindow().handle()) & SDLVideo.SDL_WINDOW_HIDDEN) == 0)
                throw new AssertionError("Test window must be hidden");
            if (!"null".equals(System.getenv("ALSOFT_DRIVERS"))) throw new AssertionError("Expected silent audio");
            client.options.languageCode = "cs_cz";
            client.getLanguageManager().setSelected("cs_cz");
            client.getLanguageManager().onResourceManagerReload(client.getResourceManager());
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
            settings.setDifficulty(Difficulty.PEACEFUL);
        }).create()) {
            context.waitFor(client -> client.player != null && client.level != null);
            context.runOnClient(client -> client.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN));
            world.getConnection().waitForChunksRender();
            book(context, world);
        }
    }

    private static ItemStack potion(net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potion) {
        return PotionContents.createItemStack(Items.POTION, potion);
    }

    private static void book(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var notebook = new ItemStack(AlchemyNotebook.ITEM);
            for (int i = 0; i < 3; i++) AlchemyNotebook.record(notebook, potion(Potions.SWIFTNESS));
            for (int i = 0; i < 10; i++) AlchemyNotebook.record(notebook, potion(Potions.LONG_SWIFTNESS));
            for (int i = 0; i < 5; i++) AlchemyNotebook.record(notebook, potion(Potions.HEALING));
            AlchemyNotebook.record(notebook, potion(Potions.NIGHT_VISION));
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, notebook);
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        });
        context.waitForScreen(AlchemyBookScreen.class);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(5);
        context.takeScreenshot("book-first-page");

        show(context, potion(Potions.SWIFTNESS));
        context.takeScreenshot("book-swiftness");
        scrollRight(context, 10);
        context.takeScreenshot("book-swiftness-branches");

        show(context, potion(Potions.INVISIBILITY));
        context.takeScreenshot("book-invisibility");

        show(context, potion(AlchemyPotions.HASTE));
        context.takeScreenshot("book-haste");

        // The Equipment tab and its fourth entry, the great kettle, clicked with the left button.
        click(context, 10 + 66 + 31, 16);
        click(context, 8 + 40, 27 + 3 * 18 + 9);
        context.takeScreenshot("book-kettle");
        click(context, 8 + 40, 27 + 5 * 18 + 9);
        context.takeScreenshot("book-plans");
        context.setScreen(() -> null);
    }

    private static void show(ClientGameTestContext context, ItemStack potion) {
        context.runOnClient(client -> {
            if (!((AlchemyBookScreen) client.gui.screen()).showPotion(potion))
                throw new AssertionError(potion.getHoverName().getString() + " has no page");
        });
        context.waitTicks(3);
    }

    private static int[] origin(Minecraft client) {
        var screen = client.gui.screen();
        return new int[]{(screen.width - W) / 2, (screen.height - H) / 2};
    }

    private static void scrollRight(ClientGameTestContext context, int ticks) {
        context.runOnClient(client -> {
            var at = origin(client);
            for (int i = 0; i < ticks; i++) client.gui.screen().mouseScrolled(at[0] + 200, at[1] + 90, 0, -1);
        });
        context.waitTicks(3);
    }

    /** A left click (button 1 in 26.3) at a point of the book. */
    private static void click(ClientGameTestContext context, int x, int y) {
        context.runOnClient(client -> {
            var at = origin(client);
            var event = new MouseButtonEvent(at[0] + x, at[1] + y,
                new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
            if (!client.gui.screen().mouseClicked(event, false)) throw new AssertionError("Nothing at " + x + "," + y);
        });
        context.waitTicks(3);
    }
}
