package dev.meow.alchemy.cauldron;

import dev.meow.alchemy.AlchemyBrewing;
import dev.meow.alchemy.AlchemyChain;
import dev.meow.alchemy.MeowAlchemy;
import dev.meow.alchemy.coating.WeaponCoating;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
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
 * The great kettle (item c, "Kotel V-A S-A O-C P-C R-A"; look "Kotel S-A H-A"): four empty cauldrons standing 2×2
 * on campfires merge by themselves, as soon as the last of the eight blocks is placed, into one big kettle over one
 * fire. It holds 9 doses, the liquid rising a step with each; an ingredient thrown in brews all of them by the
 * stand's recipes, 60 s over the fire or 40 s when it was built from four soul campfires. The doses stay in the
 * kettle and are taken out with glass bottles. Broken, it falls back to four cauldrons on four campfires.
 */
public final class GreatKettle {
    public static final int MAX_DOSES = 9;
    /** Defaults; the times in force come from {@link dev.meow.alchemy.AlchemyConfig}. */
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
    private static final ResourceKey<Block> FIRE_KEY = ResourceKey.create(Registries.BLOCK, MeowAlchemy.id("great_kettle_fire"));
    public static final GreatKettleFireBlock FIRE = Registry.register(BuiltInRegistries.BLOCK, FIRE_KEY,
        new GreatKettleFireBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.PODZOL)
            .strength(2.0F).sound(net.minecraft.world.level.block.sounds.BlockSoundSets.WOOD).noOcclusion()
            .lightLevel(state -> !state.getValue(GreatKettleFireBlock.LIT) ? 0 : state.getValue(GreatKettleFireBlock.SOUL) ? 10 : 15)
            .setId(FIRE_KEY)));

    private GreatKettle() {}

    public static void init() {
        // A 2×2 built before this version, or by other means than placing blocks: a click with an empty hand merges it.
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
            hand == InteractionHand.MAIN_HAND && !player.isSpectator()
                && player.getMainHandItem().isEmpty() && merge(level, hit.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
    }

    /** A block was just placed at pos (see BlockItemMixin): a cauldron or a campfire may complete a kettle. */
    public static void placed(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;
        if (state.is(Blocks.CAULDRON)) merge(level, pos);
        else if (state.getBlock() instanceof CampfireBlock) merge(level, pos.above());
    }

    /** Merges the 2×2 of empty cauldrons on campfires that the cauldron at pos belongs to: the cauldrons become the kettle, the campfires its fire. */
    public static boolean merge(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.CAULDRON)) return false;
        for (var corner : Part.values()) {
            var master = corner.master(pos);
            if (!canMerge(level, master)) continue;
            if (!level.isClientSide()) {
                boolean lit = true;
                for (var part : Part.values()) lit &= CampfireBlock.isLitCampfire(level.getBlockState(master.offset(part.dx, -1, part.dz)));
                for (var part : Part.values()) {
                    var at = master.offset(part.dx, 0, part.dz);
                    boolean soul = level.getBlockState(at.below()).is(Blocks.SOUL_CAMPFIRE);
                    level.setBlock(at.below(), FIRE.defaultBlockState().setValue(GreatKettleFireBlock.PART, part)
                        .setValue(GreatKettleFireBlock.LIT, lit).setValue(GreatKettleFireBlock.SOUL, soul), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    level.setBlock(at, BLOCK.defaultBlockState().setValue(GreatKettleBlock.PART, part), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                for (var part : Part.values()) {
                    var at = master.offset(part.dx, 0, part.dz);
                    level.updateNeighborsAt(at, BLOCK);
                    level.updateNeighborsAt(at.below(), FIRE);
                }
                level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.8F);
                level.gameEvent(null, GameEvent.BLOCK_CHANGE, pos);
            }
            return true;
        }
        return false;
    }

    /** A kettle merged before it had its own fire still stands on four campfires: they become its fire. */
    static void ensureFire(Level level, BlockPos master) {
        if (level.getBlockState(master.below()).is(FIRE)) return;
        boolean lit = true;
        for (var part : Part.values()) {
            var below = level.getBlockState(master.offset(part.dx, -1, part.dz));
            if (!(below.getBlock() instanceof CampfireBlock)) return;
            lit &= CampfireBlock.isLitCampfire(below);
        }
        for (var part : Part.values()) {
            var at = master.offset(part.dx, -1, part.dz);
            boolean soul = level.getBlockState(at).is(Blocks.SOUL_CAMPFIRE);
            level.setBlock(at, FIRE.defaultBlockState().setValue(GreatKettleFireBlock.PART, part)
                .setValue(GreatKettleFireBlock.LIT, lit).setValue(GreatKettleFireBlock.SOUL, soul), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** Lights or puts out the whole fire that the quarter at firePos belongs to. */
    public static void setLit(Level level, BlockPos firePos, boolean lit) {
        var state = level.getBlockState(firePos);
        if (!state.is(FIRE)) return;
        var master = state.getValue(GreatKettleFireBlock.PART).master(firePos);
        for (var part : Part.values()) {
            var at = master.offset(part.dx, 0, part.dz);
            var quarter = level.getBlockState(at);
            if (quarter.is(FIRE)) level.setBlock(at, quarter.setValue(GreatKettleFireBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private static boolean canMerge(BlockGetter level, BlockPos master) {
        for (var part : Part.values()) {
            var at = master.offset(part.dx, 0, part.dz);
            if (!level.getBlockState(at).is(Blocks.CAULDRON) || !(level.getBlockState(at.below()).getBlock() instanceof CampfireBlock))
                return false;
        }
        return true;
    }

    /** How long a brew takes over the kettle's fire, or 0 while it is out (the brew waits). */
    public static int brewTicks(BlockGetter level, BlockPos master) {
        boolean soul = true;
        for (var part : Part.values()) {
            var below = level.getBlockState(master.offset(part.dx, -1, part.dz));
            if (!below.is(FIRE) || !below.getValue(GreatKettleFireBlock.LIT)) return 0;
            soul &= below.getValue(GreatKettleFireBlock.SOUL);
        }
        var settings = dev.meow.alchemy.AlchemyConfig.gameplay();
        return 20 * (soul ? settings.soulKettleBrewSeconds : settings.kettleBrewSeconds);
    }

    public static GreatKettleBlockEntity kettle(BlockGetter level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!state.is(BLOCK)) return null;
        return level.getBlockEntity(state.getValue(GreatKettleBlock.PART).master(pos)) instanceof GreatKettleBlockEntity kettle ? kettle : null;
    }

    /** The liquid rises a step with each dose ("H-A"). */
    public static int fillLevel(int doses) { return doses; }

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
        var container = kettle.container();
        if (!container.isEmpty()) {
            // P2-C: a cooked meal is taken out a serving at a time with its container (a bowl, a bottle, a pumpkin).
            if (stack.is(container.getItem())) {
                if (level.isClientSide()) return InteractionResult.SUCCESS;
                swap(player, hand, stack, liquid.copyWithCount(1));
                kettle.set(liquid, doses - 1);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8F, 0.8F);
                level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                return InteractionResult.SUCCESS;
            }
            if (!bucket && !bottle && !potion && !WeaponCoating.coatable(stack)) return InteractionResult.TRY_WITH_EMPTY_HAND;
            tell(player, "block.meow_alchemy.great_kettle.meal");
            return InteractionResult.FAIL;
        }
        boolean weapon = WeaponCoating.coatable(stack) && doses > 0 && WeaponCoating.coatsWith(liquid.get(DataComponents.POTION_CONTENTS));
        if (!bucket && !bottle && !potion && !weapon) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (kettle.brewing()) {
            tell(player, "block.meow_alchemy.great_kettle.brewing");
            return InteractionResult.FAIL;
        }
        if (!kettle.gathered().isEmpty()) {
            tell(player, "block.meow_alchemy.great_kettle.gathering");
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

    /** An empty hand fishes the gathered ingredients of a meal back out of the kettle (P2-C). */
    public static InteractionResult useEmpty(Level level, BlockPos pos, Player player) {
        var kettle = kettle(level, pos);
        if (kettle == null || kettle.gathered().isEmpty() || kettle.brewing()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        for (var stack : kettle.takeGathered()) player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.4F);
        return InteractionResult.SUCCESS;
    }

    /**
     * The gathered ingredients make a meal (P2-C): it starts cooking as soon as they fill one recipe for every serving
     * and could become nothing else, or after a moment without a new ingredient when a larger recipe could still grow
     * from them. Gathered ingredients that no recipe takes any more (after a /reload) are thrown back out.
     */
    static void settle(ServerLevel level, GreatKettleBlockEntity kettle) {
        var meals = dev.meow.alchemy.compat.KettleCooking.meals(level);
        var gathered = kettle.gathered();
        int servings = kettle.doses();
        var candidates = dev.meow.alchemy.compat.KettleCooking.candidates(meals, gathered, servings);
        var pos = kettle.getBlockPos();
        if (candidates.isEmpty() || !isWater(kettle.liquid())) {
            for (var stack : kettle.takeGathered()) net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 1, pos.getY() + 1.2, pos.getZ() + 1, stack);
            return;
        }
        kettle.setTarget(candidates.size() == 1 ? candidates.getFirst().result() : ItemStack.EMPTY);
        boolean settled = candidates.size() == 1
            || level.getGameTime() - kettle.lastGathered() >= dev.meow.alchemy.compat.KettleCooking.SETTLE_TICKS;
        if (!settled) return;
        for (var meal : candidates) {
            if (!dev.meow.alchemy.compat.KettleCooking.complete(meal, gathered, servings)) continue;
            // What the ingredients leave behind (the bucket of the milk) comes back out over the rim.
            for (var stack : gathered) {
                var rest = stack.getCraftingRemainder();
                if (rest == null) continue;
                var back = rest.create();
                back.setCount(back.getCount() * stack.getCount());
                net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 1, pos.getY() + 1.2, pos.getZ() + 1, back);
            }
            kettle.startCooking(meal);
            level.playSound(null, pos.offset(1, 0, 1), SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.7F, 0.9F);
            return;
        }
    }

    /** Ticks an idle kettle gives the ingredients waiting in it to start the next brew before the useless ones are thrown out. */
    public static final int WAIT_TICKS = 10;
    private static final String QUEUED = "meow_alchemy.kettle_queued", REJECTED = "meow_alchemy.kettle_rejected";

    /**
     * An item thrown into the kettle ("Info N-C"): one of it starts a brew when the stand would brew it with what is
     * inside. While the kettle brews, a brewing ingredient waits on the surface and goes in by itself once the brew
     * is done; anything that brews nothing is thrown back out and the thrower is told why.
     */
    public static void ingredientIn(Level level, BlockPos pos, ItemEntity item) {
        if (!(level instanceof ServerLevel server) || item.isRemoved() || item.entityTags().contains(REJECTED)) return;
        var kettle = kettle(level, pos);
        if (kettle == null) return;
        var stack = item.getItem();
        if (kettle.doses() == 0) {
            reject(server, kettle, item, "block.meow_alchemy.great_kettle.empty");
            return;
        }
        if (!kettle.container().isEmpty()) {
            reject(server, kettle, item, "block.meow_alchemy.great_kettle.meal");
            return;
        }
        // P2-C: with Farmer's Delight, ingredients of its cooking pot's meals are gathered on plain water.
        var meals = isWater(kettle.liquid()) ? dev.meow.alchemy.compat.KettleCooking.meals(server) : java.util.List.<dev.meow.alchemy.compat.KettleCooking.Meal>of();
        boolean food = dev.meow.alchemy.compat.KettleCooking.ingredient(meals, stack);
        boolean reagent = AlchemyChain.reagents(server).contains(stack.getItem());
        if (!reagent && !food) {
            reject(server, kettle, item, "block.meow_alchemy.great_kettle.nothing");
            return;
        }
        if (kettle.brewing()) {
            if (item.addTag(QUEUED) && item.getOwner() instanceof ServerPlayer player)
                player.sendOverlayMessage(Component.translatable("block.meow_alchemy.great_kettle.queued"));
            return;
        }
        var result = kettle.gathered().isEmpty() && reagent ? AlchemyBrewing.result(server, null, kettle.liquid(), stack.copyWithCount(1)) : null;
        if (food && (result == null || result.isEmpty())) {
            // One ingredient for every serving of the meal: as many as still fit go in, the rest waits or is thrown out.
            int fit = dev.meow.alchemy.compat.KettleCooking.accepts(meals, kettle.gathered(), stack, kettle.doses());
            if (fit == 0) {
                if (kettle.idleTicks() >= WAIT_TICKS) reject(server, kettle, item, kettle.gathered().isEmpty()
                    ? "block.meow_alchemy.great_kettle.nothing" : "block.meow_alchemy.great_kettle.no_meal");
                return;
            }
            kettle.gather(stack.copyWithCount(fit));
            stack.shrink(fit);
            if (stack.isEmpty()) item.discard();
            else item.setItem(stack);
            level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4F, 1.4F);
            return;
        }
        if (result == null || result.isEmpty()) {
            // Another ingredient waiting here may brew first and make this one fit: only then is it thrown out.
            if (kettle.idleTicks() >= WAIT_TICKS) reject(server, kettle, item, "block.meow_alchemy.great_kettle.nothing");
            return;
        }
        kettle.startBrew(stack.copyWithCount(1), result);
        stack.shrink(1);
        if (stack.isEmpty()) item.discard();
        else item.setItem(stack);
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.2F);
    }

    /** Throws the item up and out over the rim, away from the kettle's middle, with a puff, and tells the thrower why. */
    private static void reject(ServerLevel level, GreatKettleBlockEntity kettle, ItemEntity item, String why) {
        item.addTag(REJECTED);
        var middle = kettle.getBlockPos();
        double dx = item.getX() - (middle.getX() + 1), dz = item.getZ() - (middle.getZ() + 1);
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 0.05) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            dx = Math.cos(angle);
            dz = Math.sin(angle);
            length = 1;
        }
        item.setDeltaMovement(dx / length * 0.14, 0.55, dz / length * 0.14);
        item.setPickUpDelay(10);
        level.sendParticles(ParticleTypes.POOF, item.getX(), item.getY() + 0.2, item.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
        level.playSound(null, item.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
        if (item.getOwner() instanceof ServerPlayer player && player.distanceToSqr(item) < 32 * 32)
            player.sendOverlayMessage(Component.translatable(why));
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
