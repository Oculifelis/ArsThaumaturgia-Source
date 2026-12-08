package com.arsthaumaturgia.block;

import com.arsthaumaturgia.data.ATDataTables;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneWorkbenchContext;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneWorkbench;
import com.leclowndu93150.thaumaturge.api.recipe.IWorkbenchVisSource;
import com.leclowndu93150.thaumaturge.api.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * Transactional Arcane Workbench vis supplier backed by nearby Prismatic Vis Condensers.
 */
public final class WorkbenchVisBridge implements IWorkbenchVisSource {
    @Override
    public int supply(ArcaneWorkbenchContext context, ServerPlayer player, IArcaneWorkbench workbench, Holder<IAspect> aspect, int need, TransactionContext transaction) {
        if (need <= 0) return 0;
        Optional<BlockPos> wbPosOpt = context.blockPosition();
        if (wbPosOpt.isEmpty()) return 0;
        ResourceKey<IAspect> aspectKey = aspect.unwrapKey().orElse(null);
        if (aspectKey == null) return 0;

        ServerLevel level = context.level();
        BlockPos center = wbPosOpt.get();
        int range = ATDataTables.condenserConfig().workbenchRange();

        int remaining = need;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-range, -4, -range), center.offset(range, 4, range))) {
            if (!level.isLoaded(pos)) continue;
            if (level.getBlockEntity(pos) instanceof PrismaticVisCondenserBlockEntity condenser) {
                if (!condenser.canSupply() || !condenser.hasPrimalLens(aspectKey)) continue;
                int drawn = condenser.drainCentivis(aspectKey, remaining, transaction);
                remaining -= drawn;
                if (remaining <= 0) break;
            }
        }
        return need - remaining;
    }
}
