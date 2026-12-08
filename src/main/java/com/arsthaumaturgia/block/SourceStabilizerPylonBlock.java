package com.arsthaumaturgia.block;

import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.registry.ATRegistry;
import com.leclowndu93150.thaumaturge.api.infusion.IInfusionStabiliser;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class SourceStabilizerPylonBlock extends BaseEntityBlock implements IInfusionStabiliser {
    public static final com.mojang.serialization.MapCodec<SourceStabilizerPylonBlock> CODEC = simpleCodec(SourceStabilizerPylonBlock::new);
    public static final float PYLON_STABILIZATION = 0.25f;

    public SourceStabilizerPylonBlock(Properties properties) {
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
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SourceStabilizerPylonBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ATRegistry.SOURCE_STABILIZER_PYLON_BE.get(), SourceStabilizerPylonBlockEntity::serverTick);
    }

    @Override
    public boolean canStabiliseInfusion(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SourceStabilizerPylonBlockEntity be) {
            return be.getSource() >= ATConfig.STABILIZER_SOURCE_PER_SURGE.get();
        }
        return false;
    }

    @Override
    public float getStabilizationAmount(Level level, BlockPos pos) {
        return PYLON_STABILIZATION;
    }
}
