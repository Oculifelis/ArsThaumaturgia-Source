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

public class SourceScribingPrismBlockEntity extends BlockEntity {
    public static final int CAPACITY = 1000;
    public static final float SAVE_CHANCE = 0.35f;
    private static final int JAR_RANGE = 6;

    private final SourceStorage sourceStorage = new SourceStorage(CAPACITY, 200, 200) {
        @Override
        public void onContentsChanged() {
            setChanged();
        }
    };

    private int tickCounter = 0;

    public SourceScribingPrismBlockEntity(BlockPos pos, BlockState state) {
        super(ATRegistry.SOURCE_SCRIBING_PRISM_BE.get(), pos, state);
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

    public boolean isReady() {
        return sourceStorage.getSource() >= ATConfig.SCRIBING_PRISM_SOURCE_COST.get();
    }

    public float trySpendForResearchSave() {
        int cost = ATConfig.SCRIBING_PRISM_SOURCE_COST.get();
        if (cost <= 0) return SAVE_CHANCE;
        if (sourceStorage.getSource() >= cost) {
            sourceStorage.setSource(sourceStorage.getSource() - cost);
            setChanged();
            if (level instanceof ServerLevel sl) {
                ATFx.spawnBurst(sl, worldPosition, ATFx.BRASS_GOLD, ATFx.SOURCE_VIOLET, 6);
            }
            return SAVE_CHANCE;
        }
        return 0.0f;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SourceScribingPrismBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;

        if (be.tickCounter % 20 == 0 && be.sourceStorage.getSource() < CAPACITY) {
            int need = Math.min(200, CAPACITY - be.sourceStorage.getSource());
            int drawn = JarDraw.draw(serverLevel, pos, JAR_RANGE, need, ATFx.BRASS_GOLD);
            if (drawn > 0) be.sourceStorage.receiveSource(drawn, false);
        }
        if (be.tickCounter % 50 == 0 && be.isReady()) {
            ATFx.spawnAuraRing(serverLevel, pos, ATFx.SOURCE_VIOLET, 3, 0.38, 0.72);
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
