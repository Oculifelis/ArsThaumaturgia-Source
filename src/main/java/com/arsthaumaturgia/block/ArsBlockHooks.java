package com.arsthaumaturgia.block;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCrossoverTables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block-tag hooks into Ars Nouveau machines. Candles in {@code ars_thaumaturgia:ritual_candles} around a Ritual Brazier
 * cut the ritual's Source cost and widen its Source range, and blocks in {@code ars_thaumaturgia:volcanic_feeders} next to a Volcanic Sourcelink
 * burn the lava they hold to feed it Source. Numbers are in {@code ars_thaumaturgia/crossover/ritual_candles.json} and {@code volcanic_feeders.json}.
 */
public final class ArsBlockHooks {
    public static final TagKey<Block> RITUAL_CANDLES = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("ritual_candles"));
    public static final TagKey<Block> VOLCANIC_FEEDERS = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("volcanic_feeders"));

    private ArsBlockHooks() {}

    /** Containment Jar tick: the Soul Siphon runs only when Thaumic Tinkerer is installed. */
    public static void mobJarTick(com.hollingsworth.arsnouveau.common.block.tile.MobJarTile jar) {
        if (jar.getLevel() == null || jar.getLevel().isClientSide) return;
        if (!com.arsthaumaturgia.compat.OptionalCompat.active(com.arsthaumaturgia.compat.OptionalCompat.TINKERER)) return;
        com.arsthaumaturgia.compat.tinkerer.SoulSiphon.tick(jar);
    }

    public static int count(Level level, BlockPos center, TagKey<Block> tag, int radius, int cap) {
        if (cap <= 0 || radius < 0) return 0;
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, 2, radius))) {
            if (level.isLoaded(p) && counts(level.getBlockState(p), tag) && ++n >= cap) break;
        }
        return n;
    }

    /** A tagged block from an optional mod stops counting when that mod's compat switch is off. */
    static boolean counts(BlockState state, TagKey<Block> tag) {
        return state.is(tag) && !com.arsthaumaturgia.compat.OptionalCompat.switchedOff(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** The ritual's Source cost after the candles around the brazier take their share off. */
    public static int ritualCost(Level level, BlockPos brazier, int cost) {
        if (level == null || brazier == null || cost <= 0) return cost;
        int max = ATCrossoverTables.i("ritual_candles", "max_candles", 8);
        int n = count(level, brazier, RITUAL_CANDLES, ATCrossoverTables.i("ritual_candles", "radius", 3), max);
        if (n == 0) return cost;
        float off = Math.clamp(n * ATCrossoverTables.f("ritual_candles", "discount_per_candle", 0.05F), 0F, 0.9F);
        return Math.max(1, Math.round(cost * (1.0F - off)));
    }

    /** How far the brazier pulls Source from jars once candles stand around it. */
    public static int ritualRange(Level level, BlockPos brazier, int range) {
        if (level == null || brazier == null) return range;
        int n = count(level, brazier, RITUAL_CANDLES, ATCrossoverTables.i("ritual_candles", "radius", 3),
                ATCrossoverTables.i("ritual_candles", "max_candles", 8));
        return range + n * ATCrossoverTables.i("ritual_candles", "range_per_candle", 1);
    }

    /**
     * How much Source the feeders around a Volcanic Sourcelink add this tick. A feeder with a tank pays
     * {@code lava_per_feeder} lava for it and gives nothing without; a block with no tank feeds for free.
     */
    public static int volcanicFeed(Level level, BlockPos link, int room) {
        int every = Math.max(1, ATCrossoverTables.i("volcanic_feeders", "interval", 100));
        if (level == null || level.isClientSide || level.getGameTime() % every != Math.floorMod(link.hashCode(), every)) return 0;
        int radius = ATCrossoverTables.i("volcanic_feeders", "radius", 2);
        int max = ATCrossoverTables.i("volcanic_feeders", "max_feeders", 4);
        int each = ATCrossoverTables.i("volcanic_feeders", "source_per_feeder", 50);
        if (each <= 0) return 0;
        FluidStack lava = new FluidStack(Fluids.LAVA, Math.max(1, ATCrossoverTables.i("volcanic_feeders", "lava_per_feeder", 40)));
        int fed = 0;
        for (BlockPos p : BlockPos.betweenClosed(link.offset(-radius, -1, -radius), link.offset(radius, 2, radius))) {
            if (fed >= max || (fed + 1L) * each > room) break;
            if (!level.isLoaded(p) || !counts(level.getBlockState(p), VOLCANIC_FEEDERS)) continue;
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, p, Direction.UP);
            if (tank != null) {
                if (tank.drain(lava, IFluidHandler.FluidAction.SIMULATE).getAmount() < lava.getAmount()) continue;
                if (tank.drain(lava, IFluidHandler.FluidAction.EXECUTE).getAmount() < lava.getAmount()) continue;
            }
            fed++;
        }
        return fed * each;
    }
}
