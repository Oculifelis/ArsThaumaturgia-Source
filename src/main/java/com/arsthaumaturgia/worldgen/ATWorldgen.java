package com.arsthaumaturgia.worldgen;

import com.arsthaumaturgia.ArsThaumaturgia;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ATWorldgen {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ArsThaumaturgia.MODID);
    public static final DeferredHolder<Feature<?>, AuraGroveFeature> AURA_GROVE = FEATURES.register("aura_grove", AuraGroveFeature::new);

    /** Blocks that count as the heart of a grove (an Aura Node by default). */
    public static final TagKey<Block> GROVE_HEART = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("aura_grove/heart"));
    /** Blocks that count as grove trunks (Archwood logs and wood by default). */
    public static final TagKey<Block> GROVE_TRUNK = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("aura_grove/trunk"));
    public static final int GROVE_RANGE = 8;
    public static final int GROVE_MIN_TRUNKS = 4;

    private ATWorldgen() {}

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
    }

    /**
     * True when a grove heart and at least {@link #GROVE_MIN_TRUNKS} trunk blocks sit within {@link #GROVE_RANGE}
     * blocks. Player-built rings count the same as natural ones.
     */
    public static boolean isInGrove(Level level, BlockPos pos) {
        boolean heart = false;
        int trunks = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-GROVE_RANGE, -GROVE_RANGE, -GROVE_RANGE), pos.offset(GROVE_RANGE, GROVE_RANGE, GROVE_RANGE))) {
            if (!level.isLoaded(p)) continue;
            var state = level.getBlockState(p);
            if (state.isAir()) continue;
            if (!heart && state.is(GROVE_HEART)) heart = true;
            else if (trunks < GROVE_MIN_TRUNKS && state.is(GROVE_TRUNK)) trunks++;
            if (heart && trunks >= GROVE_MIN_TRUNKS) return true;
        }
        return false;
    }
}
