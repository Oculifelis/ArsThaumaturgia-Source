package com.arsthaumaturgia.block;

import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.api.source.ISpecialSourceProvider;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Connects to Thaumaturge Essentia Tubes or sits atop Essentia Jars, converting Essentia into Ars Source
 * using the data-driven aspect_source_values table.
 */
public class EssentiaSourcelinkBlockEntity extends BlockEntity implements IEssentiaTransport {
    public static final int CAPACITY = 1200;
    private static final int PUSH_RANGE = 6;
    private static final int PUSH_RATE = 300;
    /** Strong enough to pull through a tube from a labelled jar, which holds on to its essentia below 64. */
    private static final int SUCTION = 128;
    private static final int NOTHING_REFUSED = Integer.MAX_VALUE;

    /** Source held when a point last did not fit. The link stops pulling until it holds less, so the line can feed something else. */
    private int refusedAt = NOTHING_REFUSED;

    private final SourceStorage sourceStorage = new SourceStorage(CAPACITY, CAPACITY, CAPACITY) {
        @Override
        public void onContentsChanged() {
            if (getSource() < refusedAt) refusedAt = NOTHING_REFUSED;
            setChanged();
        }
    };

    private int tickCounter = 0;
    private String lastAspectName = "";
    private ResourceLocation lastAspectId;
    private int lastAspectYield = 0;

    public EssentiaSourcelinkBlockEntity(BlockPos pos, BlockState state) {
        super(ATRegistry.ESSENTIA_SOURCELINK_BE.get(), pos, state);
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

    public ResourceLocation getLastAspectId() {
        return lastAspectId;
    }

    public String getLastAspectName() {
        return lastAspectName;
    }

    public int getLastAspectYield() {
        return lastAspectYield;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EssentiaSourcelinkBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;

        if (be.tickCounter % 5 == 0 && be.sourceStorage.getSource() < CAPACITY) {
            be.pullAdjacentEssentia(serverLevel);
        }
        if (be.tickCounter % 10 == 0 && be.sourceStorage.getSource() > 0) {
            be.pushToNearbyJars(serverLevel);
        }
    }

    private void pullAdjacentEssentia(ServerLevel level) {
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!level.isLoaded(neighborPos)) continue;
            IEssentiaTransport transport = level.getCapability(EssentiaCapabilities.TRANSPORT, neighborPos, dir.getOpposite());
            if (transport == null || !transport.canOutputTo(dir.getOpposite())) continue;
            if (transport.getMinimumSuction() > SUCTION) continue;

            Holder<IAspect> aspect = transport.getEssentiaType(dir.getOpposite());
            if (aspect == null) aspect = transport.getEssentiaType(null);
            if (aspect == null) continue;

            int available = transport.getEssentiaAmount(dir.getOpposite());
            if (available <= 0) continue;
            if (fitting(aspect, 1) < 1) {
                refusedAt = sourceStorage.getSource();
                continue;
            }

            int taken = transport.takeEssentia(aspect, 1, dir.getOpposite());
            if (taken > 0) {
                consumeEssentia(level, aspect, taken);
                return;
            }
        }
    }

    /** How many of count units of this aspect fit in the Source buffer without overflow. */
    private int fitting(Holder<IAspect> aspect, int count) {
        ResourceLocation aspectId = aspect.unwrapKey().map(k -> k.location()).orElse(null);
        if (aspectId == null) return 0;
        int per = ATDataTables.aspectValue(aspectId).source();
        int room = sourceStorage.getSourceCapacity() - sourceStorage.getSource();
        if (per <= 0) return count;
        return Math.max(0, Math.min(count, room / per));
    }

    private void consumeEssentia(ServerLevel level, Holder<IAspect> aspect, int count) {
        ResourceLocation aspectId = aspect.unwrapKey().map(k -> k.location()).orElse(null);
        if (aspectId == null) return;

        ATDataTables.AspectSourceValue value = ATDataTables.aspectValue(aspectId);
        int totalSource = value.source() * count;
        sourceStorage.receiveSource(totalSource, false);

        if (value.flux() > 0.0f) {
            AuraHelper.addFlux(level, worldPosition, value.flux() * count);
        }

        lastAspectName = aspect.value().tag();
        lastAspectId = aspectId;
        lastAspectYield = value.source();
        setChanged();

        ATFx.spawnEssentiaBubbles(level, worldPosition, aspect.value().color(), 6);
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
                ATFx.spawnSourceStream(level, worldPosition, provider.getCurrentPos(), ATFx.AURA_TEAL);
                available -= accepted;
                if (available <= 0) break;
            }
        }
    }

    // --- IEssentiaTransport ---

    @Override
    public int addEssentia(Holder<IAspect> type, int count, Direction side) {
        if (count <= 0 || type == null) return 0;
        if (!(level instanceof ServerLevel serverLevel)) return 0;
        int accept = fitting(type, Math.min(count, 2));
        if (accept <= 0) {
            refusedAt = sourceStorage.getSource();
            return 0;
        }
        consumeEssentia(serverLevel, type, accept);
        return accept;
    }

    @Override
    public int takeEssentia(Holder<IAspect> type, int count, Direction side) {
        return 0;
    }

    @Override
    public @Nullable Holder<IAspect> getEssentiaType(@Nullable Direction side) {
        return null;
    }

    @Override
    public int getEssentiaAmount(@Nullable Direction side) {
        return 0;
    }

    @Override
    public void setSuction(@Nullable Holder<IAspect> type, int count) {
        // Fixed open suction while the last point offered still fitted.
    }

    @Override
    public @Nullable Holder<IAspect> getSuctionType(@Nullable Direction side) {
        return null;
    }

    @Override
    public int getSuctionAmount(@Nullable Direction side) {
        return sourceStorage.getSource() < Math.min(CAPACITY, refusedAt) ? SUCTION : 0;
    }

    @Override
    public int getMinimumSuction() {
        return 128;
    }

    @Override
    public boolean canOutputTo(Direction side) {
        return false;
    }

    @Override
    public boolean isConnectable(Direction side) {
        return true;
    }

    @Override
    public boolean canInputFrom(Direction side) {
        return true;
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
        tag.putString("LastAspect", lastAspectName);
        if (lastAspectId != null) tag.putString("LastAspectId", lastAspectId.toString());
        tag.putInt("LastYield", lastAspectYield);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sourceStorage.setSource(Math.clamp(tag.getInt("Source"), 0, CAPACITY));
        lastAspectName = tag.getString("LastAspect");
        lastAspectId = tag.contains("LastAspectId") ? ResourceLocation.tryParse(tag.getString("LastAspectId")) : null;
        if (lastAspectId == null && !lastAspectName.isEmpty()) {
            // Older saves only recorded the tag. A tag shared by multiple aspects is ambiguous.
            var matches = registries.lookupOrThrow(IAspect.REGISTRY_KEY).listElements()
                    .filter(h -> h.value().tag().equals(lastAspectName)).limit(2).toList();
            if (matches.size() == 1) lastAspectId = matches.getFirst().key().location();
        }
        lastAspectYield = tag.getInt("LastYield");
    }
}
