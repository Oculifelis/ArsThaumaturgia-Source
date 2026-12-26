package com.arsthaumaturgia.block;

import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.IVisRelaySource;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.transaction.SnapshotJournal;
import com.leclowndu93150.thaumaturge.api.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Converts Ars Source into Primal Vis for Thaumaturge Vis Relays and nearby Arcane Workbenches
 * using non-consumed attuned Vis Crystal lenses (1 slot base, 6 slots in Hex variant).
 */
public class PrismaticVisCondenserBlockEntity extends BlockEntity implements IVisRelaySource {
    public static final int CAPACITY = 4000;
    private static final int DRAW_PER_PULL = 400;

    private final SourceStorage sourceStorage = new SourceStorage(CAPACITY, 500, 500) {
        @Override
        public void onContentsChanged() {
            setChanged();
        }
    };

    private final Map<ResourceKey<IAspect>, ItemStack> installedLenses = new LinkedHashMap<>();
    private final Map<ResourceKey<IAspect>, Integer> centivisUsedThisSecond = new LinkedHashMap<>();
    private int tickCounter = 0;

    private record TxSnapshot(int source, Map<ResourceKey<IAspect>, Integer> used, ResourceKey<IAspect> lastAspect) {}

    private ResourceKey<IAspect> pendingFxAspect = null;

    private final SnapshotJournal<TxSnapshot> journal = new SnapshotJournal<>() {
        @Override
        protected TxSnapshot createSnapshot() {
            return new TxSnapshot(sourceStorage.getSource(), new LinkedHashMap<>(centivisUsedThisSecond), pendingFxAspect);
        }

        @Override
        protected void revertToSnapshot(TxSnapshot snapshot) {
            sourceStorage.setSource(snapshot.source());
            centivisUsedThisSecond.clear();
            centivisUsedThisSecond.putAll(snapshot.used());
            pendingFxAspect = snapshot.lastAspect();
        }

        @Override
        protected void onRootCommit(TxSnapshot original) {
            setChanged();
            if (level instanceof ServerLevel serverLevel && sourceStorage.getSource() < original.source()) {
                ATFx.spawnBurst(serverLevel, worldPosition, ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 6);
            }
            pendingFxAspect = null;
        }
    };

    public PrismaticVisCondenserBlockEntity(BlockPos pos, BlockState state) {
        super(ATRegistry.PRISMATIC_VIS_CONDENSER_BE.get(), pos, state);
    }

    public boolean isHex() {
        return getBlockState().getBlock() instanceof PrismaticVisCondenserBlock b && b.isHex();
    }

    public int maxLensSlots() {
        return isHex() ? 6 : 1;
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

    public List<ResourceKey<IAspect>> installedLensKeys() {
        return List.copyOf(installedLenses.keySet());
    }

    public List<String> installedLensNames() {
        List<String> names = new ArrayList<>();
        for (ResourceKey<IAspect> key : installedLenses.keySet()) {
            names.add(key.location().getPath());
        }
        return names;
    }

    public boolean hasPrimalLens(ResourceKey<IAspect> primal) {
        return installedLenses.containsKey(primal);
    }

    public boolean tryInsertCrystalLens(ItemStack stack, Player player) {
        Holder<IAspect> holder = EssentiaCrystalAccess.aspect(stack);
        if (holder == null || !holder.value().isPrimal()) return false;
        ResourceKey<IAspect> key = holder.unwrapKey().orElse(null);
        if (key == null || installedLenses.containsKey(key)) return false;
        if (installedLenses.size() >= maxLensSlots()) return false;

        if (!level.isClientSide) {
            ItemStack single = stack.copyWithCount(1);
            installedLenses.put(key, single);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            lensesChanged();
            if (level instanceof ServerLevel sl) {
                ATFx.spawnBurst(sl, worldPosition, ParticleColor.fromInt(holder.value().color()), ATFx.BRASS_GOLD, 10);
            }
        }
        return true;
    }

    public ItemStack popLastCrystalLens() {
        if (installedLenses.isEmpty()) return ItemStack.EMPTY;
        ResourceKey<IAspect> lastKey = null;
        for (ResourceKey<IAspect> k : installedLenses.keySet()) lastKey = k;
        if (lastKey == null) return ItemStack.EMPTY;
        ItemStack removed = installedLenses.remove(lastKey);
        lensesChanged();
        return removed != null ? removed : ItemStack.EMPTY;
    }

    public List<ItemStack> drainAllLenses() {
        List<ItemStack> out = new ArrayList<>(installedLenses.values());
        installedLenses.clear();
        lensesChanged();
        return out;
    }

    public void copyStateFrom(PrismaticVisCondenserBlockEntity oldBe) {
        sourceStorage.setSource(oldBe.sourceStorage.getSource());
        installedLenses.clear();
        installedLenses.putAll(oldBe.installedLenses);
        oldBe.installedLenses.clear();
        lensesChanged();
    }

    private void lensesChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PrismaticVisCondenserBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;

        if (be.tickCounter % 20 == 0) {
            be.centivisUsedThisSecond.clear();
            if (!be.installedLenses.isEmpty() && be.sourceStorage.getSource() > 0) {
                // A shift-craft can exhaust this second's quota. The workbench normally recomputes
                // its empty output only when the grid or the ambient Vis changes.
                WorkbenchVisBridge.refreshWaitingMenus(serverLevel, pos);
                ATFx.spawnAuraRing(serverLevel, pos, ATFx.SOURCE_VIOLET, 4, 0.55, 1.05);
            }
        }

        if (be.tickCounter % 10 == 0 && be.sourceStorage.getSource() < CAPACITY) {
            ATDataTables.VisCondenserConfig cfg = ATDataTables.condenserConfig();
            int need = Math.min(DRAW_PER_PULL, CAPACITY - be.sourceStorage.getSource());
            int drawn = JarDraw.draw(serverLevel, pos, cfg.jarSearchRange(), need, ATFx.SOURCE_VIOLET);
            if (drawn > 0) be.sourceStorage.receiveSource(drawn, false);
        }
    }

