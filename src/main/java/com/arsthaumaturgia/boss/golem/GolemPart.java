package com.arsthaumaturgia.boss.golem;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.entity.PartEntity;

/** A part of the golem that can be hit: one of its hands, the jar in its chest, or the rest of its body. */
public class GolemPart extends PartEntity<FourArmedGolem> {
    public static final int JAR = -1, BODY = -2;

    /** Its place in {@link FourArmedGolem#LIMBS} for a hand, else {@link #JAR} or {@link #BODY}. */
    public final int hand;
    private final EntityDimensions size;

    GolemPart(FourArmedGolem golem, int hand, float width, float height) {
        super(golem);
        this.hand = hand;
        this.size = EntityDimensions.scalable(width, height);
        refreshDimensions();
    }

    public boolean isJar() {
        return hand == JAR;
    }

    public boolean isHand() {
        return hand >= 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !isInvulnerableTo(source) && getParent().hurtPart(this, source, amount);
    }

    @Override
    public boolean isPickable() {
        return getParent().isAlive();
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
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        throw new UnsupportedOperationException();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
