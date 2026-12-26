package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCritterTables.BuddingConfig;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.function.Supplier;

/**
 * A budding block that sprouts and grows Vis crystal clusters on its faces, like budding amethyst.
 */
public class BuddingVisCrystalBlock extends Block {
    private final Supplier<? extends Block> cluster;

    public BuddingVisCrystalBlock(Properties properties, Supplier<? extends Block> cluster) {
        super(properties);
        this.cluster = cluster;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(p -> new BuddingVisCrystalBlock(p, cluster));
    }

    public Block cluster() {
        return cluster.get();
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BuddingConfig cfg = ATCritterTables.budding(BuiltInRegistries.BLOCK.getKey(this));
        if (cfg == null || random.nextFloat() >= cfg.chance()) return;
        grow(level, pos, Direction.getRandom(random), cfg.maxSize());
    }

    /** Sprouts a new cluster or grows the one on the given face. Returns true when anything changed. */
    public boolean grow(ServerLevel level, BlockPos pos, Direction dir, int maxSize) {
        BlockPos target = pos.relative(dir);
        BlockState there = level.getBlockState(target);
        Block clusterBlock = cluster();
        if (there.isAir()) {
            return level.setBlock(target, PraecantatioClusterBlock.turned(clusterBlock.defaultBlockState(), dir), 3);
        }
        if (there.is(clusterBlock)) {
            IntegerProperty size = sizeProperty(there);
            if (size == null) return false;
            int current = there.getValue(size);
            int cap = Math.min(maxSize, size.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0));
            if (current < cap) {
                return level.setBlock(target, there.setValue(size, current + 1), 3);
            }
        }
        return false;
    }

    public static IntegerProperty sizeProperty(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty ip && "size".equals(p.getName())) return ip;
        }
        return null;
    }
}
