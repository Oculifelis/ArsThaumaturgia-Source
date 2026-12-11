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

/**
 * Ritual seal: on a redstone pulse a golem fetches a Ritual Tablet from a container in the seal area, sets it in the
 * nearby Ritual Brazier and starts the ritual. The filter slot picks the ritual; with an empty filter any tablet is used.
 * A brazier that already holds an unstarted ritual is simply started.
 */
public class RitualSealBehavior implements ISealBehavior {
    public static final String CARRIED_KEY = "ars_thaumaturgia_ritual_tablet";
    public static final int STAGE_FETCH = 0;
    public static final int STAGE_SET = 1;
    public static final int STAGE_START = 2;

    private @Nullable Task pending;
    private boolean wasPowered;
    private boolean armed;
    private int timer;

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        RitualSealConfig cfg = ATCritterTables.ritualSeal();
        boolean powered = powered(level, seal);
        if (powered && !wasPowered) armed = true;
        wasPowered = powered;
        if (pending != null && !pending.isEnded()) return;
        pending = null;
        if (!armed || ++timer < cfg.scanTicks()) return;
        timer = 0;
        BlockPos brazierPos = findBrazier(level, seal, cfg);
        RitualBrazierTile brazier = brazierPos == null ? null : brazier(level, brazierPos);
        if (brazier == null) {
            armed = false;
            return;
        }
        ResourceLocation wanted = wantedRitual(seal);
        if (brazier.ritual != null) {
            boolean idle = !brazier.ritual.isRunning() && !brazier.ritual.isDone();
            if (idle && (wanted == null || wanted.equals(brazier.ritual.getRegistryName()))) queue(level, seal, brazierPos, STAGE_START);
            else armed = false;
            return;
        }
        BlockPos store = findStore(level, seal, brazierPos, wanted, cfg);
        if (store == null) {
            armed = false;
            return;
        }
        queue(level, seal, store, STAGE_FETCH);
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
        return task.data() != STAGE_SET || carried(golem) != null;
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        RitualSealConfig cfg = ATCritterTables.ritualSeal();
        if (task.data() == STAGE_FETCH) {
            ResourceLocation took = takeTablet(level, task.pos(), wantedRitual(seal));
            if (took == null) {
                armed = false;
                return true;
            }
            setCarried(golem, took);
            BlockPos brazierPos = findBrazier(level, seal, cfg);
            if (brazierPos == null) {
                dropCarried(level, golem);
                armed = false;
                return true;
            }
            queue(level, seal, brazierPos, STAGE_SET);
            golem.animateSwing();
            return true;
        }
        RitualBrazierTile brazier = brazier(level, task.pos());
        if (task.data() == STAGE_SET) {
            ResourceLocation id = carried(golem);
            if (brazier == null || id == null || !brazier.canTakeAnotherRitual()) {
                dropCarried(level, golem);
                armed = false;
                return true;
            }
            brazier.setRitual(id);
            setCarried(golem, null);
        }
        if (brazier != null) start(brazier);
        golem.animateSwing();
        armed = false;
        return true;
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        pending = null;
        armed = false;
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

    /** A container holding a matching tablet: the seal area first, then storeRange around the brazier. */
    @Nullable
    public static BlockPos findStore(Level level, ISealEntity seal, BlockPos brazierPos, @Nullable ResourceLocation wanted, RitualSealConfig cfg) {
        if (seal.area() != null && !seal.area().equals(BlockPos.ZERO)) {
            BlockPos hit = storeIn(level, SealArea.bounds(seal), wanted);
            if (hit != null) return hit;
        }
        return storeIn(level, new AABB(brazierPos).inflate(cfg.storeRange()), wanted);
    }

    @Nullable
    private static BlockPos storeIn(Level level, AABB box, @Nullable ResourceLocation wanted) {
        for (BlockPos p : BlockPos.betweenClosed((int) Math.floor(box.minX), (int) Math.floor(box.minY), (int) Math.floor(box.minZ),
                (int) Math.ceil(box.maxX) - 1, (int) Math.ceil(box.maxY) - 1, (int) Math.ceil(box.maxZ) - 1)) {
            if (!level.isLoaded(p) || level.getBlockEntity(p) == null) continue;
            IItemHandler inv = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
            if (inv != null && slotWith(inv, wanted) >= 0) return p.immutable();
        }
        return null;
    }

    static int slotWith(IItemHandler inv, @Nullable ResourceLocation wanted) {
        for (int i = 0; i < inv.getSlots(); i++) {
            ResourceLocation id = ritualOf(inv.getStackInSlot(i));
            if (id != null && (wanted == null || wanted.equals(id))) return i;
        }
        return -1;
    }

    @Nullable
    static ResourceLocation takeTablet(Level level, BlockPos pos, @Nullable ResourceLocation wanted) {
        IItemHandler inv = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (inv == null) return null;
        int slot = slotWith(inv, wanted);
        if (slot < 0) return null;
        ItemStack took = inv.extractItem(slot, 1, false);
        return ritualOf(took);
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

    public static void setCarried(IGolemAPI golem, @Nullable ResourceLocation ritual) {
        CompoundTag data = golem.asEntity().getPersistentData();
        if (ritual == null) data.remove(CARRIED_KEY); else data.putString(CARRIED_KEY, ritual.toString());
    }

    /** Puts a carried tablet back into the world so it is never lost. */
    static void dropCarried(ServerLevel level, IGolemAPI golem) {
        ResourceLocation id = carried(golem);
        setCarried(golem, null);
        if (id == null) return;
        ItemStack tablet = tabletFor(id);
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
