package com.arsthaumaturgia.summon.rings;

import com.leclowndu93150.thaumaturge.content.infusion.BlockInfusionMatrix;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Rings that hang round a Runic Matrix and repeat its last infusion. The block sits right on top of the matrix and falls off with it. */
public final class InfusionRingsBlock extends BaseEntityBlock {
    private static final MapCodec<InfusionRingsBlock> CODEC = simpleCodec(InfusionRingsBlock::new);
    /** The eye block and the crystal under it. The rings themselves can't be clicked, so the matrix stays in reach of a wand. */
    private static final VoxelShape EYE = box(4, 6, 4, 12, 31, 12);

    public InfusionRingsBlock(Properties properties) {
        super(properties);
    }

    static boolean isMatrix(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof BlockInfusionMatrix;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return isMatrix(level, pos.below());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return EYE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new InfusionRingsTile(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, FloatingRingsContent.INFUSION_RINGS_TILE.get(), InfusionRingsTile::tick);
    }

    /** An empty hand asks the rings what they are doing. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof InfusionRingsTile rings) player.displayClientMessage(rings.status(), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected MapCodec<InfusionRingsBlock> codec() {
        return CODEC;
    }
}
