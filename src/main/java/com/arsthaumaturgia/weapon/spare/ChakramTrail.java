package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.piece.PieceData;
import com.hollingsworth.arsnouveau.client.particle.GlowParticleData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A piece of the trail behind Chakram A. It hurts creatures inside it every half second until it fades. Never saved. */
public class ChakramTrail extends Entity {
    static final int HURT_EVERY = 10;

    private @Nullable ServerPlayer owner;

    public ChakramTrail(EntityType<? extends ChakramTrail> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static void leave(ServerLevel level, ServerPlayer owner, Vec3 at) {
        ChakramTrail trail = new ChakramTrail(LanceContent.CHAKRAM_TRAIL.get(), level);
        trail.owner = owner;
        trail.setPos(at.x, at.y - trail.getBbHeight() / 2, at.z);
        level.addFreshEntity(trail);
    }

    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel level)) return;
        if (owner == null || owner.isRemoved() || owner.level() != level || tickCount > PieceData.whole("boss_lances.trail_ticks")) {
            discard();
            return;
        }
        if (tickCount % 3 == 1 && ATFx.enabled()) {
            level.sendParticles(GlowParticleData.createData(ATFx.FLUX_MAGENTA, 0.25F, 0.8F, 14), getX(), getY(0.5), getZ(), 2, 0.35, 0.15, 0.35, 0.01);
        }
        // Every piece hurts on the same tick, so a creature standing in two of them is hurt once.
        if (level.getGameTime() % HURT_EVERY != 0) return;
        float damage = (float) PieceData.number("boss_lances.trail_damage");
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox(), e -> ChargedLanceItem.foe(owner, e))) {
            target.hurt(damageSources().indirectMagic(this, owner), damage);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
