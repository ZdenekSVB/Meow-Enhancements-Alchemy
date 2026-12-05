package dev.meow.alchemy.flask;

import com.mojang.serialization.Codec;
import dev.meow.alchemy.MeowAlchemy;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.Level;

/**
 * The flask (look "C · hranatá se stupnicí"): 3 doses of one drinkable potion. It is brewed whole in the stand,
 * a bottle of the same potion clicked onto it adds a dose, and an empty one fills with water at a water source.
 */
public final class AlchemyFlask {
    public static final int MAX_DOSES = 3;
    public static final DataComponentType<Integer> DOSES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        MeowAlchemy.id("flask_doses"), DataComponentType.<Integer>builder()
            .persistent(Codec.intRange(0, MAX_DOSES)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final FlaskItem ITEM = Registry.register(BuiltInRegistries.ITEM, MeowAlchemy.id("flask"),
        new FlaskItem(new net.minecraft.world.item.Item.Properties().setId(ResourceKey.create(Registries.ITEM, MeowAlchemy.id("flask")))
            .stacksTo(1).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK)));

    private AlchemyFlask() {}

    public static void init() {}

    public static boolean isFlask(ItemStack stack) { return stack.is(ITEM); }

    public static int doses(ItemStack flask) {
        return isFlask(flask) && flask.has(DataComponents.POTION_CONTENTS) ? flask.getOrDefault(DOSES, 0) : 0;
    }

    public static PotionContents contents(ItemStack flask) { return flask.get(DataComponents.POTION_CONTENTS); }

    /** Sets the potion and the number of doses; 0 doses empties the flask. */
    public static void fill(ItemStack flask, PotionContents contents, int doses) {
        if (doses <= 0 || contents == null) {
            flask.remove(DataComponents.POTION_CONTENTS);
            flask.remove(DOSES);
            return;
        }
        flask.set(DataComponents.POTION_CONTENTS, contents);
        flask.set(DOSES, Math.min(doses, MAX_DOSES));
    }

    /** One dose as an ordinary bottle, for drinking and brewing. */
    public static ItemStack asBottle(ItemStack flask) {
        var contents = contents(flask);
        if (contents == null) return ItemStack.EMPTY;
        var bottle = new ItemStack(Items.POTION);
        bottle.set(DataComponents.POTION_CONTENTS, contents);
        return bottle;
    }

    /** Whether a bottle can be poured in: a drinkable potion, the same one as inside, and room for a dose. */
    public static boolean canPour(ItemStack flask, ItemStack bottle) {
        if (!isFlask(flask) || !bottle.is(Items.POTION) || !bottle.has(DataComponents.POTION_CONTENTS)) return false;
        int doses = doses(flask);
        return doses == 0 || doses < MAX_DOSES && bottle.get(DataComponents.POTION_CONTENTS).equals(contents(flask));
    }

    /** Pours one bottle in. The bottle itself is not touched. */
    public static boolean pour(ItemStack flask, ItemStack bottle) {
        if (!canPour(flask, bottle)) return false;
        fill(flask, bottle.get(DataComponents.POTION_CONTENTS), doses(flask) + 1);
        return true;
    }

    /** Drinks one dose exactly as a bottle would be drunk. In creative the dose stays, as with any potion. */
    public static boolean drink(Level level, Player player, ItemStack flask) {
        if (level.isClientSide() || doses(flask) == 0) return false;
        asBottle(flask).finishUsingItem(level, player);
        if (!player.hasInfiniteMaterials()) fill(flask, contents(flask), doses(flask) - 1);
        return true;
    }
}
