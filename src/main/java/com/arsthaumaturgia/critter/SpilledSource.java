package com.arsthaumaturgia.critter;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Source a lost golem was carrying while no jar could take it. It waits where the golem was lost and goes back to the
 * jar it came from, or to any jar near that place, as soon as one has room.
 */
public final class SpilledSource extends SavedData {
    public static final String ID = "ars_thaumaturgia_spilled_source";
    public static final Factory<SpilledSource> FACTORY = new Factory<>(SpilledSource::new, SpilledSource::load);
    private static final int INTERVAL = 20;

    private record Spill(BlockPos pos, OptionalLong from, int amount) {}

    private final List<Spill> spills = new ArrayList<>();
    private int next;

    static void add(ServerLevel level, BlockPos pos, @Nullable BlockPos from, int amount) {
        if (amount <= 0) return;
        SpilledSource data = level.getDataStorage().computeIfAbsent(FACTORY, ID);
        // A golem lost below or above the world still spills inside it.
        BlockPos kept = pos.atY(Mth.clamp(pos.getY(), level.getMinBuildHeight(), level.getMaxBuildHeight() - 1));
        data.spills.add(new Spill(kept, from == null ? OptionalLong.empty() : OptionalLong.of(from.asLong()), amount));
        data.setDirty();
    }

    /** All the Source waiting for a jar in this level. */
    public static long waiting(ServerLevel level) {
        SpilledSource data = level.getDataStorage().get(FACTORY, ID);
        return data == null ? 0 : data.spills.stream().mapToLong(Spill::amount).sum();
    }

    /** One spill is tried each time, so a long list costs no more than a short one. */
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % INTERVAL != 0) return;
        SpilledSource data = level.getDataStorage().get(FACTORY, ID);
        if (data != null && !data.spills.isEmpty()) data.tryNext(level);
    }

    private void tryNext(ServerLevel level) {
        if (next >= spills.size()) next = 0;
        int index = next++;
        Spill spill = spills.get(index);
        if (!level.isLoaded(spill.pos())) return;
        BlockPos from = spill.from().isPresent() ? BlockPos.of(spill.from().getAsLong()) : null;
        int left = SourceFerrySealBehavior.store(level, spill.pos(), from, spill.amount());
        if (left == spill.amount()) return;
        if (left > 0) spills.set(index, new Spill(spill.pos(), spill.from(), left));
        else {
            spills.remove(index);
            next = index;
        }
        setDirty();
    }

    public static SpilledSource load(CompoundTag tag, HolderLookup.Provider registries) {
        SpilledSource data = new SpilledSource();
        for (Tag entry : tag.getList("spills", Tag.TAG_COMPOUND)) {
            CompoundTag spill = (CompoundTag) entry;
            int amount = spill.getInt("amount");
            if (amount <= 0) continue;
            data.spills.add(new Spill(BlockPos.of(spill.getLong("pos")),
                    spill.contains("from") ? OptionalLong.of(spill.getLong("from")) : OptionalLong.empty(), amount));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Spill spill : spills) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", spill.pos().asLong());
            spill.from().ifPresent(from -> entry.putLong("from", from));
            entry.putInt("amount", spill.amount());
            list.add(entry);
        }
        tag.put("spills", list);
        return tag;
    }
}
