package dev.meow.alchemy.cauldron;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One quarter of the great kettle, standing on its quarter of the fire below. The north-west quarter holds the block
 * entity. Each quarter's model draws its corner of the whole kettle, legs and bottom included (they reach down into
 * the fire's blocks), so the four together are one big cauldron with one liquid surface rising a step for each dose.
 */
public class GreatKettleBlock extends Block implements EntityBlock {
    public static final EnumProperty<GreatKettle.Part> PART = EnumProperty.create("part", GreatKettle.Part.class);
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, GreatKettle.MAX_DOSES);
    public static final BooleanProperty BREWING = BooleanProperty.create("brewing");
    private static final VoxelShape[] SHAPES = new VoxelShape[4];
    private static final VoxelShape INSIDE = Block.box(0, 0, 0, 16, 16, 16);

    static {
        for (var part : GreatKettle.Part.values()) {
            double wallX = part.dx == 0 ? 0 : 12, wallZ = part.dz == 0 ? 0 : 12;
            SHAPES[part.ordinal()] = Shapes.or(Block.box(wallX, 0, 0, wallX + 4, 16, 16), Block.box(0, 0, wallZ, 16, 16, wallZ + 4));
        }
    }

    public GreatKettleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, GreatKettle.Part.NW).setValue(LEVEL, 0).setValue(BREWING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, LEVEL, BREWING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == GreatKettle.Part.NW ? new GreatKettleBlockEntity(pos, state) : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != GreatKettle.BLOCK_ENTITY ? null
            : (BlockEntityTicker<T>) (BlockEntityTicker<GreatKettleBlockEntity>) GreatKettleBlockEntity::serverTick;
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
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        return GreatKettle.use(stack, level, pos, player, hand);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return GreatKettle.useEmpty(level, pos, player);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects) {
        if (entity instanceof ItemEntity item) GreatKettle.ingredientIn(level, pos, item);
    }

    /** When a neighbouring quarter or the fire below is gone, this one falls back to a plain cauldron (the rest follow in turn). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        var part = state.getValue(PART);
        var partner = direction == (part.dx == 0 ? Direction.EAST : Direction.WEST)
            || direction == (part.dz == 0 ? Direction.SOUTH : Direction.NORTH);
        if (partner && !neighborState.is(this) || direction == Direction.DOWN && !neighborState.is(GreatKettle.FIRE))
            return Blocks.CAULDRON.defaultBlockState();
        return state;
    }

    /**
     * "Info I-B": while it brews over a lit fire, bubbles in the colour of what the brew will make rise from the
     * surface; while a brew waits for the fire, smoke rises instead.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int fill = state.getValue(LEVEL);
        if (fill == 0 || !dev.meow.alchemy.AlchemyConfig.local().client.kettleParticles) return;
        double y = pos.getY() + (2 * fill - 4) / 16.0;
        if (state.getValue(BREWING)) {
            var kettle = GreatKettle.kettle(level, pos);
            level.addParticle(ParticleTypes.BUBBLE_POP, x(pos, random), y, z(pos, random), 0, 0.04, 0);
            if (kettle == null) return;
            var color = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | kettle.resultColor());
            for (int i = 0; i < 3; i++) level.addParticle(color, x(pos, random), y + 0.05, z(pos, random), 0, 0, 0);
        } else {
            var kettle = GreatKettle.kettle(level, pos);
            if (kettle == null || !kettle.brewing()) return;
            for (int i = 0; i < 2; i++) level.addParticle(ParticleTypes.SMOKE, x(pos, random), y + 0.05, z(pos, random), 0, 0.03, 0);
        }
    }

    private static double x(BlockPos pos, RandomSource random) { return pos.getX() + 0.15 + random.nextDouble() * 0.7; }

    private static double z(BlockPos pos, RandomSource random) { return pos.getZ() + 0.15 + random.nextDouble() * 0.7; }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(Items.CAULDRON);
    }
}
