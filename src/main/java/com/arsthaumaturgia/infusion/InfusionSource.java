package com.arsthaumaturgia.infusion;

import com.arsthaumaturgia.hooks.FeatureHooks;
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
 * in chunks while the craft runs; a cycle whose jars together cannot give the next chunk stalls the craft.
 */
public final class InfusionSource {
    /** Cycles the cost is spread over when Source is plentiful. */
    private static final int CYCLES = 20;
    /** Smallest and largest chunk drawn in one cycle. */
    private static final int MIN_CHUNK = 100;
    private static final int MAX_CHUNK = 1000;

    public static boolean enabled() {
        return ATConfig.INFUSION_SOURCE_ENABLED.get() && FeatureHooks.ok("InfusionSourceMixin");
    }

    /** What a recipe normally costs with this server's settings, before any mod's event. The books show this number. */
    public static int usualCost(ResourceLocation recipeId) {
        return enabled() ? scaled(ATDataTables.infusionSourceCost(recipeId)) : 0;
    }

    private static int scaled(int base) {
        return Math.clamp(Math.round(base * ATConfig.INFUSION_SOURCE_MULTIPLIER.get()), 0, Integer.MAX_VALUE);
    }

    /** Cost for a craft starting now: data table value times the config multiplier, then the API event. */
    public static int costFor(ServerLevel level, BlockPos matrix, @Nullable Player player, ResourceLocation recipeId) {
        if (!enabled()) {
            return 0;
        }
        int base = ATDataTables.infusionSourceCost(recipeId);
        InfusionSourceCostEvent event = NeoForge.EVENT_BUS.post(new InfusionSourceCostEvent(level, matrix, player, recipeId, base, scaled(base)));
        return Math.max(0, event.getCost());
    }

    /** Source to draw this cycle for a craft that costs {@code total} and still owes {@code owed}. */
    public static int chunk(int total, int owed) {
        int per = Math.clamp(Math.ceilDiv(total, CYCLES), MIN_CHUNK, MAX_CHUNK);
        return Math.min(owed, per);
    }

    /** Draws {@code amount} Source from the jars near the matrix, with the Ars particle stream. */
    public static boolean take(ServerLevel level, BlockPos matrix, int amount) {
        if (amount <= 0) {
            return true;
        }
        return SourceUtil.takeSourceMultipleWithParticles(matrix, level, ATConfig.INFUSION_SOURCE_RANGE.get(), amount) != null;
    }

    private InfusionSource() {}
}
