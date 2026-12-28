package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.registry.ATRegistry;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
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

/** The source focus and the Source a cast may still pay out follow Thaumaturge's cast ID, including saved spell carriers. */
public final class SourceFocusCasts extends SavedData {
    private static final String ID = "ars_thaumaturgia_source_casts";
    private static final long CAPTURE_LIFETIME = 20L * 60 * 10;
    private static final Factory<SourceFocusCasts> FACTORY = new Factory<>(SourceFocusCasts::new, SourceFocusCasts::load);
    private final Map<UUID, CapturedFocus> casts = new HashMap<>();

    private final Map<UUID, ReturnPool> returns = new HashMap<>();
    /** Casts that gave Mana back, and when each may be forgotten. */
    private final Map<UUID, Long> refunds = new HashMap<>();

    /** {@code tap} holds what the cast already drew and used up, as {@code CastTap} writes it. */
    private record CapturedFocus(ItemStack focus, long expires, int hits, boolean delivered, int paid, int seconds, boolean echo,
            CompoundTag tap) {}

    private record ReturnPool(int source, long expires) {}

    public static void capture(ServerLevel level, UUID castId, ItemStack focus, Spell spell) {
        if (!focus.has(ATRegistry.BOUND_ARS_SPELL.get())) return;
        var design = ArsBridgeDesign.of(spell, level.registryAccess());
        ServerLevel storageLevel = level.getServer().overworld();
        var data = storageLevel.getDataStorage().computeIfAbsent(FACTORY, ID);
        long now = storageLevel.getGameTime();
        data.casts.values().removeIf(cast -> cast.expires() <= now);
        data.casts.put(castId, new CapturedFocus(focus.copy(), now + CAPTURE_LIFETIME, design.hits(), design.delivered() == design.bridges(),
                design.hits(), design.seconds(), GlyphEchoBehavior.has(spell), new CompoundTag()));
        data.setDirty();
    }

    /**
     * Uses up one of the landings this cast paid for; false when none is left. While a cloud lasts, blocks only get the
     * landings that a creature could no longer use in the time left.
     */
    public static boolean takeHit(ServerLevel level, UUID castId, boolean block) {
        ServerLevel storageLevel = level.getServer().overworld();
        var data = storageLevel.getDataStorage().computeIfAbsent(FACTORY, ID);
        CapturedFocus cast = data.casts.get(castId);
        if (cast == null || cast.hits() <= 0) return false;
        if (block && cast.seconds() > 0) {
            long passed = storageLevel.getGameTime() - (cast.expires() - CAPTURE_LIFETIME);
            double left = Math.max(0, 1 - passed / (cast.seconds() * 20.0));
            if (cast.hits() - 1 < cast.paid() * left) return false;
        }
        data.casts.put(castId, new CapturedFocus(cast.focus(), cast.expires(), cast.hits() - 1, cast.delivered(),
                cast.paid(), cast.seconds(), cast.echo(), cast.tap()));
        data.setDirty();
        return true;
    }

