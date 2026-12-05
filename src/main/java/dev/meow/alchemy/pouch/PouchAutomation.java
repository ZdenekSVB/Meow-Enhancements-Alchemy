package dev.meow.alchemy.pouch;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What an upgraded pouch drinks on its own.
 * Rescue: only bottles with a sure moment (low health, burning, drowning, a long fall).
 * Battle: when switched on and you hit or were hit in the last 10 s, keeps the marked effects up.
 * Sets: a key drinks every bottle of the set at once.
 */
public final class PouchAutomation {
    public static final int AUTO_COOLDOWN = 40, SET_COOLDOWN = 20, COMBAT_TICKS = 200, CHECK_EVERY = 5;
    private static final List<Holder<MobEffect>> HEALING = List.of(MobEffects.INSTANT_HEALTH, MobEffects.REGENERATION,
        MobEffects.ABSORPTION, MobEffects.HEALTH_BOOST);
    private static final Map<Player, Integer> LAST_AUTO = new WeakHashMap<>();
    private static final Map<Player, Integer> LAST_SET = new WeakHashMap<>();

    private PouchAutomation() {}

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) {
                if (player.tickCount % CHECK_EVERY == 0 && player.isAlive() && !player.isSpectator()) tick(player);
            }
        });
    }

    static List<MobEffectInstance> effects(ItemStack bottle) {
        var contents = bottle.get(DataComponents.POTION_CONTENTS);
        var list = new ArrayList<MobEffectInstance>();
        if (contents != null) contents.forEachEffect(list::add, 1.0F);
        return list;
    }

    /** Whether a bottle has a sure moment for rescue drinking. */
    public static boolean canRescue(ItemStack bottle) {
        for (var effect : effects(bottle)) {
            var type = effect.getEffect();
            if (HEALING.contains(type) || type.equals(MobEffects.FIRE_RESISTANCE) || type.equals(MobEffects.WATER_BREATHING)
                || type.equals(MobEffects.SLOW_FALLING)) return true;
        }
        return false;
    }

    /** Whether the moment for this bottle has come. */
    static boolean needsRescue(Player player, ItemStack bottle, int threshold) {
        for (var effect : effects(bottle)) {
            var type = effect.getEffect();
            boolean missing = type.value().isInstantaneous() || !player.hasEffect(type);
            if (!missing) continue;
            if (HEALING.contains(type) && player.getHealth() <= threshold) return true;
            if (type.equals(MobEffects.FIRE_RESISTANCE) && (player.isOnFire() || player.isInLava())) return true;
            if (type.equals(MobEffects.WATER_BREATHING) && player.isUnderWater()
                && player.getAirSupply() < player.getMaxAirSupply() / 3) return true;
            if (type.equals(MobEffects.SLOW_FALLING) && player.fallDistance > 5 && !player.onGround() && !player.isInWater()
                && !player.isFallFlying()) return true;
        }
        return false;
    }

    public static boolean inCombat(Player player) {
        int now = player.tickCount;
        int hurt = player.getLastHurtByMobTimestamp(), hit = player.getLastHurtMobTimestamp();
        return hurt > 0 && now - hurt <= COMBAT_TICKS || hit > 0 && now - hit <= COMBAT_TICKS;
    }

    /** In battle a bottle is drunk when one of its lasting effects is missing, or (healing) when health is low. */
    static boolean needsInBattle(Player player, ItemStack bottle, int threshold) {
        for (var effect : effects(bottle)) {
            var type = effect.getEffect();
            if (type.value().isInstantaneous()) {
                if (HEALING.contains(type) && player.getHealth() <= threshold) return true;
            } else if (!player.hasEffect(type)) return true;
        }
        return false;
    }

    /** One check of the active pouch; at most one bottle per AUTO_COOLDOWN. */
    public static boolean tick(Player player) {
        var pouch = PotionPouch.active(player);
        if (pouch.isEmpty()) return false;
        Integer last = LAST_AUTO.get(player);
        if (last != null && player.tickCount - last < AUTO_COOLDOWN && player.tickCount >= last) return false;
        var settings = PotionPouch.settings(pouch);
        var items = PotionPouch.contents(pouch);
        for (int slot = 0; slot < items.size(); slot++) {
            var bottle = items.get(slot);
            if (bottle.isEmpty()) continue;
            boolean drink = settings.marked(PotionPouch.RESCUE, slot) && needsRescue(player, bottle, settings.threshold())
                || settings.battleOn() && settings.marked(PotionPouch.BATTLE, slot) && inCombat(player)
                    && needsInBattle(player, bottle, settings.threshold());
            if (drink && PotionPouch.drink(player.level(), player, pouch, slot)) {
                LAST_AUTO.put(player, player.tickCount);
                return true;
            }
        }
        return false;
    }

    /** Drinks every bottle of a key set at once. Returns how many were drunk. */
    public static int useSet(Player player, int set) {
        var pouch = PotionPouch.active(player);
        if (pouch.isEmpty() || set < 0 || set >= PotionPouch.sets(pouch)) return 0;
        Integer last = LAST_SET.get(player);
        if (last != null && player.tickCount - last < SET_COOLDOWN && player.tickCount >= last) return 0;
        var settings = PotionPouch.settings(pouch);
        int drunk = 0;
        for (int slot = 0; slot < PotionPouch.slots(pouch); slot++) {
            if (settings.marked(PotionPouch.FIRST_SET + set, slot) && PotionPouch.drink(player.level(), player, pouch, slot)) drunk++;
        }
        if (drunk > 0) LAST_SET.put(player, player.tickCount);
        return drunk;
    }

    public static void toggleBattle(Player player) {
        var pouch = PotionPouch.active(player);
        if (pouch.isEmpty()) return;
        var settings = PotionPouch.settings(pouch);
        PotionPouch.setSettings(pouch, settings.withBattle(!settings.battleOn()));
        if (player instanceof net.minecraft.server.level.ServerPlayer server) server.sendOverlayMessage(
            net.minecraft.network.chat.Component.translatable(
                settings.battleOn() ? "gui.meow_alchemy.pouch.battle.off" : "gui.meow_alchemy.pouch.battle.on"));
    }
}
