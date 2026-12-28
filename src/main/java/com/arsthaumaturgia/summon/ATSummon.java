package com.arsthaumaturgia.summon;

import com.hollingsworth.arsnouveau.api.entity.IDispellable;
import com.hollingsworth.arsnouveau.api.entity.ISummon;
import com.hollingsworth.arsnouveau.client.particle.ParticleUtil;
import com.hollingsworth.arsnouveau.common.entity.IFollowingSummon;
import com.hollingsworth.arsnouveau.common.entity.goal.FollowSummonerGoal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.UUID;

/** A creature a glyph calls for a while. It follows its caster, never fights them, and Dispel ends it like any Ars summon. */
public abstract class ATSummon extends PathfinderMob implements ISummon, IFollowingSummon, IDispellable, GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int ticksLeft;
    @Nullable
    private UUID owner;

    protected ATSummon(EntityType<? extends ATSummon> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        // The follow goal needs a navigation, which is only there once the Mob constructor is done.
        if (!level.isClientSide) goalSelector.addGoal(6, new FollowSummonerGoal(this, null, 1.1, 8, followStop()));
    }

    /** How near it comes to its caster, in blocks. Asked for by the constructor, so it may not read fields. */
    protected float followStop() {
        return 3;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && isAlive() && --ticksLeft <= 0) {
            ParticleUtil.spawnPoof(server, blockPosition());
            remove(RemovalReason.DISCARDED);
            onSummonDeath(server, null, true);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        onSummonDeath(level(), source, false);
    }

    @Override
    public boolean onDispel(@Nullable LivingEntity caster) {
        ticksLeft = 0;
        return true;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !target.getUUID().equals(owner) && super.canAttack(target);
    }

    @Override
    public boolean isAlliedTo(net.minecraft.world.entity.Entity other) {
        LivingEntity summoner = getSummoner();
        return summoner != null && (other == summoner || summoner.isAlliedTo(other)) || super.isAlliedTo(other);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    public int getTicksLeft() {
        return ticksLeft;
    }

    @Override
    public void setTicksLeft(int ticks) {
        ticksLeft = ticks;
    }

    @Nullable
    @Override
    public UUID getOwnerUUID() {
        return owner;
    }

    @Override
    public void setOwnerID(UUID id) {
        owner = id;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("left", ticksLeft);
        if (owner != null) tag.putUUID("summoner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ticksLeft = tag.getInt("left");
        owner = tag.hasUUID("summoner") ? tag.getUUID("summoner") : null;
    }

    @Override
    public Level getWorld() {
        return level();
    }

    @Override
    public PathNavigation getPathNav() {
        return getNavigation();
    }

    @Nullable
    @Override
    public LivingEntity getSummoner() {
        return getOwnerAlt();
    }

    @Override
    public Mob getSelfEntity() {
        return this;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
