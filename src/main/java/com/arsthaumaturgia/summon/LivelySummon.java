package com.arsthaumaturgia.summon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/** A summon with a model of its own: it appears, stands, moves, does one special move, and folds up when it dies or its time is over. */
public abstract class LivelySummon extends ATSummon {
    protected static final String MAIN = "main";
    private static final int BLEND_TICKS = 5;
    private static final RawAnimation SPAWN = RawAnimation.begin().thenPlayAndHold("spawn");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation SPIN = RawAnimation.begin().thenLoop("spin");
    private static final EntityDataAccessor<Boolean> FRESH = SynchedEntityData.defineId(LivelySummon.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LEAVING = SynchedEntityData.defineId(LivelySummon.class, EntityDataSerializers.BOOLEAN);

    private final RawAnimation move;
    private final String special;
    private final int spawnTicks;
    private final int deathTicks;
    /** Client only: how fast it goes, smoothed. */
    private float pace;

    protected LivelySummon(EntityType<? extends LivelySummon> type, Level level, String move, String special, int spawnTicks, int deathTicks) {
        super(type, level);
        this.move = RawAnimation.begin().thenLoop(move);
        this.special = special;
        this.spawnTicks = spawnTicks;
        this.deathTicks = deathTicks;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FRESH, true);
        builder.define(LEAVING, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("fresh", entityData.get(FRESH));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FRESH, tag.getBoolean("fresh"));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            pace = Mth.lerp(0.3F, pace, (float) Math.hypot(getX() - xo, getZ() - zo));
            return;
        }
        if (tickCount >= spawnTicks) entityData.set(FRESH, false);
        entityData.set(LEAVING, getTicksLeft() <= deathTicks);
    }

    @Override
    protected void tickDeath() {
        if (++deathTime < deathTicks || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    /** Shows the cast or the stomp to everyone near. */
    protected void showSpecial() {
        if (!level().isClientSide) triggerAnim(MAIN, special);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, MAIN, 0, state -> {
            boolean gone = deathTime > 0 || entityData.get(LEAVING);
            boolean fresh = !gone && entityData.get(FRESH);
            state.getController().transitionLength(fresh ? 0 : BLEND_TICKS);
            return state.setAndContinue(gone ? DEATH : fresh ? SPAWN : pace > 0.015F ? move : IDLE);
        }).triggerableAnim(special, RawAnimation.begin().thenPlay(special)));
        // The gems turn on their own, so no other move stops or jerks them.
        controllers.add(new AnimationController<>(this, "spin", 0, state -> state.setAndContinue(SPIN)));
    }
}
