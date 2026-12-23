package com.arsthaumaturgia.block;

import com.arsthaumaturgia.data.ATCrossoverTables;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** Finds aura nodes that a Sourcebloom node focus has worked on. The mark lives in the node's persistent data. */
public final class SourcebloomNodes {
    public static final String MARK = "ars_thaumaturgia:sourcebloom";

    private SourcebloomNodes() {}

    public static boolean near(ServerLevel level, BlockPos pos) {
        if (!com.arsthaumaturgia.compat.OptionalCompat.active(com.arsthaumaturgia.compat.OptionalCompat.BASES)) return false;
        int r = ATCrossoverTables.i("sourcebloom", "radius", 8);
        long r2 = (long) r * r;
        int cx0 = (pos.getX() - r) >> 4, cx1 = (pos.getX() + r) >> 4;
        int cz0 = (pos.getZ() - r) >> 4, cz1 = (pos.getZ() + r) >> 4;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be.getBlockPos().distSqr(pos) <= r2 && be.getPersistentData().getBoolean(MARK)) return true;
                }
            }
        }
        return false;
    }

}
