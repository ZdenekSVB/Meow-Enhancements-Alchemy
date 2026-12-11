package dev.meow.alchemy.cauldron;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One quarter of the fire under the great kettle: the four campfires it was built on, now one fire of crossed logs.
 * It also holds the lower part of the kettle (legs and bottom), which its quarter of the kettle above draws.
 * Lit or out for all four together; each quarter remembers whether it was a soul campfire, to give it back.
 */
public class GreatKettleFireBlock extends Block {
    public static final EnumProperty<GreatKettle.Part> PART = GreatKettleBlock.PART;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty SOUL = BooleanProperty.create("soul");
    private static final VoxelShape[] SHAPES = new VoxelShape[4];
    /** Where an item thrown into the kettle lies: on the kettle's bottom, 12 px up. */
    private static final VoxelShape INSIDE = Block.box(0, 12, 0, 16, 16, 16);

    static {
        for (var part : GreatKettle.Part.values()) {
            double wallX = part.dx == 0 ? 0 : 12, wallZ = part.dz == 0 ? 0 : 12;
            SHAPES[part.ordinal()] = Shapes.or(Block.box(0, 0, 0, 16, 12, 16),
                Block.box(wallX, 12, 0, wallX + 4, 16, 16), Block.box(0, 12, wallZ, 16, 16, wallZ + 4));
        }
    }

    public GreatKettleFireBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, GreatKettle.Part.NW).setValue(LIT, true).setValue(SOUL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, LIT, SOUL);
    }

    /** The campfire this quarter was built from. */
    public static BlockState campfire(BlockState state) {
        return (state.getValue(SOUL) ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE).defaultBlockState().setValue(CampfireBlock.LIT, state.getValue(LIT));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART).ordinal()];
    }

    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return INSIDE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects) {
        if (entity instanceof ItemEntity item) GreatKettle.ingredientIn(level, pos.above(), item);
    }

    /** A shovel puts the fire out and flint and steel or a fire charge lights it, as with a campfire; anything else is for the kettle. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        boolean lit = state.getValue(LIT);
        if (lit && stack.is(ItemTags.SHOVELS)) {
            if (!level.isClientSide()) {
                GreatKettle.setLit(level, pos, false);
                level.playSound(null, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 1.0F, 1.0F);
                stack.hurtAndBreak(1, player, hand);
                level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            }
            return InteractionResult.SUCCESS;
        }
        if (!lit && (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE))) {
            if (!level.isClientSide()) {
                GreatKettle.setLit(level, pos, true);
                if (stack.is(Items.FLINT_AND_STEEL)) {
                    level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                    stack.hurtAndBreak(1, player, hand);
                } else {
                    level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                    stack.consume(1, player);
                }
                level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            }
            return InteractionResult.SUCCESS;
        }
        return GreatKettle.use(stack, level, pos.above(), player, hand);
    }

    /** When a neighbouring quarter or the kettle above is gone, this one turns back into its campfire (the rest follow in turn). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        var part = state.getValue(PART);
        var partner = direction == (part.dx == 0 ? Direction.EAST : Direction.WEST)
            || direction == (part.dz == 0 ? Direction.SOUTH : Direction.NORTH);
        if (partner && !neighborState.is(this) || direction == Direction.UP && !neighborState.is(GreatKettle.BLOCK)) return campfire(state);
        return state;
    }

    /** Flames and a little smoke under the kettle, and the campfire's crackle; drawn once for the whole fire. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || state.getValue(PART) != GreatKettle.Part.NW) return;
        if (random.nextInt(10) == 0)
            level.playLocalSound(pos.getX() + 1, pos.getY() + 0.5, pos.getZ() + 1, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS,
                0.5F + random.nextFloat(), random.nextFloat() * 0.7F + 0.6F, false);
        var flame = state.getValue(SOUL) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
        if (random.nextInt(3) == 0)
            level.addParticle(flame, pos.getX() + 0.4 + random.nextDouble() * 1.2, pos.getY() + 0.3, pos.getZ() + 0.4 + random.nextDouble() * 1.2, 0, 0.01, 0);
        if (random.nextInt(4) == 0) {
            // smoke escapes between the legs, out of one of the four sides
            double along = 0.6 + random.nextDouble() * 0.8;
            var side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            double x = pos.getX() + 1 + side.getStepX() * 1.02 + (side.getStepX() == 0 ? along - 1 : 0);
            double z = pos.getZ() + 1 + side.getStepZ() * 1.02 + (side.getStepZ() == 0 ? along - 1 : 0);
            level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 0.5, z, side.getStepX() * 0.02, 0.03, side.getStepZ() * 0.02);
        }
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(state.getValue(SOUL) ? Items.SOUL_CAMPFIRE : Items.CAMPFIRE);
    }
}
