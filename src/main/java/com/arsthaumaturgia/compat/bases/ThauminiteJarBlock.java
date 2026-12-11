package com.arsthaumaturgia.compat.bases;

import com.hollingsworth.arsnouveau.common.block.SourceJar;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ThauminiteJarBlock extends SourceJar {
    public ThauminiteJarBlock(Properties props) {
        super(props, "thauminite_source_jar");
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThauminiteSourceJarTile(pos, state);
    }
}
