package dev.meow.alchemy.client.pouch;

import com.mojang.blaze3d.platform.InputConstants;
import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.pouch.PotionPouch;
import dev.meow.alchemy.pouch.PouchMenu;
import dev.meow.alchemy.pouch.PouchNetworking;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.client.player.ClientHotbarScrollEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The pouch on the client: Alt + scroll picks a bottle (like the Fletching quiver), a row of bottles above the
 * hotbar shows the pick, the battle key and the key sets, and the pouch screen.
 * Alt + scroll goes to a pouch in hand first, then to a quiver, then to a pouch in the inventory.
 */
public final class PouchClient {
    public static final KeyMapping BATTLE_KEY = new KeyMapping("key.meow_alchemy.battle_mode",
        InputConstants.KEY_B, KeyMapping.Category.GAMEPLAY);
    private static final Identifier EARLY = MeowAlchemy.id("pouch_in_hand"), LATE = MeowAlchemy.id("pouch_in_inventory");
    /** Made on first use: item components are not bound yet when the client entrypoint runs. */
    private static ItemStack sword;
    public static final int PREVIEW_TICKS = 45;
    private static int previewTicks;

    private PouchClient() {}

    /** The inventory slot of the pouch that Alt + scroll over this slot picks from, or -1 (a pouch, or a bottle of an open pouch). */
    public static int scrollTarget(net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.inventory.Slot slot) {
        if (slot == null || !slot.isActive()) return net.minecraft.world.entity.player.Inventory.NOT_FOUND_INDEX;
        if (inventory.player.containerMenu instanceof PouchMenu menu && slot.index < menu.bottleSlots())
            return menu.inventorySlot();
        if (slot.container != inventory || !PotionPouch.isPouch(slot.getItem())) return net.minecraft.world.entity.player.Inventory.NOT_FOUND_INDEX;
        return slot.getContainerSlot();
    }

    public static void init() {
        PouchKeys.load();
        dev.meow.alchemy.client.MeowAlchemyClient.registerScreen(PouchMenu.TYPE, PouchScreen::new);
        KeyMappingHelper.registerKeyMapping(BATTLE_KEY);
        ClientHotbarScrollEvents.ALLOW.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
        ClientHotbarScrollEvents.ALLOW.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
        ClientHotbarScrollEvents.ALLOW.register(EARLY, (inventory, current, next, horizontal, vertical) ->
            !(vertical != 0 && Minecraft.getInstance().hasAltDown() && !PotionPouch.held(inventory.player).isEmpty()
                && cycle(-1, vertical < 0)));
        ClientHotbarScrollEvents.ALLOW.register(LATE, (inventory, current, next, horizontal, vertical) ->
            !(vertical != 0 && Minecraft.getInstance().hasAltDown() && !PotionPouch.find(inventory.player).isEmpty()
                && cycle(-1, vertical < 0)));
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, MeowAlchemy.id("pouch"), g -> hud(g));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) previewTicks = 0;
            else if (previewTicks > 0) previewTicks--;
            while (BATTLE_KEY.consumeClick()) {
                if (client.player != null && !PotionPouch.active(client.player).isEmpty()
                    && ClientPlayNetworking.canSend(PouchNetworking.ToggleBattle.TYPE))
                    ClientPlayNetworking.send(PouchNetworking.ToggleBattle.INSTANCE);
            }
        });
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (stack.is(PotionPouch.PLAN))
                lines.add(Component.translatable("item.meow_alchemy.self_drinking_plan.hint").withStyle(ChatFormatting.GRAY));
            if (PotionPouch.isPouch(stack)) tooltip(stack, lines);
            if (dev.meow.alchemy.flask.AlchemyFlask.isFlask(stack)) {
                int doses = dev.meow.alchemy.flask.AlchemyFlask.doses(stack);
                if (doses > 0) lines.add(Component.translatable("item.meow_alchemy.flask.doses", doses,
                    dev.meow.alchemy.flask.AlchemyFlask.MAX_DOSES).withStyle(ChatFormatting.GRAY));
                else lines.add(Component.translatable("item.meow_alchemy.flask.hint").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    /** Sends a cycle for a pouch: -1 = the one in hand (else the first in the inventory), or an inventory slot. */
    public static boolean cycle(int slot, boolean forward) {
        if (!ClientPlayNetworking.canSend(PouchNetworking.Cycle.TYPE)) return false;
        ClientPlayNetworking.send(new PouchNetworking.Cycle(slot, forward));
        previewTicks = PREVIEW_TICKS;
        return true;
    }

    private static void tooltip(ItemStack pouch, List<Component> lines) {
        lines.add(Component.translatable("item.meow_alchemy.potion_pouch.hint", PotionPouch.slots(pouch)).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.meow_alchemy.potion_pouch.use").withStyle(ChatFormatting.GRAY));
        var bottle = PotionPouch.bottle(pouch, PotionPouch.selected(pouch));
        if (!bottle.isEmpty())
            lines.add(Component.translatable("item.meow_alchemy.potion_pouch.selected", bottle.getHoverName()).withStyle(ChatFormatting.GREEN));
        if (PotionPouch.upgraded(pouch)) {
            lines.add(Component.translatable("item.meow_alchemy.potion_pouch.upgraded").withStyle(ChatFormatting.GOLD));
            if (PotionPouch.settings(pouch).battleOn())
                lines.add(Component.translatable("gui.meow_alchemy.pouch.battle.state.on").withStyle(ChatFormatting.GOLD));
        }
    }

    private static void hud(GuiGraphicsExtractor g) {
        if (!dev.meow.alchemy.AlchemyConfig.local().client.pouchRow) return;
        var client = Minecraft.getInstance();
        if (client.player == null || client.gui.screen() != null) return;
        int center = g.guiWidth() / 2;
        var active = PotionPouch.active(client.player);
        if (!active.isEmpty() && PotionPouch.settings(active).battleOn()) {
            // Battle mode sign left of the hotbar (past the offhand slot when it is shown).
            int x = center - 91 - 22 - (client.player.getOffhandItem().isEmpty() ? 0 : 29), y = g.guiHeight() - 21;
            g.fill(x, y, x + 20, y + 20, 0xA0000000);
            g.outline(x, y, 20, 20, 0xFFE08020);
            if (sword == null) sword = new ItemStack(Items.IRON_SWORD);
            g.item(sword, x + 2, y + 2);
        }
        if (previewTicks == 0) return;
        var pouch = PotionPouch.find(client.player);
        if (pouch.isEmpty()) return;
        var items = PotionPouch.contents(pouch);
        int selected = PotionPouch.selected(pouch);
        int width = items.size() * 20, left = center - width / 2, y = g.guiHeight() - 92;
        for (int i = 0; i < items.size(); i++) {
            int x = left + i * 20;
            g.fill(x, y, x + 20, y + 20, 0x90000000);
            if (!items.get(i).isEmpty()) g.item(items.get(i), x + 2, y + 2);
            if (i == selected) g.outline(x, y, 20, 20, 0xFFF2C94C);
        }
        var bottle = items.get(selected);
        if (!bottle.isEmpty()) g.centeredText(client.font, bottle.getHoverName(), center, y - 11, 0xFFFFFFFF);
    }
}
