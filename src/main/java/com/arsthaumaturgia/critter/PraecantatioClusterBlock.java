package com.arsthaumaturgia.critter;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Praecantatio Vis crystal cluster. Thaumaturge only spawns the six primal clusters, so this one is ours.
 */
public class PraecantatioClusterBlock extends Block {
    public static final MapCodec<PraecantatioClusterBlock> CODEC = simpleCodec(PraecantatioClusterBlock::new);
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 3);
    /** The way the crystals point, away from the block they grow on. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][];

    static {
        for (int size = 0; size < SHAPES.length; size++) {
            SHAPES[size] = new VoxelShape[Direction.values().length];
            for (Direction facing : Direction.values()) SHAPES[size][facing.ordinal()] = shape(facing, 5 - size, 6 + 3 * size);
        }
    }

    private static VoxelShape shape(Direction facing, int side, int height) {
        int far = 16 - side;
        return switch (facing) {
            case UP -> Block.box(side, 0, side, far, height, far);
            case DOWN -> Block.box(side, 16 - height, side, far, 16, far);
            case NORTH -> Block.box(side, side, 16 - height, far, far, 16);
            case SOUTH -> Block.box(side, side, 0, far, far, height);
            case WEST -> Block.box(16 - height, side, side, 16, far, far);
            case EAST -> Block.box(0, side, side, height, far, far);
        };
    }

    public PraecantatioClusterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIZE, 0).setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIZE, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(SIZE)][state.getValue(FACING).ordinal()];
    }

    /** The cluster pointing the given way, or the state unchanged for a cluster that has no direction. */
    static BlockState turned(BlockState state, Direction facing) {
        return state.hasProperty(FACING) ? state.setValue(FACING, facing) : state;
    }

    private static boolean holds(LevelReader level, BlockPos pos, Direction facing) {
        BlockPos support = pos.relative(facing.getOpposite());
        return level.getBlockState(support).isFaceSturdy(level, support, facing);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return settled(defaultBlockState().setValue(FACING, context.getClickedFace()), context.getLevel(), context.getClickedPos());
    }

    /** Keeps the direction while its support stands, else turns to another block that can hold the cluster. Null without one. */
    private static @Nullable BlockState settled(BlockState state, LevelReader level, BlockPos pos) {
        if (holds(level, pos, state.getValue(FACING))) return state;
        for (Direction facing : Direction.values()) {
            if (holds(level, pos, facing)) return state.setValue(FACING, facing);
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return settled(state, level, pos) != null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BlockState settled = settled(state, level, pos);
        return settled != null ? settled : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
