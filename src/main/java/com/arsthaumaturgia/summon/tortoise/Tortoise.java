package com.arsthaumaturgia.summon.tortoise;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.summon.LivelySummon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.common.Tags;

/** A slow tank. Monsters turn on it first, its shell cuts the damage of those beside it and its canopy heals them. */
public class Tortoise extends LivelySummon {
    private static final int TAUNT_TICKS = 10;
    private static final int HEAL_TICKS = 40;
    private static final int STOMP_TICKS = 40;
    /** From the start of the stomp until the feet come down. */
    private static final int SLAM_TICKS = 6;
    private static final double STOMP_RADIUS = 2.5;
    /** Its own walk is slow, so past this it is set down beside its caster. */
    private static final double LEFT_BEHIND = 24;

    private int stompWait;
    private int slam;
    @Nullable
    private Entity aim;

    public Tortoise(EntityType<? extends Tortoise> type, Level level) {
        super(type, level, "walk", "stomp", 28, 32);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.15)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 16);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true) {
            @Override
            protected void checkAndPerformAttack(LivingEntity target) {
                if (stompWait <= 0) super.checkAndPerformAttack(target);
            }
        });
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, this::isFoe));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        if (stompWait > 0) stompWait--;
        if (slam > 0 && --slam == 0) slam(level);
        if (tickCount % TAUNT_TICKS == 0) taunt(level);
        if (tickCount % HEAL_TICKS == 0) heal(level);
        if (tickCount % 20 == 0 && !isNoAi()) catchUp(level);
    }

    /** A monster that is not on the caster's side. */
    boolean isFoe(LivingEntity mob) {
        return mob instanceof Enemy && mob.isAlive() && !isAlliedTo(mob) && !isOwned(mob);
    }

    private boolean isOwned(Entity entity) {
        return getOwnerUUID() != null && entity instanceof OwnableEntity pet && getOwnerUUID().equals(pet.getOwnerUUID());
    }

    /** Whether the shell and the canopy work for {@code entity}: its caster, any player, and allies and pets of the caster. */
    boolean shelters(LivingEntity entity) {
        return entity != this && entity.isAlive() && !entity.isSpectator()
                && (entity instanceof Player || isAlliedTo(entity) || isOwned(entity));
    }

    boolean inReach(Entity entity, double radius) {
        return getBoundingBox().distanceToSqr(entity.position()) <= radius * radius;
    }

    private void taunt(ServerLevel level) {
        double radius = PieceData.number("tortoise.taunt_radius");
        if (radius <= 0) return;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(radius), this::isFoe)) {
            if (mob.getTarget() == this || mob.isNoAi() || mob.getType().is(Tags.EntityTypes.BOSSES)) continue;
            // An Enderman or Zombified Piglin at peace stays at peace.
            if (mob instanceof NeutralMob && mob.getTarget() == null) continue;
            if (!inReach(mob, radius) || !mob.canAttack(this) || !mob.getSensing().hasLineOfSight(this)) continue;
            mob.setTarget(this);
            if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
                mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, this);
            }
        }
    }

    private void heal(ServerLevel level) {
        double radius = PieceData.number("tortoise.canopy_radius");
        float amount = (float) PieceData.number("tortoise.canopy_heal");
        if (amount <= 0) return;
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), this::shelters)) {
            if (!inReach(living, radius) || living.getHealth() >= living.getMaxHealth()) continue;
            living.heal(amount);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, living.getX(), living.getY(0.7), living.getZ(), 4, 0.3, 0.3, 0.3, 0);
        }
    }

    private void catchUp(ServerLevel level) {
        LivingEntity caster = getSummoner();
        if (caster == null || caster.level() != level || distanceToSqr(caster) < LEFT_BEHIND * LEFT_BEHIND) return;
        for (BlockPos pos : BlockPos.randomBetweenClosed(random, 12, caster.getBlockX() - 3, caster.getBlockY() - 1, caster.getBlockZ() - 3,
                caster.getBlockX() + 3, caster.getBlockY() + 1, caster.getBlockZ() + 3)) {
            Vec3 at = Vec3.atBottomCenterOf(pos);
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    || !level.noCollision(this, getBoundingBox().move(at.subtract(position())))) continue;
            moveTo(at.x, at.y, at.z, getYRot(), getXRot());
            getNavigation().stop();
            setTarget(null);
            return;
        }
    }

    /** It rears up first. What it aimed at is hit when the feet come down. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (level().isClientSide) return false;
        stompWait = STOMP_TICKS;
        slam = SLAM_TICKS;
        aim = target;
        getNavigation().stop();
        showSpecial();
        return true;
    }

    /** One stomp hits every foe around it. */
    private void slam(ServerLevel level) {
        Entity target = aim;
        aim = null;
        float damage = (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * PieceData.number("tortoise.stomp_strength"));
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(STOMP_RADIUS, 1, STOMP_RADIUS),
                e -> e == target || isFoe(e))) {
            if (!foe.hurt(damageSources().mobAttack(this), damage)) continue;
            foe.knockback(0.6, getX() - foe.getX(), getZ() - foe.getZ());
        }
        BlockState ground = level.getBlockState(getOnPos());
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 40,
                    STOMP_RADIUS / 2, 0.1, STOMP_RADIUS / 2, 0.1);
        }
        playSound(SoundEvents.RAVAGER_STEP, 1, 0.6F);
    }

    /** The tree stands high over the shell. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5, 0, 1.5).expandTowards(0, 2.6, 0);
    }
}
