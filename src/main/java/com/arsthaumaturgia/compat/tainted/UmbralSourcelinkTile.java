package com.arsthaumaturgia.compat.tainted;

import com.arsthaumaturgia.data.ATCrossoverTables;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hollingsworth.arsnouveau.common.block.tile.SourcelinkTile;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Eats dropped Vitium and Alienis Vis Crystals and nearby taint blocks for Source. Which crystal aspects and items, how
 * much Source each, the block tag and the range are in {@code ars_thaumaturgia/crossover/umbral_sourcelink.json}.
 * Tainted Magic's old Fluxed and Warped Shards still count, for worlds that have some left.
 */
public class UmbralSourcelinkTile extends SourcelinkTile {
    static final String F = "umbral_sourcelink";

    public UmbralSourcelinkTile(BlockPos pos, BlockState state) {
        super(TaintedCompat.UMBRAL_SOURCELINK_BE.get(), pos, state);
    }

    @Override
    public boolean usesEventQueue() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || isDisabled) return;
        int every = Math.max(1, ATCrossoverTables.i(F, "interval", 20));
        if (server.getGameTime() % every != 0) return;
        int range = ATCrossoverTables.i(F, "range", 4);
        eatItems(server, range);
        eatBlocks(server, range);
    }

    public void eatItems(ServerLevel server, int range) {
        JsonObject items = ATCrossoverTables.obj(F, "items");
        JsonObject crystals = ATCrossoverTables.obj(F, "crystals");
        if (items.size() == 0 && crystals.size() == 0) return;
        for (ItemEntity e : server.getEntitiesOfClass(ItemEntity.class, new AABB(worldPosition).inflate(range))) {
            JsonElement v = java.util.Optional.ofNullable(EssentiaCrystalAccess.aspect(e.getItem())).flatMap(Holder::unwrapKey)
                    .map(k -> crystals.get(k.location().toString()))
                    .orElseGet(() -> items.get(BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).toString()));
            if (!e.isAlive() || v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber()) continue;
            int each = v.getAsInt();
            int room = getMaxSource() - getSource();
            int n = Math.min(e.getItem().getCount(), each > 0 ? room / each : 0);
            if (n <= 0) continue;
            if (n == e.getItem().getCount()) e.discard();
            else e.setItem(e.getItem().copyWithCount(e.getItem().getCount() - n));
            addSource(n * each);
            server.sendParticles(ParticleTypes.SQUID_INK, e.getX(), e.getY() + 0.2, e.getZ(), 4, 0.1, 0.1, 0.1, 0.01);
        }
    }

    public void eatBlocks(ServerLevel server, int range) {
        int each = ATCrossoverTables.i(F, "source_per_block", 40);
        if (each <= 0 || getMaxSource() - getSource() < each) return;
        java.util.List<TagKey<Block>> tags = ATCrossoverTables.list(F, "block_tags", java.util.List.of("thaumaturge:taint_blocks"))
                .stream().map(ResourceLocation::tryParse).filter(java.util.Objects::nonNull)
                .map(t -> TagKey.create(Registries.BLOCK, t)).toList();
        int tries = ATCrossoverTables.i(F, "block_tries", 8);
        for (int i = 0; i < tries; i++) {
            BlockPos p = worldPosition.offset(server.random.nextInt(range * 2 + 1) - range,
                    server.random.nextInt(range * 2 + 1) - range, server.random.nextInt(range * 2 + 1) - range);
            if (!server.isLoaded(p)) continue;
            BlockState state = server.getBlockState(p);
            if (tags.stream().noneMatch(state::is)) continue;
            if (!server.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState())) continue;
            server.sendParticles(ParticleTypes.SQUID_INK, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.01);
            addSource(each);
            return;
        }
    }
}