    /** True when every Ars part of this cast sits below a delivery. */
    public static boolean delivered(ServerLevel level, UUID castId) {
        CapturedFocus cast = level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, ID).casts.get(castId);
        return cast != null && cast.delivered();
    }

    /** True when this cast paid for Glyph Echo. */
    public static boolean echoes(ServerLevel level, UUID castId) {
        CapturedFocus cast = level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, ID).casts.get(castId);
        return cast != null && cast.echo();
    }

    /** What {@link #keepTap} last kept for this cast. */
    public static CompoundTag tapOf(ServerLevel level, UUID castId) {
        CapturedFocus cast = level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, ID).casts.get(castId);
        return cast == null ? new CompoundTag() : cast.tap().copy();
    }

    /** Saves what the cast drew and used up, so that a delivery still in flight at a restart does not pay or take it again. */
    public static void keepTap(ServerLevel level, UUID castId, CompoundTag tap) {
        var data = level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        data.casts.computeIfPresent(castId, (id, cast) -> new CapturedFocus(cast.focus(), cast.expires(), cast.hits(), cast.delivered(),
                cast.paid(), cast.seconds(), cast.echo(), tap));
        data.setDirty();
    }

    public static ItemStack focusOf(ServerLevel level, UUID castId) {
        ServerLevel storageLevel = level.getServer().overworld();
        var data = storageLevel.getDataStorage().computeIfAbsent(FACTORY, ID);
        CapturedFocus cast = data.casts.get(castId);
        if (cast == null || cast.expires() <= storageLevel.getGameTime()) return ItemStack.EMPTY;
        return cast.focus().copy();
    }

    /** Sets how much Source every Source Bloom hit and Essentia Siphon crystal of this cast may be worth together. */
    public static void fundReturn(ServerLevel level, UUID castId, int source) {
        if (source <= 0) return;
        ServerLevel storageLevel = level.getServer().overworld();
        var data = storageLevel.getDataStorage().computeIfAbsent(FACTORY, ID);
        long now = storageLevel.getGameTime();
        data.returns.values().removeIf(pool -> pool.expires() <= now);
        data.returns.put(castId, new ReturnPool(source, now + CAPTURE_LIFETIME));
        data.setDirty();
    }

    /** The Source this cast can still give back. */
    public static int returnLeft(ServerLevel level, UUID castId) {
        ServerLevel storageLevel = level.getServer().overworld();
        var data = storageLevel.getDataStorage().computeIfAbsent(FACTORY, ID);
        ReturnPool pool = data.returns.get(castId);
        return pool == null || pool.expires() <= storageLevel.getGameTime() ? 0 : pool.source();
    }

    public static void spendReturn(ServerLevel level, UUID castId, int source) {
        var data = level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        data.returns.computeIfPresent(castId, (id, pool) ->
                pool.source() > source ? new ReturnPool(pool.source() - source, pool.expires()) : null);
        data.setDirty();
    }

    /** True the first time a cast asks. It is remembered until the cast has not asked for the whole lifetime. */
    public static boolean firstRefund(ServerLevel level, UUID castId) {
        ServerLevel storageLevel = level.getServer().overworld();
        var data = storageLevel.getDataStorage().computeIfAbsent(FACTORY, ID);
        long now = storageLevel.getGameTime();
        data.refunds.values().removeIf(expires -> expires <= now);
        data.setDirty();
        return data.refunds.put(castId, now + CAPTURE_LIFETIME) == null;
    }

    private static SourceFocusCasts load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new SourceFocusCasts();
        for (Tag entry : tag.getList("casts", Tag.TAG_COMPOUND)) {
            CompoundTag cast = (CompoundTag) entry;
            if (!cast.hasUUID("id")) continue;
            ItemStack focus = ItemStack.parseOptional(registries, cast.getCompound("focus"));
            if (!focus.isEmpty()) data.casts.put(cast.getUUID("id"), new CapturedFocus(focus, cast.getLong("expires"),
                    cast.contains("hits") ? cast.getInt("hits") : 1, cast.getBoolean("delivered"),
                    cast.getInt("paid"), cast.getInt("seconds"), cast.getBoolean("echo"), cast.getCompound("tap")));
        }
        for (Tag entry : tag.getList("blooms", Tag.TAG_COMPOUND)) {
            CompoundTag pool = (CompoundTag) entry;
            if (pool.hasUUID("id")) data.returns.put(pool.getUUID("id"), new ReturnPool(pool.getInt("source"), pool.getLong("expires")));
        }
        for (Tag entry : tag.getList("refunds", Tag.TAG_COMPOUND)) {
            CompoundTag refund = (CompoundTag) entry;
            if (refund.hasUUID("id")) data.refunds.put(refund.getUUID("id"), refund.getLong("expires"));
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
            entry.putInt("hits", cast.hits());
            entry.putBoolean("delivered", cast.delivered());
            entry.putInt("paid", cast.paid());
            entry.putInt("seconds", cast.seconds());
            entry.putBoolean("echo", cast.echo());
            entry.put("tap", cast.tap().copy());
            entries.add(entry);
        });
        tag.put("casts", entries);
        var pools = new ListTag();
        returns.forEach((id, pool) -> {
            var entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putInt("source", pool.source());
            entry.putLong("expires", pool.expires());
            pools.add(entry);
        });
        tag.put("blooms", pools);
        var given = new ListTag();
        refunds.forEach((id, expires) -> {
            var entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putLong("expires", expires);
            given.add(entry);
        });
        tag.put("refunds", given);
        return tag;
    }
}
