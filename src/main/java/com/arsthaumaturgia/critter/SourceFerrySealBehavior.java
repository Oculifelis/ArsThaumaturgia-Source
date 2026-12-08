package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCritterTables.SourceFerryConfig;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealBehavior;
import com.leclowndu93150.thaumaturge.api.golems.seals.ISealEntity;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealArea;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Golem seal that carries Source from jars inside its area to the block the seal is placed on.
 * Stage 0 tasks collect at a source jar, stage 1 tasks deliver at the seal.
 */
public class SourceFerrySealBehavior implements ISealBehavior {
    public static final String CARRIED_KEY = "ars_thaumaturgia_ferry_source";
    public static final int STAGE_COLLECT = 0;
    public static final int STAGE_DELIVER = 1;

    private @Nullable Task pending;
    private int timer;

    @Override
    public void tick(ServerLevel level, ISealEntity seal) {
        SourceFerryConfig cfg = ATCritterTables.sourceFerry();
        if (pending != null && !pending.isEnded()) return;
        pending = null;
        if (++timer < cfg.scanTicks()) return;
        timer = 0;
        BlockPos dest = seal.pos().pos();
        ISourceCap target = source(level, dest);
        if (target == null || target.getSource() >= target.getMaxSource()) return;
        BlockPos provider = findProvider(level, seal, dest);
        if (provider == null) return;
        Task task = Task.atBlock(seal.pos(), provider);
        task.setData(STAGE_COLLECT);
        task.setPriority(seal.priority());
        GolemHelper.addGolemTask(level, task);
        pending = task;
    }

    @Nullable
    public static BlockPos findProvider(ServerLevel level, ISealEntity seal, BlockPos dest) {
        SourceFerryConfig cfg = ATCritterTables.sourceFerry();
        AABB box = seal.area() != null && !seal.area().equals(BlockPos.ZERO)
                ? SealArea.bounds(seal)
                : new AABB(dest).inflate(cfg.range());
        BlockPos best = null;
        int bestAmount = 0;
        for (BlockPos p : BlockPos.betweenClosed((int) box.minX, (int) box.minY, (int) box.minZ, (int) box.maxX - 1, (int) box.maxY - 1, (int) box.maxZ - 1)) {
            if (p.equals(dest) || level.getBlockEntity(p) == null) continue;
            ISourceCap cap = source(level, p);
            if (cap != null && cap.getSource() > bestAmount) {
                bestAmount = cap.getSource();
                best = p.immutable();
            }
        }
        return best;
    }

    @Override
    public boolean canPerform(ISealEntity seal, IGolemAPI golem, Task task) {
        int carried = carried(golem);
        return task.data() != STAGE_DELIVER || carried > 0;
    }

    @Override
    public boolean completeTask(ServerLevel level, ISealEntity seal, IGolemAPI golem, Task task) {
        SourceFerryConfig cfg = ATCritterTables.sourceFerry();
        if (task.data() == STAGE_COLLECT) {
            ISourceCap target = source(level, seal.pos().pos());
            int room = target == null ? 0 : Math.max(0, target.getMaxSource() - target.getSource());
            int want = Math.min(cfg.transferPerVisit(), room) - carried(golem);
            if (want > 0) collect(level, task.pos(), golem, want);
            if (carried(golem) <= 0) return true;
            Task deliver = Task.atBlock(seal.pos(), seal.pos().pos());
            deliver.setData(STAGE_DELIVER);
            deliver.setPriority(seal.priority());
            GolemHelper.addGolemTask(level, deliver);
            pending = deliver;
            return true;
        }
        deliver(level, seal.pos().pos(), golem);
        return true;
    }

    public static int collect(Level level, BlockPos pos, IGolemAPI golem, int max) {
        ISourceCap cap = source(level, pos);
        if (cap == null) return 0;
        int took = cap.extractSource(max, false);
        if (took > 0) setCarried(golem, carried(golem) + took);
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
        return golem.asEntity().getPersistentData().getInt(CARRIED_KEY);
    }

    public static void setCarried(IGolemAPI golem, int amount) {
        CompoundTag data = golem.asEntity().getPersistentData();
        if (amount <= 0) data.remove(CARRIED_KEY); else data.putInt(CARRIED_KEY, amount);
    }

    @Nullable
    public static ISourceCap source(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        return level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
    }
}
