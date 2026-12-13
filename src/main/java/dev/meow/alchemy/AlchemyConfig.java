package dev.meow.alchemy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import io.netty.buffer.ByteBuf;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Settings in config/meow-alchemy.json (Standard 3.6). Gameplay values belong to the server: in singleplayer and LAN
 * the host's own, on a server the server's, sent to each player on joining ({@link Sync}) and after every change.
 * The defaults are the mod's behaviour without any settings.
 */
public final class AlchemyConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("meow-alchemy.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final class Gameplay {
        public int kettleBrewSeconds = 60;
        public int soulKettleBrewSeconds = 40;
        public int chainEasy = 5, chainMedium = 10, chainHard = 15;
        public int coatingSecondsPerHit = 3;
        public int censerFuelMinutes = 4;
        public int bathSecondsPerLevel = 30;
        public boolean playerForms = true;

        void clamp() {
            kettleBrewSeconds = Math.clamp(kettleBrewSeconds, 5, 600);
            soulKettleBrewSeconds = Math.clamp(soulKettleBrewSeconds, 5, 600);
            chainEasy = Math.clamp(chainEasy, 1, 64);
            chainMedium = Math.clamp(chainMedium, 1, 64);
            chainHard = Math.clamp(chainHard, 1, 64);
            coatingSecondsPerHit = Math.clamp(coatingSecondsPerHit, 1, 30);
            censerFuelMinutes = Math.clamp(censerFuelMinutes, 1, 30);
            bathSecondsPerLevel = Math.clamp(bathSecondsPerLevel, 5, 300);
        }

        /** Brews the Chain needs by hand for a potion of this difficulty (0 easy, 1 medium, 2 hard). */
        public int chainBrews(int tier) { return tier <= 0 ? chainEasy : tier == 1 ? chainMedium : chainHard; }

        private static Gameplay of(int kettle, int soul, int easy, int medium, int hard, int coating, int fuel, int bath, boolean forms) {
            var g = new Gameplay();
            g.kettleBrewSeconds = kettle;
            g.soulKettleBrewSeconds = soul;
            g.chainEasy = easy;
            g.chainMedium = medium;
            g.chainHard = hard;
            g.coatingSecondsPerHit = coating;
            g.censerFuelMinutes = fuel;
            g.bathSecondsPerLevel = bath;
            g.playerForms = forms;
            g.clamp();
            return g;
        }

        private record Wire(int kettle, int soul, int easy, int medium, int hard, int coating, int fuel, int bath, boolean forms) {}

        private static final StreamCodec<ByteBuf, Wire> WIRE_A = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Wire::kettle, ByteBufCodecs.VAR_INT, Wire::soul,
            ByteBufCodecs.VAR_INT, Wire::easy, ByteBufCodecs.VAR_INT, Wire::medium, ByteBufCodecs.VAR_INT, Wire::hard,
            ByteBufCodecs.VAR_INT, Wire::coating, ByteBufCodecs.VAR_INT, Wire::fuel, ByteBufCodecs.VAR_INT, Wire::bath,
            (kettle, soul, easy, medium, hard, coating, fuel, bath) -> new Wire(kettle, soul, easy, medium, hard, coating, fuel, bath, true));

        public static final StreamCodec<ByteBuf, Gameplay> CODEC = StreamCodec.composite(
            WIRE_A, g -> new Wire(g.kettleBrewSeconds, g.soulKettleBrewSeconds, g.chainEasy, g.chainMedium, g.chainHard,
                g.coatingSecondsPerHit, g.censerFuelMinutes, g.bathSecondsPerLevel, g.playerForms),
            ByteBufCodecs.BOOL, g -> g.playerForms,
            (w, forms) -> of(w.kettle, w.soul, w.easy, w.medium, w.hard, w.coating, w.fuel, w.bath, forms));
    }

    public static final class Client {
        /** Bubbles, smoke and sparkles over the great kettle. */
        public boolean kettleParticles = true;
        /** The row of the pouch's bottles above the hotbar while picking one. */
        public boolean pouchRow = true;
    }

    public Gameplay gameplay = new Gameplay();
    public Client client = new Client();

    private static AlchemyConfig local = new AlchemyConfig();
    private static Gameplay remote;

    public static AlchemyConfig local() { return local; }

    /** The gameplay values in force: the server's while connected to one, otherwise this game's own. */
    public static Gameplay gameplay() { return remote != null ? remote : local.gameplay; }

    public static void useServerValues(Gameplay values) { remote = values; }

    public static void useOwnValues() { remote = null; }

    static void init() {
        load();
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
            ServerPlayNetworking.send(handler.player, new Sync(local.gameplay)));
    }

    public static void load() {
        if (Files.isRegularFile(FILE)) {
            try (var reader = Files.newBufferedReader(FILE)) {
                var read = GSON.fromJson(reader, AlchemyConfig.class);
                if (read != null) local = read;
            } catch (IOException | JsonParseException e) {
                MeowAlchemy.LOGGER.warn("Could not read Alchemy settings, using defaults", e);
            }
        }
        if (local.gameplay == null) local.gameplay = new Gameplay();
        if (local.client == null) local.client = new Client();
        local.gameplay.clamp();
    }

    public static void save() {
        local.gameplay.clamp();
        try {
            Files.createDirectories(FILE.getParent());
            Path temp = Files.createTempFile(FILE.getParent(), "meow-alchemy-", ".tmp");
            try {
                Files.writeString(temp, GSON.toJson(local));
                Files.move(temp, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            MeowAlchemy.LOGGER.warn("Could not save Alchemy settings", e);
        }
    }

    /** The server's gameplay values, sent when a player joins and whenever they change. */
    public record Sync(Gameplay values) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(MeowAlchemy.id("gameplay_settings"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = Gameplay.CODEC.map(Sync::new, Sync::values);
        @Override public Type<Sync> type() { return TYPE; }
    }
}
