package com.arsthaumaturgia.boss.loom;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** One box of the Walking Loom that can be hit. {@link #thread} is the thread it belongs to, or -1 for wood and cloth. */
public final class LoomPart extends PartEntity<WalkingLoom> {
    public static final int BODY = -1;

    public final int thread;
    private final Vec3 offset;
    private final EntityDimensions size;

    LoomPart(WalkingLoom loom, int thread, Vec3 offset, float width, float height) {
        super(loom);
        this.thread = thread;
        this.offset = offset;
        this.size = EntityDimensions.fixed(width, height);
        refreshDimensions();
    }

    /** Moves the box to its place on the turned loom. */
    void follow(float yaw) {
        Vec3 old = position();
        Vec3 at = getParent().position().add(turned(offset, yaw));
        setPos(at);
        xo = xOld = old.x;
        yo = yOld = old.y;
        zo = zOld = old.z;
    }

    static Vec3 turned(Vec3 offset, float yaw) {
        return offset.yRot(-yaw * Mth.DEG_TO_RAD);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        return thread == BODY ? getParent().hurt(source, amount) : getParent().hurtThread(thread, source, amount);
    }

    @Override
    public boolean isPickable() {
        return thread == BODY || !getParent().isCut(thread);
    }

    @Override
    public boolean is(Entity other) {
        return this == other || getParent() == other;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