    // --- IVisRelaySource + Transactional Supply ---

    @Override
    public boolean canSupply() {
        return !installedLenses.isEmpty() && sourceStorage.getSource() >= 1;
    }

    @Override
    public int availableCentivis(ResourceKey<IAspect> primal) {
        if (!installedLenses.containsKey(primal)) return 0;
        ATDataTables.VisCondenserConfig cfg = ATDataTables.condenserConfig();
        int remainingCap = Math.max(0, cfg.maxCentivisPerSecond() - centivisUsedThisSecond.getOrDefault(primal, 0));
        int fromSource = (int) (((long) sourceStorage.getSource() * 100L) / cfg.sourcePerVis());
        return Math.min(remainingCap, fromSource);
    }

    @Override
    public int drainCentivis(ResourceKey<IAspect> primal, int amount, TransactionContext transaction) {
        if (amount <= 0 || !installedLenses.containsKey(primal)) return 0;
        int avail = availableCentivis(primal);
        int supply = Math.min(amount, avail);
        if (supply <= 0) return 0;

        ATDataTables.VisCondenserConfig cfg = ATDataTables.condenserConfig();
        int sourceCost = Math.max(1, (int) Math.ceil((supply * (double) cfg.sourcePerVis()) / 100.0));
        if (sourceCost > sourceStorage.getSource()) {
            supply = (int) (((long) sourceStorage.getSource() * 100L) / cfg.sourcePerVis());
            if (supply <= 0) return 0;
            sourceCost = Math.max(1, (int) Math.ceil((supply * (double) cfg.sourcePerVis()) / 100.0));
        }

        journal.updateSnapshots(transaction);
        sourceStorage.setSource(Math.max(0, sourceStorage.getSource() - sourceCost));
        centivisUsedThisSecond.merge(primal, supply, Integer::sum);
        pendingFxAspect = primal;
        return supply;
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
        ListTag lenses = new ListTag();
        for (Map.Entry<ResourceKey<IAspect>, ItemStack> e : installedLenses.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Aspect", e.getKey().location().toString());
            entry.put("Stack", e.getValue().save(registries));
            lenses.add(entry);
        }
        tag.put("Lenses", lenses);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sourceStorage.setSource(tag.getInt("Source"));
        installedLenses.clear();
        ListTag lenses = tag.getList("Lenses", Tag.TAG_COMPOUND);
        for (int i = 0; i < lenses.size(); i++) {
            CompoundTag entry = lenses.getCompound(i);
            ResourceLocation rl = ResourceLocation.tryParse(entry.getString("Aspect"));
            if (rl == null) continue;
            ResourceKey<IAspect> key = ResourceKey.create(IAspect.REGISTRY_KEY, rl);
            if (!TTAspects.PRIMALS.contains(key)) continue;
            ItemStack stack = ItemStack.parseOptional(registries, entry.getCompound("Stack"));
            if (!stack.isEmpty()) {
                installedLenses.put(key, stack);
            }
        }
    }
}
