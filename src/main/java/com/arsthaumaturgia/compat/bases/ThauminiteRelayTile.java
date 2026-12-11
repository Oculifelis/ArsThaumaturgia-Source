package com.arsthaumaturgia.compat.bases;

import com.arsthaumaturgia.data.ATCrossoverTables;
import com.hollingsworth.arsnouveau.common.block.tile.RelayTile;
import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A Relay with twice the reach that moves three times as much Source each pulse. */
public class ThauminiteRelayTile extends RelayTile {
    public ThauminiteRelayTile(BlockPos pos, BlockState state) {
        super(BasesCompat.THAUMINITE_RELAY_BE.get(), pos, state);
    }

    @Override
    public int getMaxDistance() {
        return Math.max(1, ATCrossoverTables.i("thauminite", "relay_range", 60));
    }

    @Override
    protected SourceStorage createDefaultStorage() {
        int rate = Math.max(1, ATCrossoverTables.i("thauminite", "relay_transfer", 3000));
        return new SourceStorage(rate, rate);
    }
}
