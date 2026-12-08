package com.arsthaumaturgia.block;

import com.arsthaumaturgia.registry.ATRegistry;
import com.leclowndu93150.thaumaturge.api.research.IResearchTableAid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class SourceScribingPrismBlock extends BaseEntityBlock implements IResearchTableAid {
    public static final com.mojang.serialization.MapCodec<SourceScribingPrismBlock> CODEC = simpleCodec(SourceScribingPrismBlock::new);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 10, 13);

    public SourceScribingPrismBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SourceScribingPrismBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ATRegistry.SOURCE_SCRIBING_PRISM_BE.get(), SourceScribingPrismBlockEntity::serverTick);
    }

    @Override
    public float aspectSaveChance(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof SourceScribingPrismBlockEntity be) {
            return be.trySpendForResearchSave();
        }
        return 0.0f;
    }
}
