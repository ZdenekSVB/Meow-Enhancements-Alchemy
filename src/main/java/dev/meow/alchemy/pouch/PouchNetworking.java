package dev.meow.alchemy.pouch;

import dev.meow.alchemy.MeowAlchemy;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;

/** Client → server: Alt + scroll, a set key and the battle key. */
public final class PouchNetworking {
    /** slot = an inventory slot, or -1 for the pouch in hand, else the first in the inventory. */
    public record Cycle(int slot, boolean forward) implements CustomPacketPayload {
        public static final Type<Cycle> TYPE = new Type<>(MeowAlchemy.id("pouch_cycle"));
        static final StreamCodec<ByteBuf, Cycle> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Cycle::slot, ByteBufCodecs.BOOL, Cycle::forward, Cycle::new);
        @Override public Type<Cycle> type() { return TYPE; }
    }

    public record UseSet(int set) implements CustomPacketPayload {
        public static final Type<UseSet> TYPE = new Type<>(MeowAlchemy.id("pouch_use_set"));
        static final StreamCodec<ByteBuf, UseSet> CODEC = ByteBufCodecs.VAR_INT.map(UseSet::new, UseSet::set);
        @Override public Type<UseSet> type() { return TYPE; }
    }

    public record ToggleBattle() implements CustomPacketPayload {
        public static final ToggleBattle INSTANCE = new ToggleBattle();
        public static final Type<ToggleBattle> TYPE = new Type<>(MeowAlchemy.id("pouch_battle"));
        @Override public Type<ToggleBattle> type() { return TYPE; }
    }

    private PouchNetworking() {}

    static void init() {
        PayloadTypeRegistry.serverboundPlay().register(Cycle.TYPE, Cycle.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UseSet.TYPE, UseSet.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleBattle.TYPE, StreamCodec.unit(ToggleBattle.INSTANCE));
        ServerPlayNetworking.registerGlobalReceiver(Cycle.TYPE, (packet, context) -> cycle(context.player(), packet));
        ServerPlayNetworking.registerGlobalReceiver(UseSet.TYPE, (packet, context) -> PouchAutomation.useSet(context.player(), packet.set()));
        ServerPlayNetworking.registerGlobalReceiver(ToggleBattle.TYPE, (packet, context) -> PouchAutomation.toggleBattle(context.player()));
    }

    static void cycle(ServerPlayer player, Cycle packet) {
        var inventory = player.getInventory();
        int slot = packet.slot();
        if (slot != -1 && slot != Inventory.SLOT_OFFHAND && (slot < 0 || slot >= Inventory.INVENTORY_SIZE)) return;
        var pouch = slot == -1 ? (PotionPouch.held(player).isEmpty() ? PotionPouch.find(player) : PotionPouch.held(player))
            : inventory.getItem(slot);
        if (!PotionPouch.cycle(pouch, packet.forward())) return;
        inventory.setChanged();
        // The offhand is absent from most open menus.
        if (pouch == player.getOffhandItem() && player.containerMenu != player.inventoryMenu)
            player.connection.send(inventory.createInventoryUpdatePacket(Inventory.SLOT_OFFHAND));
    }
}
