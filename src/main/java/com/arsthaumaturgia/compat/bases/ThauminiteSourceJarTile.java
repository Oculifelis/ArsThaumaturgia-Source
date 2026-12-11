package com.arsthaumaturgia.compat.bases;

import com.arsthaumaturgia.data.ATCrossoverTables;
import com.hollingsworth.arsnouveau.common.block.SourceJar;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/** A Source Jar that holds four times as much. The fill shown scales to its own size. */
public class ThauminiteSourceJarTile extends SourceJarTile {
    public ThauminiteSourceJarTile(BlockPos pos, BlockState state) {
        super(BasesCompat.THAUMINITE_JAR_BE.get(), pos, state);
    }

    public static int capacity() {
        return Math.max(1000, ATCrossoverTables.i("thauminite", "jar_capacity", 40000));
    }

    @Override
    protected @NotNull SourceStorage createDefaultStorage() {
        int cap = capacity();
        return new SourceStorage(cap, cap) {
            @Override
            public void onContentsChanged() {
                ThauminiteSourceJarTile.this.updateBlock();
            }
        };
    }

    @Override
    public boolean updateBlock() {
        super.updateBlock();
        if (level == null) return true;
        BlockState state = level.getBlockState(worldPosition);
        if (!state.hasProperty(SourceJar.fill)) return true;
        int source = getSource();
        int fill = source <= 0 ? 0 : Math.min(11, Math.max(1, (int) Math.ceil(source * 10.0 / Math.max(1, getMaxSource())) + 1));
        if (source > 0 && source < getMaxSource() / 10) fill = 1;
        if (state.getValue(SourceJar.fill) != fill) level.setBlock(worldPosition, state.setValue(SourceJar.fill, fill), 3);
        return true;
    }
}
