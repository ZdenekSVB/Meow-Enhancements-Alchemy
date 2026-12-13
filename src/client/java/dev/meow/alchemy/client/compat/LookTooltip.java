package dev.meow.alchemy.client.compat;

import dev.meow.alchemy.animal.AnimalForms;
import dev.meow.alchemy.cauldron.GreatKettle;
import dev.meow.alchemy.cauldron.GreatKettleBlockEntity;
import dev.meow.alchemy.cauldron.GreatKettleFireBlock;
import dev.meow.alchemy.cauldron.PotionCauldronBlockEntity;
import dev.meow.alchemy.censer.Censer;
import dev.meow.alchemy.censer.CenserBlock;
import dev.meow.alchemy.censer.CenserBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What Jade and WTHIT show under the great kettle, a potion cauldron, the censer and a transformed body (Standard
 * 3.7, S1-A). Everything here is already known on the client (the block entities and the form attachment are synced),
 * so both mods simply add these lines: the main fact grey, details dark grey, effects dark aqua after "✦ ", 4 lines at most.
 */
public final class LookTooltip {
    private static final int MAX_LINES = 4;

    private LookTooltip() {}

    public static List<Component> block(Level level, BlockPos pos, BlockState state) {
        if (level == null) return List.of();
        if (state.is(GreatKettle.BLOCK)) return kettle(level, GreatKettle.kettle(level, pos), pos);
        if (state.is(GreatKettle.FIRE)) return kettle(level, GreatKettle.kettle(level, pos.above()), pos.above());
        var entity = level.getBlockEntity(pos);
        if (entity instanceof PotionCauldronBlockEntity cauldron) return cauldron(cauldron, state);
        if (entity instanceof CenserBlockEntity censer) return censer(censer, state);
        return List.of();
    }

    public static List<Component> entity(Entity entity) {
        var form = entity.getAttached(AnimalForms.FORM);
        if (form == null) return List.of();
        return List.of(aqua(Component.translatable("meow_alchemy.look.form", form.type.getDescription())));
    }

    private static List<Component> kettle(Level level, GreatKettleBlockEntity kettle, BlockPos at) {
        if (kettle == null) return List.of();
        var lines = new ArrayList<Component>();
        if (kettle.doses() == 0) lines.add(gray(Component.translatable("meow_alchemy.look.kettle.empty")));
        else lines.add(gray(Component.translatable("meow_alchemy.look.kettle.liquid", liquidName(kettle.liquid()), kettle.doses(), GreatKettle.MAX_DOSES)));
        boolean lit = GreatKettle.brewTicks(level, kettle.getBlockPos()) > 0;
        if (!kettle.container().isEmpty())
            lines.add(dark(Component.translatable("meow_alchemy.look.kettle.serve", kettle.container().getHoverName())));
        if (!kettle.brewing() && !kettle.gathered().isEmpty()) {
            // P2-C: the ingredients of a meal gathered so far, and the meal when they can become only one.
            if (!kettle.target().isEmpty()) lines.add(dark(Component.translatable("meow_alchemy.look.kettle.meal", kettle.target().getHoverName())));
            var list = Component.empty();
            for (int i = 0; i < kettle.gathered().size(); i++) {
                var stack = kettle.gathered().get(i);
                if (i > 0) list.append(", ");
                list.append(Component.literal(stack.getCount() + "× ")).append(stack.getHoverName());
            }
            lines.add(dark(Component.translatable("meow_alchemy.look.kettle.gathered", list)));
        }
        if (kettle.brewing()) {
            var ingredient = kettle.ingredient().getHoverName();
            lines.add(dark(lit
                ? Component.translatable("meow_alchemy.look.kettle.brewing", ingredient, time(kettle.brewLeft()))
                : Component.translatable("meow_alchemy.look.kettle.waiting", ingredient)));
        } else if (!lit) {
            lines.add(dark(Component.translatable("meow_alchemy.look.kettle.fire_out")));
        } else if (soulFire(level, kettle.getBlockPos())) {
            lines.add(dark(Component.translatable("meow_alchemy.look.kettle.soul_fire")));
        }
        return lines;
    }

    private static boolean soulFire(Level level, BlockPos master) {
        var below = level.getBlockState(master.below());
        return below.is(GreatKettle.FIRE) && below.getValue(GreatKettleFireBlock.SOUL);
    }

    private static List<Component> cauldron(PotionCauldronBlockEntity cauldron, BlockState state) {
        var contents = cauldron.contents();
        if (contents.equals(PotionContents.EMPTY)) return List.of();
        var lines = new ArrayList<Component>();
        int fill = state.hasProperty(LayeredCauldronBlock.LEVEL) ? state.getValue(LayeredCauldronBlock.LEVEL) : 0;
        lines.add(gray(Component.translatable("meow_alchemy.look.cauldron", potionName(contents), fill, LayeredCauldronBlock.MAX_FILL_LEVEL)));
        effects(contents, lines, true);
        return lines;
    }

    private static List<Component> censer(CenserBlockEntity censer, BlockState state) {
        var lines = new ArrayList<Component>();
        int slot = censer.currentSlot();
        String status;
        if (state.getValue(CenserBlock.POWERED)) status = "stopped";
        else if (slot < 0) status = "no_potion";
        else if (censer.state().fuel() == 0 && !Censer.isFuel(censer.getItem(Censer.FUEL_SLOT))) status = "no_fuel";
        else status = "smoking";
        // The bottles and fuel themselves are listed by Jade and WTHIT (container contents), so they are not repeated here.
        lines.add(gray(Component.translatable("gui.meow_alchemy.censer.status." + status)));
        if (slot >= 0) {
            lines.add(dark(Component.translatable("meow_alchemy.look.censer.range", Censer.RANGES[censer.state().range()])));
            var contents = censer.getItem(slot).get(DataComponents.POTION_CONTENTS);
            if (contents != null) effects(contents, lines, false);
        }
        return lines;
    }

    /** The potion's effects, one line each, while there is room; with the time only where it is the time a bath gives (the censer doses differently). */
    private static void effects(PotionContents contents, List<Component> lines, boolean withTime) {
        for (var effect : contents.getAllEffects()) {
            if (lines.size() >= MAX_LINES) return;
            MutableComponent name = Component.translatable(effect.getDescriptionId());
            if (effect.getAmplifier() > 0) name.append(" ").append(Component.translatable("enchantment.level." + (effect.getAmplifier() + 1)));
            if (withTime && !effect.getEffect().value().isInstantaneous())
                name.append(" · ").append(MobEffectUtil.formatDuration(effect, 1F, 20F));
            lines.add(aqua(name));
        }
    }

    private static Component liquidName(ItemStack liquid) {
        var contents = liquid.get(DataComponents.POTION_CONTENTS);
        if (contents != null && contents.is(Potions.WATER)) return Component.translatable("block.minecraft.water");
        return liquid.getHoverName();
    }

    private static Component potionName(PotionContents contents) {
        var bottle = new ItemStack(Items.POTION);
        bottle.set(DataComponents.POTION_CONTENTS, contents);
        return bottle.getHoverName();
    }

    /** Ticks as m:ss, rounded up. */
    static String time(int ticks) {
        int seconds = (ticks + 19) / 20;
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    private static MutableComponent gray(Component text) { return text.copy().withStyle(ChatFormatting.GRAY); }

    private static MutableComponent dark(Component text) { return text.copy().withStyle(ChatFormatting.DARK_GRAY); }

    private static MutableComponent aqua(Component text) { return Component.literal("✦ ").append(text).withStyle(ChatFormatting.DARK_AQUA); }
}
