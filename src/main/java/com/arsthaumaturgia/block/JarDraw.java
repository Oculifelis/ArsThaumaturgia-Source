package com.arsthaumaturgia.block;

import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.source.ISpecialSourceProvider;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/** Fills a machine's Source buffer from every jar in range together. */
final class JarDraw {
    private JarDraw() {}

    /** Takes up to {@code want} Source, less when the jars hold less, and returns how much was taken. */
    static int draw(ServerLevel level, BlockPos pos, int range, int want, ParticleColor color) {
        long held = 0;
        for (ISpecialSourceProvider provider : SourceUtil.canTakeSource(pos, level, range)) {
            held += provider.getSource().getSource();
        }
        int amount = (int) Math.min(want, held);
        if (amount <= 0) return 0;
        List<ISpecialSourceProvider> jars = SourceUtil.takeSourceMultiple(pos, level, range, amount);
        if (jars == null) return 0;
        for (ISpecialSourceProvider jar : jars) {
            ATFx.spawnSourceStream(level, jar.getCurrentPos(), pos, color);
        }
        return amount;
    }
}
