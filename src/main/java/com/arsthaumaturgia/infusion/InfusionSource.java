package com.arsthaumaturgia.infusion;

import com.arsthaumaturgia.api.event.InfusionSourceCostEvent;
import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.data.ATDataTables;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Source cost of Thaumaturge infusions. The Infusion Matrix mixin asks for the cost when a craft starts and draws it
 * in chunks while the craft runs; a cycle with no jar able to give the next chunk stalls the craft.
 */
public final class InfusionSource {
    /** Cycles the cost is spread over when Source is plentiful. */
    private static final int CYCLES = 20;
    /** Smallest and largest chunk drawn in one cycle; the largest fits in any single Source Jar. */
    private static final int MIN_CHUNK = 100;
    private static final int MAX_CHUNK = 1000;

    public static boolean enabled() {
        return ATConfig.INFUSION_SOURCE_ENABLED.get();
    }

    /** Cost for a craft starting now: data table value times the config multiplier, then the API event. */
    public static int costFor(ServerLevel level, BlockPos matrix, @Nullable Player player, ResourceLocation recipeId) {
        if (!enabled()) {
            return 0;
        }
        int base = ATDataTables.infusionSourceCost(recipeId);
        int scaled = (int) Math.round(base * ATConfig.INFUSION_SOURCE_MULTIPLIER.get());
        InfusionSourceCostEvent event = NeoForge.EVENT_BUS.post(new InfusionSourceCostEvent(level, matrix, player, recipeId, base, scaled));
        return Math.max(0, event.getCost());
    }

    /** Source to draw this cycle for a craft that costs {@code total} and still owes {@code owed}. */
    public static int chunk(int total, int owed) {
        int per = Math.max(MIN_CHUNK, Math.min(MAX_CHUNK, (total + CYCLES - 1) / CYCLES));
        return Math.min(owed, per);
    }

    /** Draws {@code amount} Source from one jar near the matrix, with the Ars particle stream. */
    public static boolean take(ServerLevel level, BlockPos matrix, int amount) {
        if (amount <= 0) {
            return true;
        }
        return SourceUtil.takeSourceWithParticles(matrix, level, ATConfig.INFUSION_SOURCE_RANGE.get(), amount) != null;
    }

    private InfusionSource() {}
}
