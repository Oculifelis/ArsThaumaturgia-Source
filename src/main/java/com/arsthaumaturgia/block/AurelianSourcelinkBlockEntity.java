package com.arsthaumaturgia.block;

import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.api.source.ISpecialSourceProvider;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Draws ambient chunk Aura, burns stray Flux, and captures nearby Infusion/Crucible resonance as Ars Source.
 */
public class AurelianSourcelinkBlockEntity extends BlockEntity {
    public static final int CAPACITY = 1000;
    private static final int PUSH_RANGE = 6;
    private static final int PUSH_RATE = 250;

    private final SourceStorage sourceStorage = new SourceStorage(CAPACITY, CAPACITY, CAPACITY) {
        @Override
        public void onContentsChanged() {
            setChanged();
        }
    };

    private int tickCounter = 0;
    private float fluxSource = 0.0f;
    private boolean inGrove = false;
    private boolean nearSourcebloom = false;

    public AurelianSourcelinkBlockEntity(BlockPos pos, BlockState state) {
        super(ATRegistry.AURELIAN_SOURCELINK_BE.get(), pos, state);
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

    public boolean isOverdriven() {
        return level != null && level.hasNeighborSignal(worldPosition);
    }

    public void receiveCatalyticBurst(ServerLevel level, BlockPos craftPos, int amount) {
        if (amount <= 0) return;
        int added = sourceStorage.receiveSource(amount, false);
        if (added > 0) {
            ATFx.spawnArcBeam(level, craftPos, worldPosition, ATFx.BRASS_GOLD, 10);
            ATFx.spawnBurst(level, worldPosition, ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 8);
            pushToNearbyJars(level);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AurelianSourcelinkBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;

        if (be.tickCounter % 600 == 1) {
            be.inGrove = com.arsthaumaturgia.worldgen.ATWorldgen.isInGrove(serverLevel, pos);
            be.nearSourcebloom = SourcebloomNodes.near(serverLevel, pos);
        }
        if (be.tickCounter % 20 == 0 && be.sourceStorage.getSource() < CAPACITY) {
            be.harvestAuraOrFlux(serverLevel);
        }
        if (be.tickCounter % 10 == 0 && be.sourceStorage.getSource() > 0) {
            be.pushToNearbyJars(serverLevel);
        }
    }

    private void harvestAuraOrFlux(ServerLevel level) {
        int space = CAPACITY - sourceStorage.getSource();
        if (space <= 0) return;

        // Scrub stray chunk Flux first for a little Source; parts of a point carry over to the next pull.
        float flux = AuraHelper.getFlux(level, worldPosition);
        float fluxRate = ATConfig.AURELIAN_SOURCE_PER_FLUX.get();
        if (flux >= 0.25f && fluxRate > 0) {
            float want = Math.min(Math.min(0.5f, flux), (space - fluxSource) / fluxRate);
            float drained = AuraHelper.drainFlux(level, worldPosition, want, false);
            if (drained > 0.0f) {
                fluxSource += drained * fluxRate;
                int produced = (int) fluxSource;
                fluxSource -= produced;
                setChanged();
                if (produced > 0) sourceStorage.receiveSource(produced, false);
                ATFx.spawnAuraRing(level, worldPosition, ATFx.FLUX_MAGENTA, 8, 0.72, 1.05);
            }
        }

        // Then draw ambient Vis down to the configured Aura floor (unless redstone-overdriven).
        space = CAPACITY - sourceStorage.getSource();
        if (space <= 0) return;
        float vis = AuraHelper.getVis(level, worldPosition);
        int base = AuraHelper.getAuraBase(level, worldPosition);
        float floor = isOverdriven() ? 0.5f : (float) (base * ATConfig.AURELIAN_AURA_FLOOR_RATIO.get());
        if (vis > floor + 0.1f) {
            float rate = ATConfig.AURELIAN_SOURCE_PER_VIS.get() * groveFactor();
            if (!Float.isFinite(rate) || rate <= 0) return;
            float maxDrain = Math.min(Math.min(0.5f, vis - floor), space / rate);
            float drained = AuraHelper.drainVis(level, worldPosition, maxDrain, false);
            if (drained > 0.0f) {
                int produced = Math.max(1, Math.round(drained * rate));
                sourceStorage.receiveSource(produced, false);
                ATFx.spawnAuraRing(level, worldPosition, isOverdriven() ? ATFx.BRASS_GOLD : ATFx.SOURCE_VIOLET, 6, 0.65, 1.0);
            }
        }
    }

    /** True when the last check found this Sourcelink inside an Aura Grove. */
    public boolean isInGrove() {
        return inGrove;
    }

    private float groveFactor() {
        float f = inGrove ? ATConfig.AURELIAN_GROVE_MULTIPLIER.get().floatValue() : 1.0f;
        if (nearSourcebloom) f *= com.arsthaumaturgia.data.ATCrossoverTables.f("sourcebloom", "multiplier", 2.0f);
        return f;
    }

    private void pushToNearbyJars(ServerLevel level) {
        int available = Math.min(PUSH_RATE, sourceStorage.getSource());
        if (available <= 0) return;

        List<ISpecialSourceProvider> targets = SourceUtil.canGiveSource(worldPosition, level, PUSH_RANGE);
        for (ISpecialSourceProvider provider : targets) {
            if (provider.getCurrentPos().equals(worldPosition)) continue;
            var tile = provider.getSource();
            int before = tile.getSource();
            tile.addSource(available);
            int accepted = Math.max(0, tile.getSource() - before);
            if (accepted > 0) {
                sourceStorage.extractSource(accepted, false);
                ATFx.spawnSourceStream(level, worldPosition, provider.getCurrentPos(), ATFx.SOURCE_VIOLET);
                available -= accepted;
                if (available <= 0) break;
            }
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
        tag.putFloat("FluxSource", fluxSource);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sourceStorage.setSource(Math.clamp(tag.getInt("Source"), 0, CAPACITY));
        float credit = tag.getFloat("FluxSource");
        fluxSource = credit >= 0 && credit < 1 ? credit : 0;
    }
}
