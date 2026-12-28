package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCritterTables.RitualSealConfig;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.items.RitualTablet;
import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealFilter;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;
import java.util.Optional;

/**
 * Ritual seal: on a redstone pulse a golem fetches a Ritual Tablet from a container in the seal area, sets it in the
 * nearby Ritual Brazier and starts the ritual. The filter slot picks the ritual; with an empty filter any tablet is used.
 * A brazier that already holds an unstarted ritual is simply started.
 */
public class RitualSealBehavior implements ISealBehavior {
    public static final String CARRIED_KEY = "ars_thaumaturgia_ritual_tablet";
    /** The tablet itself, so that one with a name of its own comes back as it was. */
    private static final String STACK_KEY = CARRIED_KEY + "_stack";
    private static final String SEAL_KEY = "ars_thaumaturgia_ritual_seal";
    public static final int STAGE_FETCH = 0;
    public static final int STAGE_SET = 1;
    public static final int STAGE_START = 2;

    private @Nullable Task pending;
    /** Null until the first look, so a signal that was already on does not count as a pulse. */
    private @Nullable Boolean wasPowered;
    private boolean armed;
    private int timer;

    public static final MapCodec<RitualSealBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("ritual_powered").forGetter(b -> Optional.ofNullable(b.wasPowered)),
            Codec.BOOL.optionalFieldOf("ritual_armed", false).forGetter(b -> b.armed)
    ).apply(i, RitualSealBehavior::new));

    public RitualSealBehavior() {}

    private RitualSealBehavior(Optional<Boolean> powered, boolean armed) {
        this.wasPowered = powered.orElse(null);
        this.armed = armed;
    }

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        if (!level.isAreaLoaded(seal.pos().pos(), 2)) return;
        RitualSealConfig cfg = ATCritterTables.ritualSeal();
        boolean powered = powered(level, seal);
        if (wasPowered == null || powered != wasPowered) {
            if (powered && wasPowered != null) armed = true;
            wasPowered = powered;
            save(level, seal);
        }
        if (pending != null && !pending.isEnded()) {
            if (pending.data() != STAGE_SET || GolemCargo.carrierReady(level, seal.pos(), SEAL_KEY, pending)) return;
            pending.end();
        }
        pending = null;
        if (!armed || ++timer < cfg.scanTicks()) return;
        timer = 0;
        BlockPos brazierPos = findBrazier(level, seal, cfg);
        RitualBrazierTile brazier = brazierPos == null ? null : brazier(level, brazierPos);
        IGolemAPI carrier = GolemCargo.carrier(level, seal.pos(), SEAL_KEY);
        if (brazier == null) {
            if (carrier != null) dropCarried(level, carrier);
            disarm(level, seal);
            return;
        }
        ResourceLocation wanted = wantedRitual(seal);
        if (carrier != null) {
            if (brazier.ritual == null && (wanted == null || wanted.equals(carried(carrier)))) {
                queueSet(level, seal, brazierPos, carrier);
                return;
            }
            dropCarried(level, carrier);
        }
        if (brazier.ritual != null) {
            boolean idle = !brazier.ritual.isRunning() && !brazier.ritual.isDone();
            if (idle && (wanted == null || wanted.equals(brazier.ritual.getRegistryName()))) queue(level, seal, brazierPos, STAGE_START);
            else disarm(level, seal);
            return;
        }
        BlockPos store = findStore(level, seal, brazierPos, usable(level, brazierPos, wanted), cfg);
        if (store == null) {
            disarm(level, seal);
            return;
        }
        queue(level, seal, store, STAGE_FETCH);
    }

    private void disarm(ServerLevel level, ISealEntity seal) {
        armed = false;
        save(level, seal);
    }

    private static void save(ServerLevel level, ISealEntity seal) {
        level.getChunkAt(seal.pos().pos()).setUnsaved(true);
    }

    private void queueSet(ServerLevel level, ISealEntity seal, BlockPos brazierPos, IGolemAPI golem) {
        queue(level, seal, brazierPos, STAGE_SET);
        pending.assignTo(golem.asEntity().getUUID());
    }

    private void queue(ServerLevel level, ISealEntity seal, BlockPos pos, int stage) {
        Task task = Task.atBlock(seal.pos(), pos);
        task.setData(stage);
        task.setPriority(seal.priority());
        GolemHelper.addGolemTask(level, task);
        pending = task;
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        if (task.data() == STAGE_SET) return carried(golem) != null && !GolemCargo.busyElsewhere(golem, seal.pos(), SEAL_KEY);
        return task.data() != STAGE_FETCH || !GolemCargo.busyElsewhere(golem, seal.pos(), SEAL_KEY);
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        RitualSealConfig cfg = ATCritterTables.ritualSeal();
        if (task.data() == STAGE_FETCH) {
            ResourceLocation wanted = wantedRitual(seal);
            ResourceLocation held = carried(golem);
            if (held == null || wanted != null && !wanted.equals(held)) {
                dropCarried(level, golem);
                BlockPos target = findBrazier(level, seal, cfg);
                ItemStack took = target == null ? ItemStack.EMPTY : takeTablet(level, task.pos(), usable(level, target, wanted));
                if (took.isEmpty()) {
                    disarm(level, seal);
                    return true;
                }
                setCarried(golem, took);
            }
            GolemCargo.assign(golem, SEAL_KEY, seal.pos());
            BlockPos brazierPos = findBrazier(level, seal, cfg);
            if (brazierPos == null) {
                dropCarried(level, golem);
                disarm(level, seal);
                return true;
            }
            queueSet(level, seal, brazierPos, golem);
            golem.animateSwing();
            return true;
        }
        RitualBrazierTile brazier = brazier(level, task.pos());
        if (task.data() == STAGE_SET) {
            ResourceLocation id = carried(golem);
            ResourceLocation wanted = wantedRitual(seal);
            if (brazier == null || id == null || (wanted != null && !wanted.equals(id)) || !brazier.canTakeAnotherRitual()
                    || FamiliarBinding.wasted(level, task.pos(), id, null).isPresent()) {
                dropCarried(level, golem);
                disarm(level, seal);
                return true;
            }
            brazier.setRitual(id);
            clearCarried(golem);
        }
        ResourceLocation wanted = wantedRitual(seal);
        if (brazier != null && brazier.ritual != null && !brazier.ritual.isRunning() && !brazier.ritual.isDone()
                && (wanted == null || wanted.equals(brazier.ritual.getRegistryName()))) start(brazier);
        golem.animateSwing();
        disarm(level, seal);
        return true;
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        pending = null;
        armed = false;
        IGolemAPI carrier = GolemCargo.carrier(level, seal.pos(), SEAL_KEY);
        if (carrier != null) dropCarried(level, carrier);
    }

    static void start(RitualBrazierTile brazier) {
        try {
            if (brazier.ritual != null && brazier.canRitualStart()) brazier.startRitual();
        } catch (RuntimeException e) {
            ArsThaumaturgia.LOGGER.debug("Ritual seal could not start {}: {}", brazier.ritual, e.toString());
        }
    }

    public static boolean powered(Level level, ISealEntity seal) {
        BlockPos pos = seal.pos().pos();
        return level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.relative(seal.pos().face()));
    }

    /** The ritual named by the filter slot, or null for any tablet. */
    @Nullable
    public static ResourceLocation wantedRitual(ISealEntity seal) {
        ISealFilter filter = seal.filter().orElse(null);
        if (filter == null) return null;
        for (ItemStack s : filter.stacks()) {
            ResourceLocation id = ritualOf(s);
            if (id != null) return id;
        }
        return null;
    }

    @Nullable
    public static ResourceLocation ritualOf(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof RitualTablet tablet) || tablet.ritual == null) return null;
        return tablet.ritual.getRegistryName();
    }

    @Nullable
    public static BlockPos findBrazier(Level level, ISealEntity seal, RitualSealConfig cfg) {
        BlockPos origin = seal.pos().pos();
        int r = cfg.brazierRange();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-r, -r, -r), origin.offset(r, r, r))) {
            if (brazier(level, p) == null) continue;
            double d = p.distSqr(origin);
            if (d < bestDist) {
                bestDist = d;
                best = p.immutable();
            }
        }
        return best;
    }

    /** The tablets worth fetching: what the filter names, or any, but never one this brazier would burn for nothing. */
    private static Predicate<ResourceLocation> usable(Level level, BlockPos brazier, @Nullable ResourceLocation wanted) {
        return id -> (wanted == null || wanted.equals(id)) && FamiliarBinding.wasted(level, brazier, id, null).isEmpty();
    }

    /** A container holding a matching tablet: the seal area first, then storeRange around the brazier. */
    @Nullable
    public static BlockPos findStore(Level level, ISealEntity seal, BlockPos brazierPos, Predicate<ResourceLocation> wanted, RitualSealConfig cfg) {
        if (seal.area() != null && !seal.area().equals(BlockPos.ZERO)) {
            BlockPos hit = storeIn(level, SealArea.bounds(seal), wanted);
            if (hit != null) return hit;
        }
        return storeIn(level, new AABB(brazierPos).inflate(cfg.storeRange()), wanted);
    }

    @Nullable
    private static BlockPos storeIn(Level level, AABB box, Predicate<ResourceLocation> wanted) {
        for (BlockPos p : BlockPos.betweenClosed((int) Math.floor(box.minX), (int) Math.floor(box.minY), (int) Math.floor(box.minZ),
                (int) Math.ceil(box.maxX) - 1, (int) Math.ceil(box.maxY) - 1, (int) Math.ceil(box.maxZ) - 1)) {
            if (!level.isLoaded(p) || level.getBlockEntity(p) == null) continue;
            IItemHandler inv = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
            if (inv != null && slotWith(inv, wanted) >= 0) return p.immutable();
        }
        return null;
    }

    static int slotWith(IItemHandler inv, Predicate<ResourceLocation> wanted) {
        for (int i = 0; i < inv.getSlots(); i++) {
            if (inv.getStackInSlot(i).isEmpty()) continue;
            ResourceLocation id = ritualOf(inv.extractItem(i, 1, true));
            if (id != null && wanted.test(id)) return i;
        }
        return -1;
    }

    static ItemStack takeTablet(ServerLevel level, BlockPos pos, Predicate<ResourceLocation> wanted) {
        if (!level.isLoaded(pos)) return ItemStack.EMPTY;
        IItemHandler inv = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (inv == null) return ItemStack.EMPTY;
        int slot = slotWith(inv, wanted);
        if (slot < 0) return ItemStack.EMPTY;
        ItemStack took = inv.extractItem(slot, 1, false);
        ResourceLocation id = ritualOf(took);
        if (id != null && wanted.test(id)) return took;
        if (!took.isEmpty()) KilnKeeperWork.returnItem(level, pos, inv, slot, took);
        return ItemStack.EMPTY;
    }

    @Nullable
    public static RitualBrazierTile brazier(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof RitualBrazierTile t && !t.isDecorative ? t : null;
    }

    @Nullable
    public static ResourceLocation carried(IGolemAPI golem) {
        CompoundTag data = golem.asEntity().getPersistentData();
        return data.contains(CARRIED_KEY) ? ResourceLocation.tryParse(data.getString(CARRIED_KEY)) : null;
    }

    private static void setCarried(IGolemAPI golem, ItemStack tablet) {
        CompoundTag data = golem.asEntity().getPersistentData();
        data.putString(CARRIED_KEY, ritualOf(tablet).toString());
        data.put(STACK_KEY, tablet.save(golem.asEntity().registryAccess()));
    }

    private static void clearCarried(IGolemAPI golem) {
        CompoundTag data = golem.asEntity().getPersistentData();
        data.remove(CARRIED_KEY);
        data.remove(STACK_KEY);
        GolemCargo.assign(golem, SEAL_KEY, null);
    }

    /** Puts a carried tablet back into the world so it is never lost. */
    static void dropCarried(ServerLevel level, IGolemAPI golem) {
        ResourceLocation id = carried(golem);
        ItemStack tablet = ItemStack.parseOptional(level.registryAccess(), golem.asEntity().getPersistentData().getCompound(STACK_KEY));
        clearCarried(golem);
        if (id == null) return;
        if (tablet.isEmpty()) tablet = tabletFor(id);
        if (tablet.isEmpty()) return;
        var body = golem.asEntity();
        level.addFreshEntity(new ItemEntity(level, body.getX(), body.getY() + 0.5, body.getZ(), tablet));
    }

    static ItemStack tabletFor(ResourceLocation ritual) {
        try {
            var tablet = com.hollingsworth.arsnouveau.api.registry.RitualRegistry.getRitualItemMap().get(ritual);
            return tablet == null ? ItemStack.EMPTY : new ItemStack(tablet);
        } catch (RuntimeException | LinkageError e) {
            return ItemStack.EMPTY;
        }
    }
}
