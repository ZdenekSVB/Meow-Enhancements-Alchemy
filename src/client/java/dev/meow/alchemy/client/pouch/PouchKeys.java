package dev.meow.alchemy.client.pouch;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.pouch.PotionPouch;
import dev.meow.alchemy.pouch.PouchNetworking;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * The keys of the pouch's key sets. They live on this computer (config/meow_alchemy_pouch_keys.json),
 * like any other key binding, and are set in the pouch screen: a key with optional Ctrl, Shift and Alt.
 */
public final class PouchKeys {
    public static final int SHIFT = 1, CONTROL = 2, ALT = 4;
    private static final Set<String> MODIFIER_KEYS = Set.of("left.shift", "right.shift", "left.control", "right.control",
        "left.alt", "right.alt", "left.win", "right.win");
    private static final String[] KEYS = new String[PotionPouch.MAX_SETS];
    private static final int[] MODIFIERS = new int[PotionPouch.MAX_SETS];
    private static final Gson GSON = new Gson();

    private PouchKeys() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("meow_alchemy_pouch_keys.json");
    }

    public static void load() {
        try {
            var path = file();
            if (!Files.exists(path)) return;
            var sets = GSON.fromJson(Files.readString(path), JsonObject.class).getAsJsonArray("sets");
            for (int i = 0; i < Math.min(sets.size(), KEYS.length); i++) {
                var set = sets.get(i).getAsJsonObject();
                KEYS[i] = set.has("key") ? set.get("key").getAsString() : null;
                MODIFIERS[i] = set.has("modifiers") ? set.get("modifiers").getAsInt() & 7 : 0;
            }
        } catch (Exception e) {
            MeowAlchemy.LOGGER.warn("Could not read the pouch keys", e);
        }
    }

    private static void save() {
        var sets = new JsonArray();
        for (int i = 0; i < KEYS.length; i++) {
            var set = new JsonObject();
            if (KEYS[i] != null) set.addProperty("key", KEYS[i]);
            set.addProperty("modifiers", MODIFIERS[i]);
            sets.add(set);
        }
        var root = new JsonObject();
        root.add("sets", sets);
        try {
            Files.writeString(file(), GSON.toJson(root));
        } catch (Exception e) {
            MeowAlchemy.LOGGER.warn("Could not save the pouch keys", e);
        }
    }

    public static int modifiers(KeyEvent event) {
        return (event.hasShiftDown() ? SHIFT : 0) | (event.hasControlDown() ? CONTROL : 0) | (event.hasAltDown() ? ALT : 0);
    }

    /** Whether the pressed key is Ctrl, Shift, Alt or Win on its own: the capture waits for the real key. */
    public static boolean isModifier(KeyEvent event) {
        var name = InputConstants.getKey(event).getName();
        return MODIFIER_KEYS.stream().anyMatch(name::endsWith);
    }

    public static void set(int set, KeyEvent event) {
        KEYS[set] = InputConstants.getKey(event).getName();
        MODIFIERS[set] = modifiers(event);
        save();
    }

    public static void clear(int set) {
        KEYS[set] = null;
        MODIFIERS[set] = 0;
        save();
    }

    public static Component describe(int set) {
        if (KEYS[set] == null) return Component.translatable("gui.meow_alchemy.pouch.set.none");
        var text = Component.empty();
        if ((MODIFIERS[set] & CONTROL) != 0) text.append("Ctrl+");
        if ((MODIFIERS[set] & SHIFT) != 0) text.append("Shift+");
        if ((MODIFIERS[set] & ALT) != 0) text.append("Alt+");
        return text.append(InputConstants.getKey(KEYS[set]).getDisplayName());
    }

    /** A key pressed while playing (no screen open): drinks the set it belongs to. */
    public static void onKeyPress(KeyEvent event) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.gui.screen() != null) return;
        var name = InputConstants.getKey(event).getName();
        int modifiers = modifiers(event);
        for (int set = 0; set < KEYS.length; set++) {
            if (!name.equals(KEYS[set]) || modifiers != MODIFIERS[set]) continue;
            if (ClientPlayNetworking.canSend(PouchNetworking.UseSet.TYPE)) ClientPlayNetworking.send(new PouchNetworking.UseSet(set));
            return;
        }
    }
}
