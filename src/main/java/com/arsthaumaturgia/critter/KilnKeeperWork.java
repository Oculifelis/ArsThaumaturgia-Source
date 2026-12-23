package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.data.ATGolemTables;
import com.arsthaumaturgia.data.ATGolemTables.KilnConfig;
import com.arsthaumaturgia.data.ATGolemTables.WorkConfig;
import com.hollingsworth.arsnouveau.common.block.tile.VolcanicSourcelinkTile;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Kiln Keeper work trait: keeps furnaces, blast furnaces, smokers and Volcanic Sourcelinks in the golem's work area
 * fuelled from chests in the same area. Radius, fuels and target blocks come from {@code golem_kiln/defaults.json}.
 */
public final class KilnKeeperWork {
    private KilnKeeperWork() {}

    /** Targets and stores in the golem's work areas: index 0 targets, index 1 stores. */
    public static java.util.List<Set<BlockPos>> scan(ServerLevel level, IGolemAPI golem, KilnConfig cfg) {
        WorkConfig area = new WorkConfig(cfg.pulseTicks(), cfg.radius(), cfg.sealRange(), 0, 0, 0, 0, 0);
        TagKey<Block> targetTag = TagKey.create(Registries.BLOCK, cfg.targets());
        Set<BlockPos> targets = new LinkedHashSet<>();
        Set<BlockPos> stores = new LinkedHashSet<>();
        for (AABB box : ArchwoodGolemEvents.workAreas(level, golem, area, null)) {
            ArchwoodGolemEvents.forEachIn(box, pos -> {
                if (!level.isLoaded(pos)) return;
                BlockEntity be = level.getBlockEntity(pos);
                if (be == null) return;
                if (level.getBlockState(pos).is(targetTag)) targets.add(pos.immutable());
                else if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null) stores.add(pos.immutable());
            });
        }
        return java.util.List.of(targets, stores);
    }

    public static void pulse(ServerLevel level, IGolemAPI golem) {
        KilnConfig cfg = ATGolemTables.kiln();
        var found = scan(level, golem, cfg);
        Set<BlockPos> targets = found.get(0);
        Set<BlockPos> stores = found.get(1);
        if (targets.isEmpty() || stores.isEmpty()) return;
        int[] budget = {cfg.itemsPerPulse()};
        for (BlockPos target : targets) {
            if (budget[0] <= 0) break;
            int moved = feed(level, target, stores, cfg, budget[0]);
            if (moved > 0) {
                budget[0] -= moved;
                golem.animateSwing();
                level.sendParticles(ParticleTypes.FLAME, target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5, 6, 0.25, 0.1, 0.25, 0.01);
            }
        }
    }

    /** Moves fuel into one target; returns the number of items moved. */
    public static int feed(ServerLevel level, BlockPos target, Set<BlockPos> stores, KilnConfig cfg, int budget) {
        if (budget <= 0 || !level.isLoaded(target)) return 0;
        BlockEntity be = level.getBlockEntity(target);
        if (be instanceof VolcanicSourcelinkTile link) return feedSourcelink(level, target, link, stores, cfg);
        IItemHandler fuelSlot = level.getCapability(Capabilities.ItemHandler.BLOCK, target, Direction.NORTH);
        if (fuelSlot == null) return 0;
        int have = 0;
        ItemStack current = ItemStack.EMPTY;
        for (int i = 0; i < fuelSlot.getSlots(); i++) {
            ItemStack s = fuelSlot.getStackInSlot(i);
            if (!s.isEmpty()) {
                have += s.getCount();
                current = s;
            }
        }
        int want = Math.min(budget, cfg.keepStocked() - have);
        if (want <= 0) return 0;
        int moved = 0;
        for (BlockPos store : stores) {
            if (!level.isLoaded(store)) continue;
            IItemHandler inv = level.getCapability(Capabilities.ItemHandler.BLOCK, store, null);
            if (inv == null) continue;
            for (int i = 0; i < inv.getSlots() && moved < want; i++) {
                ItemStack s = inv.getStackInSlot(i);
                if (s.isEmpty() || !isFuel(s, cfg) || s.getBurnTime(RecipeType.SMELTING) <= 0) continue;
                if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, s)) continue;
                ItemStack pulled = inv.extractItem(i, want - moved, true);
                if (pulled.isEmpty()) continue;
                ItemStack left = insert(fuelSlot, pulled, true);
                int n = pulled.getCount() - left.getCount();
                if (n <= 0) continue;
                ItemStack real = inv.extractItem(i, n, false);
                ItemStack back = insert(fuelSlot, real, false);
                moved += real.getCount() - back.getCount();
                if (!back.isEmpty()) returnItem(level, store, inv, i, back);
                if (current.isEmpty()) current = real.copy();
            }
            if (moved >= want) break;
        }
        return moved;
    }

    static int feedSourcelink(ServerLevel level, BlockPos pos, VolcanicSourcelinkTile link, Set<BlockPos> stores, KilnConfig cfg) {
        if (!link.canAcceptSource()) return 0;
        AABB top = new AABB(pos).inflate(1.0);
        if (!level.getEntitiesOfClass(ItemEntity.class, top, e -> e.isAlive() && link.getSourceValue(e.getItem()) > 0).isEmpty()) return 0;
        for (BlockPos store : stores) {
            if (!level.isLoaded(store)) continue;
            IItemHandler inv = level.getCapability(Capabilities.ItemHandler.BLOCK, store, null);
            if (inv == null) continue;
            for (int i = 0; i < inv.getSlots(); i++) {
                ItemStack s = inv.getStackInSlot(i);
                if (s.isEmpty() || !isFuel(s, cfg)) continue;
                ItemStack one = s.copyWithCount(1);
                int value = link.getSourceValue(one);
                if (value <= 0 || link.getSource() + value > link.getMaxSource()) continue;
                ItemStack real = inv.extractItem(i, 1, false);
                if (real.isEmpty()) continue;
                ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, real);
                drop.setDeltaMovement(0, 0, 0);
                drop.setPickUpDelay(40);
                if (!level.addFreshEntity(drop)) {
                    returnItem(level, store, inv, i, real);
                    return 0;
                }
                return 1;
            }
        }
        return 0;
    }

    /** Output-only slots may reject a rollback. Leave the remainder at the store. */
    static void returnItem(ServerLevel level, BlockPos store, IItemHandler inv, int slot, ItemStack stack) {
        ItemStack left = inv.insertItem(slot, stack, false);
        if (!left.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, store.getX(), store.getY(), store.getZ(), left);
    }

    private static ItemStack insert(IItemHandler handler, ItemStack stack, boolean simulate) {
        ItemStack left = stack.copy();
        for (int i = 0; i < handler.getSlots() && !left.isEmpty(); i++) left = handler.insertItem(i, left, simulate);
        return left;
    }

    static boolean isFuel(ItemStack stack, KilnConfig cfg) {
        if (cfg.fuels().isEmpty()) return true;
        for (String f : cfg.fuels()) {
            if (f.startsWith("#")) {
                ResourceLocation id = ResourceLocation.tryParse(f.substring(1));
                if (id != null && stack.is(TagKey.create(Registries.ITEM, id))) return true;
            } else {
                ResourceLocation id = ResourceLocation.tryParse(f);
                Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
                if (item != null && stack.is(item)) return true;
            }
        }
        return false;
    }
}
