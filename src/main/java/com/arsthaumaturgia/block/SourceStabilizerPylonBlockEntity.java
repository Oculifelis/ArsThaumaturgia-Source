package com.arsthaumaturgia.block;

import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class SourceStabilizerPylonBlockEntity extends BlockEntity {
    public static final int CAPACITY = 2000;
    private static final int JAR_RANGE = 6;
    private static final int MATRIX_RADIUS = 8;

    private final SourceStorage sourceStorage = new SourceStorage(CAPACITY, 250, 250) {
        @Override
        public void onContentsChanged() {
            setChanged();
        }
    };

    private int tickCounter = 0;

    public SourceStabilizerPylonBlockEntity(BlockPos pos, BlockState state) {
        super(ATRegistry.SOURCE_STABILIZER_PYLON_BE.get(), pos, state);
    }

    public ISourceCap getSourceStorage() {
        return sourceStorage;
    }

    public int getSource() {
        return sourceStorage.getSource();
    }

    public int getMaxSource() {
        return sourceStorage.getSourceCapacity();
    }

    public boolean isStabilizingReady() {
        return sourceStorage.getSource() >= ATConfig.STABILIZER_SOURCE_PER_SURGE.get();
    }

    public static boolean absorbSurge(ServerLevel level, BlockPos matrixPos) {
        int cost = ATConfig.STABILIZER_SOURCE_PER_SURGE.get();
        if (cost <= 0) return false;

        // Thaumaturge surveys opposite horizontal offsets at the same height.
        var corner = matrixPos.offset(-MATRIX_RADIUS, -7, -MATRIX_RADIUS);
        var oppositeCorner = matrixPos.offset(MATRIX_RADIUS, 3, 0);
        for (BlockPos pos : BlockPos.betweenClosed(corner, oppositeCorner)) {
            int dx = pos.getX() - matrixPos.getX();
            int dz = pos.getZ() - matrixPos.getZ();
            if (dz == 0 && dx >= 0) continue;
            var first = chargedPylon(level, pos, cost);
            if (first == null) continue;
            var second = chargedPylon(level, pos.offset(-2 * dx, 0, -2 * dz), cost);
            if (second == null) continue;
            first.spendForSurge(level, matrixPos, cost);
            second.spendForSurge(level, matrixPos, cost);
            return true;
        }
        return false;
    }

    private static SourceStabilizerPylonBlockEntity chargedPylon(ServerLevel level, BlockPos pos, int cost) {
        if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof SourceStabilizerPylonBlockEntity pylon
                && pylon.getSource() >= cost) return pylon;
        return null;
    }

    private void spendForSurge(ServerLevel level, BlockPos matrixPos, int cost) {
        sourceStorage.setSource(getSource() - cost);
        setChanged();
        ATFx.spawnArcBeam(level, worldPosition, matrixPos, ATFx.SOURCE_VIOLET, 12);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SourceStabilizerPylonBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;

        if (be.tickCounter % 20 == 0 && be.sourceStorage.getSource() < CAPACITY) {
            int need = Math.min(250, CAPACITY - be.sourceStorage.getSource());
            int drawn = JarDraw.draw(serverLevel, pos, JAR_RANGE, need, ATFx.SOURCE_VIOLET);
            if (drawn > 0) be.sourceStorage.receiveSource(drawn, false);
        }
        if (be.tickCounter % 40 == 0 && be.isStabilizingReady()) {
            ATFx.spawnAuraRing(serverLevel, pos, ATFx.BRASS_GOLD, 3, 0.42, 1.05);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        StoredSource.collect(components, sourceStorage.getSource());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        sourceStorage.setSource(input.getOrDefault(DataComponentRegistry.BLOCK_FILL_CONTENTS.get(), StoredSource.NONE).amount());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Source");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Source", sourceStorage.getSource());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sourceStorage.setSource(tag.getInt("Source"));
    }
}
