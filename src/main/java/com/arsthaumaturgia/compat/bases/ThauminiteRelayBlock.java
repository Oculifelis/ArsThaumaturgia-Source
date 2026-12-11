package com.arsthaumaturgia.compat.bases;

import com.hollingsworth.arsnouveau.common.block.Relay;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ThauminiteRelayBlock extends Relay {
    public ThauminiteRelayBlock(Properties props) {
        super(props);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThauminiteRelayTile(pos, state);
    }
}
