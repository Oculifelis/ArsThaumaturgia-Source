package com.arsthaumaturgia.compat.tinkerer;

import com.arsthaumaturgia.data.ATCrossoverTables;
import com.arsthaumaturgia.fx.ATFx;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.thaumaturgictinkerer.TTDataMaps;
import com.thaumaturgictinkerer.TTKRegistry;
import com.thaumaturgictinkerer.summon.MobAspectItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * A mob held in an Ars Containment Jar yields its Soul Aspects when the jar is fed Source from nearby jars. Which mob
 * gives which aspect comes from Tinkerer's own {@code mob_aspects} data map; {@code crossover/soul_siphon.json} sets the
 * rate, the Source cost and per-mob overrides (an empty list stops a mob).
 */
public final class SoulSiphon {
    private static final ParticleColor SOUL = new ParticleColor(150, 220, 255);

    private SoulSiphon() {}

    public static void tick(MobJarTile jar) {
        if (!(jar.getLevel() instanceof ServerLevel level)) return;
        int every = Math.max(20, ATCrossoverTables.i("soul_siphon", "interval", 600));
        BlockPos pos = jar.getBlockPos();
        if (level.getGameTime() % every != Math.floorMod(pos.hashCode(), every)) return;
        siphon(level, jar);
    }

    /** One yield, if the jar holds a mob with Soul Aspects and enough Source is nearby. Returns the item made. */
    public static ItemStack siphon(ServerLevel level, MobJarTile jar) {
        Entity mob = jar.getEntity();
        if (mob == null) return ItemStack.EMPTY;
        List<String> kinds = kinds(mob.getType());
        if (kinds.isEmpty()) return ItemStack.EMPTY;
        Item item;
        try {
            item = TTKRegistry.mobAspect(kinds.get(level.random.nextInt(kinds.size())), MobAspectItem.Grade.PLAIN);
        } catch (RuntimeException unknownKind) {
            return ItemStack.EMPTY;
        }
        if (item == null || item == net.minecraft.world.item.Items.AIR) return ItemStack.EMPTY;
        BlockPos pos = jar.getBlockPos();
        int cost = ATCrossoverTables.i("soul_siphon", "source_cost", 200);
        if (cost > 0 && SourceUtil.takeSourceMultipleWithParticles(pos, level, ATCrossoverTables.i("soul_siphon", "range", 6), cost) == null) {
            return ItemStack.EMPTY;
        }
        ItemStack out = new ItemStack(item);
        deliver(level, pos, out.copy());
        ATFx.spawnBurst(level, pos, SOUL, ATFx.SOURCE_VIOLET, 6);
        return out;
    }

    static List<String> kinds(EntityType<?> type) {
        JsonObject mobs = ATCrossoverTables.obj("soul_siphon", "mobs");
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        if (mobs.has(id) && mobs.get(id).isJsonArray()) {
            List<String> out = new ArrayList<>();
            for (JsonElement e : mobs.getAsJsonArray(id)) out.add(e.getAsString());
            return out;
        }
        List<String> base = type.builtInRegistryHolder().getData(TTDataMaps.MOB_ASPECTS);
        return base == null ? List.of() : base;
    }

    private static void deliver(ServerLevel level, BlockPos pos, ItemStack stack) {
        IItemHandler below = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.below(), Direction.UP);
        if (below != null) stack = ItemHandlerHelper.insertItem(below, stack, false);
        if (stack.isEmpty()) return;
        ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, stack);
        drop.setDeltaMovement(0, 0.1, 0);
        level.addFreshEntity(drop);
    }
}
