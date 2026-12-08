package com.arsthaumaturgia.critter;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Praecantatio Vis crystal cluster. Thaumaturge only spawns the six primal clusters, so this one is ours.
 */
public class PraecantatioClusterBlock extends Block {
    public static final MapCodec<PraecantatioClusterBlock> CODEC = simpleCodec(PraecantatioClusterBlock::new);
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 3);
    private static final VoxelShape[] SHAPES = {
            Block.box(5, 0, 5, 11, 6, 11),
            Block.box(4, 0, 4, 12, 9, 12),
            Block.box(3, 0, 3, 13, 12, 13),
            Block.box(2, 0, 2, 14, 15, 14)
    };

    public PraecantatioClusterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIZE, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIZE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(SIZE)];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.getBlockState(n).isFaceSturdy(level, n, d.getOpposite())) return true;
        }
        return false;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }
}
