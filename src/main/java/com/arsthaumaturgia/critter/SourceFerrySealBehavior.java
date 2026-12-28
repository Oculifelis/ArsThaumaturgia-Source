package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.OptionalCompat;
import com.arsthaumaturgia.compat.tinkerer.TinkererCompat;
import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCritterTables.SourceFerryConfig;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.api.source.ISpecialSourceProvider;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Golem seal that carries Source from jars inside its area, or else from jars near the seal, to the block it is placed on.
 * Stage 0 tasks collect at a source jar, stage 1 tasks deliver at the seal.
 */
public class SourceFerrySealBehavior implements ISealBehavior {
    /** Blocks besides Source Jars a golem may draw from. */
    public static final TagKey<Block> SOURCES = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("source_ferry_sources"));
    public static final String CARRIED_KEY = "ars_thaumaturgia_ferry_source";
    private static final String SEAL_KEY = "ars_thaumaturgia_ferry_seal";
    private static final String FROM_KEY = "ars_thaumaturgia_ferry_from";
    public static final int STAGE_COLLECT = 0;
    public static final int STAGE_DELIVER = 1;

    private @Nullable Task pending;
    private int timer;

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        SourceFerryConfig cfg = ATCritterTables.sourceFerry();
        if (pending != null && !pending.isEnded()) {
            if (pending.data() != STAGE_DELIVER || GolemCargo.carrierReady(level, seal.pos(), SEAL_KEY, pending)) return;
            pending.end();
        }
        pending = null;
        if (++timer < cfg.scanTicks()) return;
        timer = 0;
        BlockPos dest = seal.pos().pos();
        ISourceCap target = source(level, dest);
        if (target == null || target.receiveSource(1, true) <= 0) return;
        IGolemAPI carrier = GolemCargo.carrier(level, seal.pos(), SEAL_KEY);
        if (carrier != null) {
            queueDelivery(level, seal, carrier);
            return;
        }
        BlockPos provider = findProvider(level, seal, dest);
        // With no jar to draw from, a golem that still holds Source from a removed seal can come and claim the job.
        if (provider == null && strandedNear(level, dest)) provider = dest;
        if (provider == null) return;
        Task task = Task.atBlock(seal.pos(), provider);
        task.setData(STAGE_COLLECT);
        task.setPriority(seal.priority());
        GolemHelper.addGolemTask(level, task);
        pending = task;
    }

    private static boolean strandedNear(ServerLevel level, BlockPos dest) {
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(dest).inflate(GolemCargo.SEARCH_RANGE),
                e -> e.isAlive() && e instanceof IGolemAPI golem && carried(golem) > 0 && GolemCargo.sealOf(golem, SEAL_KEY) == null).isEmpty();
    }

    @Nullable
    public static BlockPos findProvider(ServerLevel level, ISealEntity seal, BlockPos dest) {
        if (seal.area() != null && !seal.area().equals(BlockPos.ZERO)) {
            BlockPos hit = fullestIn(level, SealArea.bounds(seal), dest);
            if (hit != null) return hit;
        }
        return fullestIn(level, new AABB(dest).inflate(ATCritterTables.sourceFerry().range()), dest);
    }

    @Nullable
    private static BlockPos fullestIn(ServerLevel level, AABB box, BlockPos dest) {
        BlockPos best = null;
        int bestAmount = 0;
        for (BlockPos p : BlockPos.betweenClosed((int) box.minX, (int) box.minY, (int) box.minZ, (int) box.maxX - 1, (int) box.maxY - 1, (int) box.maxZ - 1)) {
            if (p.equals(dest) || !level.isLoaded(p) || !mayDraw(level, p) || end(level, p).equals(end(level, dest))) continue;
            ISourceCap cap = source(level, p);
            if (cap != null && cap.getSource() > bestAmount && cap.extractSource(1, true) > 0) {
                bestAmount = cap.getSource();
                best = p.immutable();
            }
        }
        return best;
    }

    /** An interface counts as the block it leads to. */
    private static @Nullable BlockPos end(Level level, BlockPos pos) {
        return OptionalCompat.active(OptionalCompat.TINKERER) ? TinkererCompat.end(level, pos) : pos;
    }

    /** Machines hold Source for their own work, so only jars are emptied. */
    private static boolean mayDraw(Level level, BlockPos pos) {
        pos = end(level, pos);
        return pos != null && (level.getBlockEntity(pos) instanceof SourceJarTile || level.getBlockState(pos).is(SOURCES));
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        int carried = carried(golem);
        if (task.data() == STAGE_DELIVER) return carried > 0 && !GolemCargo.busyElsewhere(golem, seal.pos(), SEAL_KEY);
        if (carried <= 0) return !task.pos().equals(seal.pos().pos());
        return !GolemCargo.busyElsewhere(golem, seal.pos(), SEAL_KEY);
    }

    private void queueDelivery(ServerLevel level, ISealEntity seal, IGolemAPI golem) {
        Task deliver = Task.atBlock(seal.pos(), seal.pos().pos());
        deliver.setData(STAGE_DELIVER);
        deliver.setPriority(seal.priority());
        deliver.assignTo(golem.asEntity().getUUID());
        GolemHelper.addGolemTask(level, deliver);
        pending = deliver;
    }

    @Override
    public void onRemoved(ServerLevel level, ISealEntity seal) {
        pending = null;
        IGolemAPI carrier = GolemCargo.carrier(level, seal.pos(), SEAL_KEY);
        if (carrier != null) returnCarried(level, carrier);
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        SourceFerryConfig cfg = ATCritterTables.sourceFerry();
        if (task.data() == STAGE_COLLECT) {
            ISourceCap target = source(level, seal.pos().pos());
            int room = target == null ? 0 : target.receiveSource(cfg.transferPerVisit(), true);
            int want = Math.min(cfg.transferPerVisit(), room) - carried(golem);
            if (want > 0 && !task.pos().equals(seal.pos().pos())) collect(level, task.pos(), golem, want);
            if (carried(golem) <= 0) return true;
            GolemCargo.assign(golem, SEAL_KEY, seal.pos());
            queueDelivery(level, seal, golem);
            return true;
        }
        deliver(level, seal.pos().pos(), golem);
        return true;
    }

    public static int collect(Level level, BlockPos pos, IGolemAPI golem, int max) {
        max = Math.min(max, Integer.MAX_VALUE - carried(golem));
        if (max <= 0) return 0;
        ISourceCap cap = source(level, pos);
        if (cap == null || !mayDraw(level, pos)) return 0;
        int took = cap.extractSource(max, false);
        if (took > 0) {
            setCarried(golem, carried(golem) + took);
            golem.asEntity().getPersistentData().putLong(FROM_KEY, pos.asLong());
        }
        return took;
    }

    public static int deliver(Level level, BlockPos pos, IGolemAPI golem) {
        ISourceCap cap = source(level, pos);
        int carried = carried(golem);
        if (cap == null || carried <= 0) return 0;
        int put = cap.receiveSource(carried, false);
        setCarried(golem, carried - put);
        return put;
    }

    public static int carried(IGolemAPI golem) {
        return Math.max(0, golem.asEntity().getPersistentData().getInt(CARRIED_KEY));
    }

    public static void setCarried(IGolemAPI golem, int amount) {
        CompoundTag data = golem.asEntity().getPersistentData();
        if (amount <= 0) {
            data.remove(CARRIED_KEY);
            data.remove(FROM_KEY);
            GolemCargo.assign(golem, SEAL_KEY, null);
        } else data.putInt(CARRIED_KEY, amount);
    }

    /**
     * Puts carried Source back into the jar it came from, or else into jars near the golem. What fits nowhere stays
     * with the golem, free for the next Source Ferry seal.
     */
    static void returnCarried(ServerLevel level, IGolemAPI golem) {
        int left = carried(golem);
        if (left <= 0) return;
        setCarried(golem, store(level, golem.asEntity().blockPosition(), takenFrom(golem), left));
        GolemCargo.assign(golem, SEAL_KEY, null);
    }

    /** For a golem that is gone for good: what fits in no jar now waits in the level for one with room. */
    static void returnLost(ServerLevel level, IGolemAPI golem) {
        BlockPos from = takenFrom(golem);
        returnCarried(level, golem);
        SpilledSource.add(level, golem.asEntity().blockPosition(), from, carried(golem));
        setCarried(golem, 0);
    }

    @Nullable
    private static BlockPos takenFrom(IGolemAPI golem) {
        CompoundTag data = golem.asEntity().getPersistentData();
        return data.contains(FROM_KEY) ? BlockPos.of(data.getLong(FROM_KEY)) : null;
    }

    /** Fills the jar the Source came from, then jars near the given place. Returns what did not fit. */
    static int store(ServerLevel level, BlockPos near, @Nullable BlockPos from, int left) {
        ISourceCap first = from == null ? null : source(level, from);
        if (first != null) left -= first.receiveSource(left, false);
        if (left <= 0) return 0;
        for (ISpecialSourceProvider jar : SourceUtil.canGiveSource(near, level, ATCritterTables.sourceFerry().range())) {
            var tile = jar.getSource();
            int before = tile.getSource();
            tile.addSource(left);
            left -= Math.max(0, tile.getSource() - before);
            if (left <= 0) return 0;
        }
        return left;
    }

    @Nullable
    public static ISourceCap source(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        return level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
    }
}
