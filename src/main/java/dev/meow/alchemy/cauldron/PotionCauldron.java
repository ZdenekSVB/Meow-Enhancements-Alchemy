package dev.meow.alchemy.cauldron;

import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.coating.WeaponCoating;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * The potion cauldron (item c, "Z-A Š-B L-A"): drinkable potions are stored like water in a cauldron, 1 bottle =
 * 1 level, one kind at a time. A glass bottle takes one back, arrows dipped in it become tipped (16 per level),
 * and whoever stands in it has the potion's effects while the cauldron slowly drains (1 level per 30 s).
 * It is a block of its own, so the vanilla water cauldron (and anything other mods do with it) stays untouched.
 */
public final class PotionCauldron {
    public static final int ARROWS_PER_LEVEL = 16;
    public static final int BATH_TICKS_PER_LEVEL = 600;
    /** How long a bath effect lasts; it is refreshed every second while the entity stays in. */
    public static final int BATH_EFFECT_TICKS = 100;
    public static final int WATER_COLOR = -13083194;

    private static final ResourceKey<net.minecraft.world.level.block.Block> KEY =
        ResourceKey.create(Registries.BLOCK, MeowAlchemy.id("potion_cauldron"));
    public static final PotionCauldronBlock BLOCK = Registry.register(BuiltInRegistries.BLOCK, KEY,
        new PotionCauldronBlock(BlockBehaviour.Properties.ofLegacyCopy(Blocks.CAULDRON).setId(KEY)));
    public static final BlockEntityType<PotionCauldronBlockEntity> BLOCK_ENTITY = Registry.register(
        BuiltInRegistries.BLOCK_ENTITY_TYPE, MeowAlchemy.id("potion_cauldron"),
        FabricBlockEntityTypeBuilder.create(PotionCauldronBlockEntity::new, BLOCK).build());

    private PotionCauldron() {}

    public static void init() {
        // A potion that is not water poured into an empty cauldron starts a potion cauldron. Water keeps the
        // vanilla behaviour (it fills a water cauldron), so nothing is changed for it.
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
            player.isSpectator() ? InteractionResult.PASS : startFromEmpty(level, hit.getBlockPos(), player, hand, player.getItemInHand(hand)));
    }

    /** A drinkable potion other than plain water: those are what the cauldron holds. */
    public static boolean storable(ItemStack stack) {
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.POTION) && contents != null && !contents.is(Potions.WATER);
    }

    public static PotionContents contents(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PotionCauldronBlockEntity cauldron ? cauldron.contents() : PotionContents.EMPTY;
    }

    public static int level(BlockState state) {
        return state.is(BLOCK) ? state.getValue(LayeredCauldronBlock.LEVEL) : 0;
    }

    /** Pours a potion into an empty vanilla cauldron, which becomes a potion cauldron with 1 level. */
    public static InteractionResult startFromEmpty(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack) {
        if (!level.getBlockState(pos).is(Blocks.CAULDRON) || !storable(stack)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        level.setBlockAndUpdate(pos, BLOCK.defaultBlockState());
        if (level.getBlockEntity(pos) instanceof PotionCauldronBlockEntity cauldron) cauldron.setContents(contents);
        pourSound(level, pos, player);
        giveBack(player, hand, stack, new ItemStack(Items.GLASS_BOTTLE));
        player.awardStat(Stats.USE_CAULDRON);
        return InteractionResult.SUCCESS;
    }

    /** What clicking the potion cauldron with an item does. */
    public static InteractionResult use(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        var contents = contents(level, pos);
        int fill = level(state);
        if (stack.is(Items.POTION) && stack.has(DataComponents.POTION_CONTENTS)) {
            if (!stack.get(DataComponents.POTION_CONTENTS).equals(contents)) {
                if (player instanceof ServerPlayer server)
                    server.sendOverlayMessage(Component.translatable("block.meow_alchemy.potion_cauldron.other"));
                return InteractionResult.FAIL;
            }
            if (fill >= LayeredCauldronBlock.MAX_FILL_LEVEL) return InteractionResult.FAIL;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            level.setBlockAndUpdate(pos, state.setValue(LayeredCauldronBlock.LEVEL, fill + 1));
            pourSound(level, pos, player);
            giveBack(player, hand, stack, new ItemStack(Items.GLASS_BOTTLE));
            player.awardStat(Stats.USE_CAULDRON);
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.GLASS_BOTTLE)) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            var bottle = new ItemStack(Items.POTION);
            bottle.set(DataComponents.POTION_CONTENTS, contents);
            giveBack(player, hand, stack, bottle);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            player.awardStat(Stats.USE_CAULDRON);
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.ARROW)) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            int count = Math.min(ARROWS_PER_LEVEL, stack.getCount());
            var tipped = new ItemStack(Items.TIPPED_ARROW, count);
            tipped.set(DataComponents.POTION_CONTENTS, contents);
            player.awardStat(Stats.ITEM_USED.get(Items.ARROW));
            if (player.hasInfiniteMaterials()) give(player, tipped);
            else if (count == stack.getCount()) player.setItemInHand(hand, tipped);
            else {
                stack.shrink(count);
                give(player, tipped);
            }
            level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6F, 1.4F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            return InteractionResult.SUCCESS;
        }
        if (WeaponCoating.coatable(stack)) {
            // Item d: a weapon dipped in takes 16 hits of the potion for one level.
            var coated = stack.copy();
            var result = WeaponCoating.apply(coated, contents, WeaponCoating.DIP_HITS);
            if (result == WeaponCoating.Result.OTHER) WeaponCoating.tellOther(player);
            if (result != WeaponCoating.Result.APPLIED) return result == WeaponCoating.Result.NO ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.FAIL;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            player.setItemInHand(hand, coated);
            level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6F, 1.2F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            player.awardStat(Stats.USE_CAULDRON);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /**
     * A living entity standing in the potion: every second its effects are refreshed for a few seconds (instant
     * ones such as healing every 2 seconds), and each tick someone is inside counts towards the next level drained.
     */
    public static void bathe(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level instanceof ServerLevel server) || !(entity instanceof LivingEntity living) || !living.isAlive()) return;
        if (!(level.getBlockEntity(pos) instanceof PotionCauldronBlockEntity cauldron)) return;
        var contents = cauldron.contents();
        if (living.tickCount % 20 == 0) {
            for (var effect : contents.getAllEffects()) {
                var type = effect.getEffect();
                if (type.value().isInstantaneous()) {
                    if (living.tickCount % 40 == 0)
                        type.value().applyInstantaneousEffect(server, null, null, living, effect.getAmplifier(), 1.0);
                } else {
                    living.addEffect(new MobEffectInstance(type, BATH_EFFECT_TICKS, effect.getAmplifier(), true, true));
                }
            }
        }
        if (cauldron.countBathTick(level.getGameTime()) >= 20 * dev.meow.alchemy.AlchemyConfig.gameplay().bathSecondsPerLevel) {
            cauldron.resetBath();
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
        }
    }

    private static void pourSound(Level level, BlockPos pos, Player player) {
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
    }

    /** Swaps one item in hand for the result, as a bottle is swapped at a vanilla cauldron. */
    private static void giveBack(Player player, InteractionHand hand, ItemStack stack, ItemStack result) {
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, result));
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

}
