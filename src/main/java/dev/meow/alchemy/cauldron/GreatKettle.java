package dev.meow.alchemy.cauldron;

import dev.meow.alchemy.AlchemyBrewing;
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
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * The great kettle (item c, "Kotel V-A S-A O-C P-C R-A"): four empty cauldrons standing 2×2 on campfires merge
 * into one big kettle with Shift + click of an empty hand. It holds 9 doses; an ingredient thrown in brews all of
 * them by the stand's recipes, 60 s over campfires or 40 s when all four are soul campfires. The doses stay in
 * the kettle and are taken out with glass bottles. Broken, it falls back to four vanilla cauldrons.
 */
public final class GreatKettle {
    public static final int MAX_DOSES = 9;
    public static final int BREW_TICKS = 1200, SOUL_BREW_TICKS = 800;

    public enum Part implements StringRepresentable {
        NW(0, 0), NE(1, 0), SW(0, 1), SE(1, 1);

        public final int dx, dz;

        Part(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }

        public BlockPos master(BlockPos pos) { return pos.offset(-dx, 0, -dz); }
    }

    private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, MeowAlchemy.id("great_kettle"));
    public static final GreatKettleBlock BLOCK = Registry.register(BuiltInRegistries.BLOCK, KEY,
        new GreatKettleBlock(BlockBehaviour.Properties.ofLegacyCopy(Blocks.CAULDRON).setId(KEY)));
    public static final BlockEntityType<GreatKettleBlockEntity> BLOCK_ENTITY = Registry.register(
        BuiltInRegistries.BLOCK_ENTITY_TYPE, MeowAlchemy.id("great_kettle"),
        FabricBlockEntityTypeBuilder.create(GreatKettleBlockEntity::new, BLOCK).build());

    private GreatKettle() {}

    public static void init() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
            hand == InteractionHand.MAIN_HAND && !player.isSpectator() && player.isSecondaryUseActive()
                && player.getMainHandItem().isEmpty() && merge(level, hit.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
    }

    /** Merges the 2×2 of empty cauldrons on campfires that the cauldron at pos belongs to. */
    public static boolean merge(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.CAULDRON)) return false;
        for (var corner : Part.values()) {
            var master = corner.master(pos);
            if (!canMerge(level, master)) continue;
            if (!level.isClientSide()) {
                for (var part : Part.values())
                    level.setBlock(master.offset(part.dx, 0, part.dz), BLOCK.defaultBlockState().setValue(GreatKettleBlock.PART, part),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                for (var part : Part.values())
                    level.updateNeighborsAt(master.offset(part.dx, 0, part.dz), BLOCK);
                level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.8F);
                level.gameEvent(null, GameEvent.BLOCK_CHANGE, pos);
            }
            return true;
        }
        return false;
    }

    private static boolean canMerge(BlockGetter level, BlockPos master) {
        for (var part : Part.values()) {
            var at = master.offset(part.dx, 0, part.dz);
            if (!level.getBlockState(at).is(Blocks.CAULDRON) || !(level.getBlockState(at.below()).getBlock() instanceof CampfireBlock))
                return false;
        }
        return true;
    }

    /** How long a brew takes over the four campfires, or 0 when one of them is out (the brew waits). */
    public static int brewTicks(BlockGetter level, BlockPos master) {
        boolean soul = true;
        for (var part : Part.values()) {
            var below = level.getBlockState(master.offset(part.dx, -1, part.dz));
            if (!CampfireBlock.isLitCampfire(below)) return 0;
            soul &= below.is(Blocks.SOUL_CAMPFIRE);
        }
        return soul ? SOUL_BREW_TICKS : BREW_TICKS;
    }

    public static GreatKettleBlockEntity kettle(BlockGetter level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!state.is(BLOCK)) return null;
        return level.getBlockEntity(state.getValue(GreatKettleBlock.PART).master(pos)) instanceof GreatKettleBlockEntity kettle ? kettle : null;
    }

    public static int fillLevel(int doses) { return (doses + 2) / 3; }

    private static boolean isWater(ItemStack liquid) {
        var contents = liquid.get(DataComponents.POTION_CONTENTS);
        return liquid.is(Items.POTION) && contents != null && contents.is(Potions.WATER);
    }

    private static boolean isPotion(ItemStack stack) {
        return (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION))
            && stack.has(DataComponents.POTION_CONTENTS);
    }

    /** Clicking any part of the kettle with an item: water in, bottles of the same potion in, glass bottles out. */
    public static InteractionResult use(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand) {
        var kettle = kettle(level, pos);
        if (kettle == null) return InteractionResult.TRY_WITH_EMPTY_HAND;
        boolean bucket = stack.is(Items.WATER_BUCKET), bottle = stack.is(Items.GLASS_BOTTLE), potion = isPotion(stack);
        int doses = kettle.doses();
        var liquid = kettle.liquid();
        boolean weapon = WeaponCoating.coatable(stack) && doses > 0 && WeaponCoating.coatsWith(liquid.get(DataComponents.POTION_CONTENTS));
        if (!bucket && !bottle && !potion && !weapon) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (kettle.brewing()) {
            tell(player, "block.meow_alchemy.great_kettle.brewing");
            return InteractionResult.FAIL;
        }
        if (weapon) {
            // Item d: a weapon dipped in takes 16 hits of the potion for one dose.
            var coated = stack.copy();
            var result = WeaponCoating.apply(coated, liquid.get(DataComponents.POTION_CONTENTS), WeaponCoating.DIP_HITS);
            if (result == WeaponCoating.Result.OTHER) WeaponCoating.tellOther(player);
            if (result != WeaponCoating.Result.APPLIED) return InteractionResult.FAIL;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            player.setItemInHand(hand, coated);
            kettle.set(liquid, doses - 1);
            level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6F, 1.2F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
            player.awardStat(Stats.USE_CAULDRON);
            return InteractionResult.SUCCESS;
        }
        if (bucket) {
            if (doses > 0 && !isWater(liquid) || doses > MAX_DOSES - 3) return InteractionResult.FAIL;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            kettle.set(PotionContents.createItemStack(Items.POTION, Potions.WATER), doses + 3);
            swap(player, hand, stack, new ItemStack(Items.BUCKET));
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
            return InteractionResult.SUCCESS;
        }
        if (potion) {
            if (doses > 0 && !ItemStack.isSameItemSameComponents(stack, liquid)) {
                tell(player, "block.meow_alchemy.great_kettle.other");
                return InteractionResult.FAIL;
            }
            if (doses >= MAX_DOSES) return InteractionResult.FAIL;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            kettle.set(stack.copyWithCount(1), doses + 1);
            swap(player, hand, stack, new ItemStack(Items.GLASS_BOTTLE));
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
            return InteractionResult.SUCCESS;
        }
        if (doses == 0) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        swap(player, hand, stack, liquid.copyWithCount(1));
        kettle.set(liquid, doses - 1);
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        return InteractionResult.SUCCESS;
    }

    /** An item thrown into the kettle: one of it starts a brew when the stand would brew it with what is inside. */
    public static void ingredientIn(Level level, BlockPos pos, ItemEntity item) {
        if (!(level instanceof ServerLevel server) || item.isRemoved()) return;
        var kettle = kettle(level, pos);
        if (kettle == null || kettle.doses() == 0 || kettle.brewing()) return;
        var stack = item.getItem();
        if (AlchemyBrewing.result(server, null, kettle.liquid(), stack.copyWithCount(1)) == null) return;
        kettle.startBrew(stack.copyWithCount(1));
        stack.shrink(1);
        if (stack.isEmpty()) item.discard();
        else item.setItem(stack);
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.2F);
    }

    /** The brew is done: every dose becomes what the stand would make of one bottle. */
    static ItemStack brewResult(ServerLevel level, ItemStack liquid, ItemStack ingredient) {
        return AlchemyBrewing.result(level, null, liquid, ingredient);
    }

    private static void tell(Player player, String key) {
        if (player instanceof ServerPlayer server) server.sendOverlayMessage(Component.translatable(key));
    }

    private static void swap(Player player, InteractionHand hand, ItemStack stack, ItemStack result) {
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        player.awardStat(Stats.USE_CAULDRON);
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, result));
    }
}
