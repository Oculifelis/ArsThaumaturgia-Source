package com.arsthaumaturgia.critter;

import com.leclowndu93150.thaumaturge.api.golems.GolemDispatch;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealPos;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import org.jetbrains.annotations.Nullable;

/** Remembers which seal a golem carries something for, so the job can go on after a reload and nothing is lost with the golem. */
final class GolemCargo {
    static final double SEARCH_RANGE = 64.0;

    private GolemCargo() {}

    static void assign(IGolemAPI golem, String key, @Nullable SealPos seal) {
        var data = golem.asEntity().getPersistentData();
        if (seal == null) data.remove(key);
        else SealPos.CODEC.encodeStart(NbtOps.INSTANCE, seal).result().ifPresent(tag -> data.put(key, tag));
    }

    @Nullable
    static SealPos sealOf(IGolemAPI golem, String key) {
        var data = golem.asEntity().getPersistentData();
        return data.contains(key) ? SealPos.CODEC.parse(NbtOps.INSTANCE, data.get(key)).result().orElse(null) : null;
    }

    /** The golem carrying something for this seal, if it is loaded. */
    @Nullable
    static IGolemAPI carrier(ServerLevel level, SealPos seal, String key) {
        for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, new AABB(seal.pos()).inflate(SEARCH_RANGE),
                e -> e.isAlive() && e instanceof IGolemAPI golem && seal.equals(sealOf(golem, key)))) {
            return (IGolemAPI) body;
        }
        return null;
    }

    /** True while the golem that has to finish this task is around and still carries for the seal. */
    static boolean carrierReady(ServerLevel level, SealPos seal, String key, Task task) {
        return task.assignedGolem() != null && level.getEntity(task.assignedGolem()) instanceof IGolemAPI golem
                && golem.asEntity().isAlive() && seal.equals(sealOf(golem, key));
    }

    /** True when the golem still has to deliver something for another seal. */
    static boolean busyElsewhere(IGolemAPI golem, SealPos seal, String key) {
        SealPos other = sealOf(golem, key);
        return other != null && !other.equals(seal) && GolemDispatch.sealAt(golem.asEntity().level(), other).isPresent();
    }

    /** A golem that dies or is picked up gives back what it carried. */
    static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof IGolemAPI golem)) return;
        var reason = event.getEntity().getRemovalReason();
        if (reason == null || !reason.shouldDestroy()) return;
        giveBack(level, golem);
    }

    /** Both parts empty the golem first, so a second call gives nothing. */
    static void giveBack(ServerLevel level, IGolemAPI golem) {
        RitualSealBehavior.dropCarried(level, golem);
        SourceFerrySealBehavior.returnLost(level, golem);
    }
}
