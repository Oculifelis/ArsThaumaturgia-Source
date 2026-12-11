package com.arsthaumaturgia.compat.tainted;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class UmbralSourcelinkBlock extends BaseEntityBlock {
    public static final MapCodec<UmbralSourcelinkBlock> CODEC = simpleCodec(UmbralSourcelinkBlock::new);

    public UmbralSourcelinkBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new UmbralSourcelinkTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != TaintedCompat.UMBRAL_SOURCELINK_BE.get() ? null
                : (l, p, s, be) -> ((UmbralSourcelinkTile) be).tick();
    }
}
