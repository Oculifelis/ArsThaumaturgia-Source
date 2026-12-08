package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.registry.ATRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The source focus follows Thaumaturge's cast ID, including saved spell carriers. */
public final class SourceFocusCasts extends SavedData {
    private static final String ID = "ars_thaumaturgia_source_casts";
    private static final long CAPTURE_LIFETIME = 20L * 60 * 10;
    private static final Factory<SourceFocusCasts> FACTORY = new Factory<>(SourceFocusCasts::new, SourceFocusCasts::load);
    private final Map<UUID, CapturedFocus> casts = new HashMap<>();

    private record CapturedFocus(ItemStack focus, long expires) {}

    public static void capture(ServerLevel level, UUID castId, ItemStack focus) {
        if (!focus.has(ATRegistry.BOUND_ARS_SPELL.get())) return;
        ServerLevel storageLevel = level.getServer().overworld();
        var data = storageLevel.getDataStorage().computeIfAbsent(FACTORY, ID);
        long now = storageLevel.getGameTime();
        data.casts.values().removeIf(cast -> cast.expires() <= now);
        data.casts.put(castId, new CapturedFocus(focus.copy(), now + CAPTURE_LIFETIME));
        data.setDirty();
    }

    public static ItemStack focusOf(ServerLevel level, UUID castId) {
        ServerLevel storageLevel = level.getServer().overworld();
        var data = storageLevel.getDataStorage().computeIfAbsent(FACTORY, ID);
        CapturedFocus cast = data.casts.get(castId);
        if (cast == null || cast.expires() <= storageLevel.getGameTime()) return ItemStack.EMPTY;
        return cast.focus().copy();
    }

    private static SourceFocusCasts load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new SourceFocusCasts();
        for (Tag entry : tag.getList("casts", Tag.TAG_COMPOUND)) {
            CompoundTag cast = (CompoundTag) entry;
            if (!cast.hasUUID("id")) continue;
            ItemStack focus = ItemStack.parseOptional(registries, cast.getCompound("focus"));
            if (!focus.isEmpty()) data.casts.put(cast.getUUID("id"), new CapturedFocus(focus, cast.getLong("expires")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var entries = new ListTag();
        casts.forEach((id, cast) -> {
            var entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.put("focus", cast.focus().save(registries));
            entry.putLong("expires", cast.expires());
            entries.add(entry);
        });
        tag.put("casts", entries);
        return tag;
    }
}
