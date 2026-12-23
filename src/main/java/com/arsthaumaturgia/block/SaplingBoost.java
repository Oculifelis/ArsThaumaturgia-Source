package com.arsthaumaturgia.block;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCrossoverTables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;

/**
 * Saplings in {@code ars_thaumaturgia:boosted_saplings} grow faster beside a block in
 * {@code ars_thaumaturgia:sapling_boost_soil} (Infused Farmland when Thaumic Tinkerer is installed). The
 * {@code tinkerer} crossover table sets {@code sapling_growth_multiplier}: 3 means three times vanilla speed.
 */
public final class SaplingBoost {
    public static final TagKey<Block> SAPLINGS = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("boosted_saplings"));
    public static final TagKey<Block> SOIL = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("sapling_boost_soil"));

    private SaplingBoost() {}

    /** True when this random tick should give one extra growth stage. */
    public static boolean extraGrowth(ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos).is(SAPLINGS) || !nearSoil(level, pos)) return false;
        if (level.getMaxLocalRawBrightness(pos.above()) < 9) return false;
        float mult = ATCrossoverTables.f("tinkerer", "sapling_growth_multiplier", 3.0f);
        // vanilla grows one stage on 1 in 7 random ticks; the extra chance makes up the rest of the multiplier
        return mult > 1.0f && random.nextFloat() < (mult - 1.0f) / 7.0f;
    }

    public static boolean nearSoil(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (ArsBlockHooks.counts(level.getBlockState(pos.relative(d)), SOIL) || ArsBlockHooks.counts(level.getBlockState(pos.relative(d).below()), SOIL)) return true;
        }
        return ArsBlockHooks.counts(level.getBlockState(pos.below()), SOIL);
    }
}
