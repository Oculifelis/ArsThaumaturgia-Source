package com.arsthaumaturgia.weapon.whip;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The blocks of a world as a cord lies on them. It remembers each block it was asked for, so use a new one each tick. */
public final class CordBlocks implements HeldCord.Blocks {
    private static final double[][] NONE = {};

    private final BlockGetter level;
    private final Long2ObjectOpenHashMap<double[][]> seen = new Long2ObjectOpenHashMap<>();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    public CordBlocks(BlockGetter level) {
        this.level = level;
    }

    @Override
    public double[][] boxes(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        double[][] boxes = seen.get(key);
        if (boxes == null) seen.put(key, boxes = look(x, y, z));
        return boxes;
    }

    private double[][] look(int x, int y, int z) {
        BlockState state = level.getBlockState(pos.set(x, y, z));
        if (state.isAir()) return NONE;
        // What is seen comes first: soul sand and thin snow look taller than they are to walk on. Glass has no such shape.
        VoxelShape shape = state.getVisualShape(level, pos, CollisionContext.empty());
        if (shape.isEmpty()) shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty()) return NONE;
        // A fence is taller to walk into than it looks.
        if (shape.max(Direction.Axis.Y) > 1) shape = state.getShape(level, pos);
        return shape.toAabbs().stream().map(b -> new double[] {x + b.minX, y + b.minY, z + b.minZ, x + b.maxX, y + b.maxY, z + b.maxZ}).toArray(double[][]::new);
    }
}
