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
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("jei")) JeiCheck.run(context);
            book(context, world);
            censer(context, world);
            stand(context, world);
            pouch(context, world);
            animals(context, world);
            creativeTab(context);
            kettle(context, world);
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
        context.waitTicks(2);
        // Opened again, the book is where it was left: the Equipment tab on its sixth entry ("Info Z-A").
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        });
        context.waitForScreen(AlchemyBookScreen.class);
        context.waitTicks(5);
        context.takeScreenshot("book-reopened");
        context.setScreen(() -> null);
    }

    private static net.minecraft.core.BlockPos censerAt;

    /** A censer with a lingering potion in front of the player, then its screen; the range 6 button clicked. */
    private static void censer(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.level();
            var stand = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
            // A small stone floor with air above, whatever the world looks like there.
            for (int dx = -4; dx <= 4; dx++) for (int dz = -6; dz <= 2; dz++) {
                level.setBlock(stand.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
                for (int dy = 0; dy < 5; dy++) level.setBlock(stand.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            var at = stand.north(1);
            level.setBlock(at, dev.meow.alchemy.censer.Censer.BLOCK.defaultBlockState(), 3);
            censerAt = at;
            var censer = (dev.meow.alchemy.censer.CenserBlockEntity) level.getBlockEntity(at);
            censer.setRange(0);
            censer.setItem(0, PotionContents.createItemStack(Items.LINGERING_POTION, Potions.REGENERATION));
            censer.setItem(1, PotionContents.createItemStack(Items.LINGERING_POTION, Potions.REGENERATION));
            censer.setItem(dev.meow.alchemy.censer.Censer.FUEL_SLOT, new ItemStack(Items.BLAZE_POWDER, 4));
            player.teleportTo(level, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, java.util.Set.of(), 180f, 55f, false);
        });
        context.waitTicks(40);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("censer-world");
        context.runOnClient(client -> lookLines(client, censerAt, "gui.meow_alchemy.censer.status.smoking", "meow_alchemy.look.censer.range", "effect.minecraft.regeneration"));
        context.runOnClient(client -> {
            var data = client.level.getBlockEntity(censerAt) == null ? "no block entity" : client.level.getBlockEntityRenderData(censerAt);
            int expected = PotionContents.createItemStack(Items.LINGERING_POTION, Potions.REGENERATION)
                .get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).getColor() & 0xFFFFFF;
            if (!(data instanceof Integer color) || color != expected)
                throw new AssertionError("The client sees colour " + data + ", expected " + Integer.toHexString(expected));
        });
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.level();
            var at = censerAt;
            if (!(level.getBlockEntity(at) instanceof dev.meow.alchemy.censer.CenserBlockEntity censer))
                throw new AssertionError("No censer at " + at);
            player.openMenu(censer);
        });
        context.waitForScreen(dev.meow.alchemy.client.censer.CenserScreen.class);
        context.waitTicks(5);
        context.takeScreenshot("censer-screen");
        // The third range button (6 blocks): panel at x 86, buttons 26 wide with 2 between, row at y 28.
        context.runOnClient(client -> {
            var screen = (dev.meow.alchemy.client.censer.CenserScreen) client.gui.screen();
            int left = (screen.width - 176) / 2, top = (screen.height - 222) / 2;
            var event = new MouseButtonEvent(left + 86 + 2 * 26 + 10, top + 28 + 5,
                new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
            if (!screen.mouseClicked(event, false)) throw new AssertionError("The range button did not take the click");
        });
        context.waitTicks(5);
        context.runOnClient(client -> {
            var menu = ((dev.meow.alchemy.client.censer.CenserScreen) client.gui.screen()).getMenu();
            if (menu.range() != 2) throw new AssertionError("Range is " + menu.range() + ", expected 6 blocks");
        });
        context.takeScreenshot("censer-screen-range6");
        context.setScreen(() -> null);
    }

    /** A left click at a point of the 176 × 222 window. */
    private static void clickWindow(ClientGameTestContext context, int x, int y) {
        context.runOnClient(client -> {
            var screen = client.gui.screen();
            int left = (screen.width - 176) / 2, top = (screen.height - 222) / 2;
            var event = new MouseButtonEvent(left + x, top + y,
                new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
            if (!screen.mouseClicked(event, false)) throw new AssertionError("Nothing at " + x + "," + y);
        });
        context.waitTicks(3);
    }

    /** The brewing stand: Brewing with a plan and a result on the note, locked Storage, then Chain with its plan. */
    private static void stand(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.level();
            var at = censerAt.east(2);
            level.setBlock(at, net.minecraft.world.level.block.Blocks.BREWING_STAND.defaultBlockState(), 3);
            var stand = (net.minecraft.world.level.block.entity.BrewingStandBlockEntity) level.getBlockEntity(at);
            stand.setItem(0, potion(Potions.STRONG_SWIFTNESS));
            stand.setItem(1, potion(Potions.STRONG_SWIFTNESS));
            stand.setItem(3, new ItemStack(Items.GLOWSTONE_DUST, 6));
            stand.setItem(4, new ItemStack(Items.BLAZE_POWDER, 12));
            var upgrades = StandUpgrades.of(stand);
            upgrades.install(StandPlan.STRONG);
            upgrades.install(StandPlan.FAST);
            player.getInventory().setItem(9, new ItemStack(StandPlan.CHAIN.item()));
            player.getInventory().setItem(1, new ItemStack(Items.NETHER_WART, 23));
            player.openMenu(stand);
        });
        context.waitForScreen(dev.meow.alchemy.client.AlchemyStandScreen.class);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(5);
        context.runOnClient(client -> {
            var menu = ((dev.meow.alchemy.client.AlchemyStandScreen) client.gui.screen()).getMenu();
            if (!menu.preview().is(Items.POTION)) throw new AssertionError("The note has no result: " + menu.preview());
        });
        context.takeScreenshot("stand-brew");
        clickWindow(context, -30, 16 + 21 + 10);
        context.takeScreenshot("stand-storage-locked");
        clickWindow(context, -30, 16 + 2 * 21 + 10);
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var menu = (AlchemyStandMenu) player.containerMenu;
            menu.setCarried(player.getInventory().removeItemNoUpdate(9));
            if (!menu.clickMenuButton(player, StandPlan.CHAIN.ordinal())) throw new AssertionError("The Chain plan did not go in");
        });
        context.waitTicks(5);
        context.takeScreenshot("stand-chain");
        context.runOnClient(client -> client.player.closeContainer());
    }

    /** A gold pouch with the Self-drinking plan on its Rescue tab. */
    private static void pouch(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var pouch = new ItemStack(dev.meow.alchemy.pouch.PotionPouch.GOLD);
            pouch.set(dev.meow.alchemy.pouch.PotionPouch.UPGRADE, net.minecraft.util.Unit.INSTANCE);
            var bottles = java.util.List.of(potion(Potions.STRONG_HEALING), potion(Potions.HEALING), potion(Potions.FIRE_RESISTANCE),
                potion(Potions.REGENERATION), potion(Potions.WATER_BREATHING), potion(Potions.STRENGTH));
            pouch.set(net.minecraft.core.component.DataComponents.CONTAINER,
                net.minecraft.world.item.component.ItemContainerContents.fromItems(bottles));
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, pouch);
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        });
        context.waitForScreen(dev.meow.alchemy.client.pouch.PouchScreen.class);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(5);
        context.takeScreenshot("pouch-bottles");
        clickWindow(context, -30, 16 + 21 + 10);
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var menu = player.containerMenu;
            for (int i = 0; i < 3; i++)
                menu.clickMenuButton(player, dev.meow.alchemy.pouch.PouchMenu.FIRST_TOGGLE + dev.meow.alchemy.pouch.PotionPouch.RESCUE * 16 + i);
        });
        context.waitTicks(5);
        context.takeScreenshot("pouch-rescue");
        // Closed as Esc would, so the server closes the pouch too and does not shut a later screen.
        context.runOnClient(client -> client.player.closeContainer());
        context.waitFor(client -> client.gui.screen() == null);
        pouchScroll(context, world);
    }

    /**
     * Alt + wheel over the pouch in the inventory picks the next bottle and moves nothing, also beside inventory mods
     * that take the wheel to move items (Item Scroller with -PwithMods).
     */
    private static void pouchScroll(ClientGameTestContext context, TestSingleplayerContext world) {
        // The survival inventory: in creative, E opens the creative inventory instead.
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setGameMode(net.minecraft.world.level.GameType.SURVIVAL));
        context.waitFor(client -> client.gameMode.getPlayerMode() == net.minecraft.world.level.GameType.SURVIVAL);
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_E);
        context.waitForScreen(net.minecraft.client.gui.screens.inventory.InventoryScreen.class);
        int before = context.computeOnClient(client -> dev.meow.alchemy.pouch.PotionPouch.selected(client.player.getMainHandItem()));
        var cursor = context.computeOnClient(client -> {
            try {
                var screen = client.gui.screen();
                var left = net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class.getDeclaredField("leftPos");
                var top = net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class.getDeclaredField("topPos");
                left.setAccessible(true);
                top.setAccessible(true);
                var slot = client.player.inventoryMenu.getSlot(36 + client.player.getInventory().getSelectedSlot());
                double scale = client.getWindow().getGuiScale();
                return new double[] {(left.getInt(screen) + slot.x + 8) * scale, (top.getInt(screen) + slot.y + 8) * scale};
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(4);
        int alt = com.mojang.blaze3d.platform.InputConstants.KEY_LALT;
        context.getInput().holdKey(alt);
        try {
            context.getInput().scroll(-1);
        } finally {
            context.getInput().releaseKey(alt);
        }
        context.waitFor(client -> dev.meow.alchemy.pouch.PotionPouch.selected(client.player.getMainHandItem()) != before);
        context.waitTicks(5);
        context.runOnClient(client -> {
            var pouch = client.player.getMainHandItem();
            long bottles = dev.meow.alchemy.pouch.PotionPouch.contents(pouch).stream().filter(stack -> !stack.isEmpty()).count();
            if (!dev.meow.alchemy.pouch.PotionPouch.isPouch(pouch) || bottles != 6 || !client.player.containerMenu.getCarried().isEmpty())
                throw new AssertionError("Alt + wheel must only pick a bottle, the pouch holds " + bottles);
            System.out.println("[Pouch] Alt + wheel in the inventory picked bottle " + dev.meow.alchemy.pouch.PotionPouch.selected(pouch));
        });
        context.runOnClient(client -> client.player.closeContainer());
        context.waitFor(client -> client.gui.screen() == null);
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setGameMode(net.minecraft.world.level.GameType.CREATIVE));
        context.waitFor(client -> client.gameMode.getPlayerMode() == net.minecraft.world.level.GameType.CREATIVE);
    }

    /** The great kettle merges by itself when the last cauldron is placed; empty, then with 5 doses. */
    private static void kettle(ClientGameTestContext context, TestSingleplayerContext world) {
        net.minecraft.core.BlockPos[] nw = new net.minecraft.core.BlockPos[1];
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.level();
            var stand = censerAt.south();
            nw[0] = stand.offset(1, 1, -5);
            for (var part : dev.meow.alchemy.cauldron.GreatKettle.Part.values()) {
                var at = nw[0].offset(part.dx, 0, part.dz);
                level.setBlock(at.below(), net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(), 3);
                level.setBlock(at, net.minecraft.world.level.block.Blocks.CAULDRON.defaultBlockState(), 3);
                dev.meow.alchemy.cauldron.GreatKettle.placed(level, at, level.getBlockState(at));
            }
            if (!level.getBlockState(nw[0]).is(dev.meow.alchemy.cauldron.GreatKettle.BLOCK)) throw new AssertionError("No kettle");
            // nothing else in the picture: no censer cloud, no animals from the earlier scene
            level.setBlock(censerAt, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(stand).inflate(16),
                e -> !(e instanceof net.minecraft.world.entity.player.Player))) e.discard();
            player.removeAllEffects();
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(level, nw[0].getX() - 1.2, nw[0].getY() + 1.4, nw[0].getZ() + 3.2, java.util.Set.of(), -140f, 40f, false);
        });
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("kettle-empty");
        world.getServer().runOnServer(server -> {
            var level = server.getPlayerList().getPlayers().getFirst().level();
            var kettle = (dev.meow.alchemy.cauldron.GreatKettleBlockEntity) level.getBlockEntity(nw[0]);
            kettle.set(potion(Potions.REGENERATION), 5);
        });
        context.waitTicks(10);
        context.runOnClient(client -> {
            int lvl = client.level.getBlockState(nw[0].offset(1, 0, 1)).getValue(dev.meow.alchemy.cauldron.GreatKettleBlock.LEVEL);
            if (lvl != 5) throw new AssertionError("The client shows level " + lvl);
        });
        context.takeScreenshot("kettle-five-doses");
        // "Info I-B": redstone thrown in floats on the surface while it brews, the bubbles in the colour of the result.
        world.getServer().runOnServer(server -> {
            var level = server.getPlayerList().getPlayers().getFirst().level();
            var item = new net.minecraft.world.entity.item.ItemEntity(level, nw[0].getX() + 1, nw[0].getY() + 1.2, nw[0].getZ() + 1, new ItemStack(Items.REDSTONE));
            item.setDeltaMovement(0, 0, 0);
            level.addFreshEntity(item);
        });
        context.waitTicks(40);
        context.runOnClient(client -> {
            var kettle = (dev.meow.alchemy.cauldron.GreatKettleBlockEntity) client.level.getBlockEntity(nw[0]);
            if (kettle == null || !kettle.brewing() || !kettle.ingredient().is(Items.REDSTONE)) throw new AssertionError("The client does not see the brew");
            lookLines(client, nw[0].offset(1, 0, 1), "meow_alchemy.look.kettle.liquid", "meow_alchemy.look.kettle.brewing");
        });
        context.takeScreenshot("kettle-brewing");
        // The fire put out: the brew waits and smoke rises instead of bubbles.
        world.getServer().runOnServer(server -> dev.meow.alchemy.cauldron.GreatKettle.setLit(
            server.getPlayerList().getPlayers().getFirst().level(), nw[0].below(), false));
        context.waitTicks(40);
        context.runOnClient(client -> lookLines(client, nw[0].below(), "meow_alchemy.look.kettle.liquid", "meow_alchemy.look.kettle.waiting"));
        context.takeScreenshot("kettle-fire-out");
        // Up close, looking at the rim: what Jade and WTHIT show for the kettle.
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.teleportTo(player.level(), nw[0].getX() + 1, nw[0].getY() + 0.2, nw[0].getZ() + 3.6, java.util.Set.of(), 180f, 35f, false);
        });
        context.waitTicks(20);
        context.runOnClient(client -> System.out.println("[Look] crosshair " + client.hitResult.getType() + " "
            + (client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit ? client.level.getBlockState(hit.getBlockPos()) : "")));
        context.takeScreenshot("kettle-look");
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("farmersdelight")) cooking(context, world, nw[0].offset(5, 0, 0));
    }

    /** P2-C: with Farmer's Delight a second kettle gathers the ingredients of beef stew, cooks it and holds 9 servings. */
    private static void cooking(ClientGameTestContext context, TestSingleplayerContext world, net.minecraft.core.BlockPos nw) {
        var stew = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("farmersdelight", "beef_stew"));
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.level();
            for (var part : dev.meow.alchemy.cauldron.GreatKettle.Part.values()) {
                var at = nw.offset(part.dx, 0, part.dz);
                level.setBlock(at.below(), net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE.defaultBlockState(), 3);
                level.setBlock(at, net.minecraft.world.level.block.Blocks.CAULDRON.defaultBlockState(), 3);
                dev.meow.alchemy.cauldron.GreatKettle.placed(level, at, level.getBlockState(at));
            }
            var kettle = (dev.meow.alchemy.cauldron.GreatKettleBlockEntity) level.getBlockEntity(nw);
            kettle.set(potion(Potions.WATER), 9);
            drop(level, nw, new ItemStack(Items.BEEF, 4));
            drop(level, nw, new ItemStack(Items.CARROT, 6));
            drop(level, nw, new ItemStack(Items.POTATO, 3));
            player.teleportTo(level, nw.getX() + 1, nw.getY() + 1.6, nw.getZ() + 3.4, java.util.Set.of(), 180f, 45f, false);
        });
        context.waitTicks(30);
        world.getConnection().waitForChunksRender();
        context.runOnClient(client -> {
            var kettle = (dev.meow.alchemy.cauldron.GreatKettleBlockEntity) client.level.getBlockEntity(nw);
            if (kettle == null || kettle.gathered().size() != 3) throw new AssertionError("The client does not see the gathered ingredients");
            var lines = dev.meow.alchemy.client.compat.LookTooltip.block(client.level, nw, client.level.getBlockState(nw));
            System.out.println("[Cooking] gathering " + lines.stream().map(net.minecraft.network.chat.Component::getString).toList());
        });
        context.takeScreenshot("kettle-gathering");
        world.getServer().runOnServer(server -> {
            var level = server.getPlayerList().getPlayers().getFirst().level();
            drop(level, nw, new ItemStack(Items.BEEF, 5));
            drop(level, nw, new ItemStack(Items.CARROT, 3));
            drop(level, nw, new ItemStack(Items.POTATO, 6));
        });
        context.waitFor(client -> client.level.getBlockEntity(nw) instanceof dev.meow.alchemy.cauldron.GreatKettleBlockEntity k && k.cooking(), 200);
        context.waitTicks(20);
        context.runOnClient(client -> {
            var lines = dev.meow.alchemy.client.compat.LookTooltip.block(client.level, nw, client.level.getBlockState(nw));
            System.out.println("[Cooking] cooking " + lines.stream().map(net.minecraft.network.chat.Component::getString).toList());
        });
        context.takeScreenshot("kettle-cooking");
        context.waitFor(client -> client.level.getBlockEntity(nw) instanceof dev.meow.alchemy.cauldron.GreatKettleBlockEntity k
            && !k.brewing() && k.liquid().is(stew), 1200);
        context.waitTicks(10);
        context.runOnClient(client -> {
            var lines = dev.meow.alchemy.client.compat.LookTooltip.block(client.level, nw, client.level.getBlockState(nw));
            System.out.println("[Cooking] done " + lines.stream().map(net.minecraft.network.chat.Component::getString).toList());
        });
        context.takeScreenshot("kettle-stew");
    }

    private static void drop(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos nw, ItemStack stack) {
        var item = new net.minecraft.world.entity.item.ItemEntity(level, nw.getX() + 1, nw.getY() + 1.2, nw.getZ() + 1, stack);
        item.setDeltaMovement(0, 0, 0);
        level.addFreshEntity(item);
    }

    /** The lines Jade and WTHIT show for the block (S1-A), by their translation keys, in order. */
    private static void lookLines(net.minecraft.client.Minecraft client, net.minecraft.core.BlockPos at, String... keys) {
        var lines = dev.meow.alchemy.client.compat.LookTooltip.block(client.level, at, client.level.getBlockState(at));
        var found = lines.stream().map(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey()
            : line.getSiblings().isEmpty() ? "" : line.getSiblings().getLast().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t2 ? t2.getKey() : "").toList();
        System.out.println("[Look] " + at + " " + lines.stream().map(net.minecraft.network.chat.Component::getString).toList());
        if (!found.equals(java.util.List.of(keys))) throw new AssertionError("Look lines at " + at + ": " + found + ", expected " + java.util.List.of(keys));
    }

    /** The "Meow – Alchemy" tab opens and holds the mod's items and its potions, the animal ones included. */
    private static void creativeTab(ClientGameTestContext context) {
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_E);
        context.waitForScreen(net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class);
        context.runOnClient(client -> {
            var screen = (net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen) client.gui.screen();
            var tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValue(AlchemyCreativeTab.TAB);
            int page = screen.getPage(tab);
            if (page < 0) throw new AssertionError("The alchemy tab has no page");
            screen.switchToPage(page);
            screen.setSelectedTab(tab);
            if (screen.getSelectedTab() != tab) throw new AssertionError("Cannot open the alchemy tab");
            var items = tab.getDisplayItems();
            if (items.stream().noneMatch(stack -> stack.is(dev.meow.alchemy.flask.AlchemyFlask.ITEM)))
                throw new AssertionError("No flask in the alchemy tab");
            var henForm = PotionContents.createItemStack(Items.POTION, net.minecraft.core.registries.BuiltInRegistries.POTION.get(MeowAlchemy.id("hen_form")).orElseThrow());
            if (items.stream().noneMatch(stack -> ItemStack.isSameItemSameComponents(stack, henForm)))
                throw new AssertionError("No hen potion in the alchemy tab");
        });
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(5);
        context.runOnClient(client -> {
            if (!(client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen))
                throw new AssertionError("The creative inventory closed: " + client.gui.screen());
        });
        context.takeScreenshot("creative-tab");
        context.setScreen(() -> null);
    }

    /** A plain cow, a hen-cow and a rabbit-cow, then the player as a hen seen from the front. */
    private static void animals(ClientGameTestContext context, TestSingleplayerContext world) {
        int[] ids = new int[2];
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.level();
            var stand = censerAt.south();
            var forms = new dev.meow.alchemy.animal.AnimalForm[] {null, dev.meow.alchemy.animal.AnimalForm.HEN, dev.meow.alchemy.animal.AnimalForm.RABBIT};
            for (int i = 0; i < 3; i++) {
                var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                var at = stand.north(4).west(2 - 2 * i);
                cow.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                cow.setNoAi(true);
                level.addFreshEntity(cow);
                if (forms[i] != null) {
                    cow.addEffect(new net.minecraft.world.effect.MobEffectInstance(dev.meow.alchemy.animal.AnimalPotions.FORMS.get(forms[i]), 2400));
                    ids[i - 1] = cow.getId();
                }
            }
            player.teleportTo(level, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, java.util.Set.of(), 180f, 25f, false);
        });
        context.waitTicks(20);
        context.runOnClient(client -> {
            var hen = client.level.getEntity(ids[0]);
            if (hen == null || dev.meow.alchemy.animal.AnimalForms.form(hen) != dev.meow.alchemy.animal.AnimalForm.HEN)
                throw new AssertionError("The client does not see the hen-cow as a hen");
            if (Math.abs(hen.getBbHeight() - net.minecraft.world.entity.EntityTypes.CHICKEN.getDimensions().height()) > 0.01)
                throw new AssertionError("The hen-cow is " + hen.getBbHeight() + " tall on the client");
        });
        context.takeScreenshot("animal-forms");
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(dev.meow.alchemy.animal.AnimalPotions.FORMS.get(dev.meow.alchemy.animal.AnimalForm.HEN), 2400));
            // Facing south, so the front camera has the open floor (north is the censer).
            var stand = censerAt.south();
            player.teleportTo(player.level(), stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, java.util.Set.of(), 0f, 10f, false);
        });
        context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(20);
        context.runOnClient(client -> {
            if (dev.meow.alchemy.animal.AnimalForms.form(client.player) != dev.meow.alchemy.animal.AnimalForm.HEN)
                throw new AssertionError("The client does not know it is a hen");
            if (client.player.getMaxHealth() != 4) throw new AssertionError("The hen-player has " + client.player.getMaxHealth() + " health");
        });
        context.takeScreenshot("player-hen");
        context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().removeAllEffects());
        context.waitTicks(5);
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
