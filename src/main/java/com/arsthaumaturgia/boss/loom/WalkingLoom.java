package com.arsthaumaturgia.boss.loom;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.boss.ModelBoss;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.piece.PieceData;
import com.fundamentum.boss.ArenaSpec;
import com.fundamentum.boss.Boss;
import com.fundamentum.boss.BossSpec;
import com.fundamentum.boss.Bosses;
import com.hollingsworth.arsnouveau.client.particle.GlowParticleData;
import com.hollingsworth.arsnouveau.setup.registry.ModPotions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * This is the Walking Loom, a loom that walks on its own beams. Six glowing threads run from its lower beam to its legs.
 * Each cut thread takes a share of its health. Hits on the wood do little. With every thread cut it stops and weaves them back.
 */
public class WalkingLoom extends ModelBoss {
    /** What the loom is doing. The order is sent to clients. */
    public enum Act { WALK, STAMP, TIE, BEAM, WEAVE }

    public static final int THREADS = 6;
    public static final double RANGE = 24;
    static final int ALL_CUT = (1 << THREADS) - 1;
    static final int STAMP_HIT = 20, STAMP_END = 35;
    static final int TIE_LOCK = 18, TIE_HIT = 25, TIE_END = 40;
    static final int BEAM_START = 30, BEAM_END = 90;
    static final double STAMP_REACH = 5;
    /** How far the beam turns in one tick, in degrees. */
    private static final double BEAM_TURN = 0.8;
    private static final int THREAD_BOXES = 4;
    private static final double EYE = LoomPose.EYE_AT.y / 16;

    private static final EntityDataAccessor<Integer> CUT = SynchedEntityData.defineId(WalkingLoom.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(WalkingLoom.class, EntityDataSerializers.INT);
    /** The game time at which the act began. It comes after ACT, so a client that has just met the loom reads it last. */
    private static final EntityDataAccessor<Long> ACT_BEGAN = SynchedEntityData.defineId(WalkingLoom.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(WalkingLoom.class, EntityDataSerializers.VECTOR3);

    private final LoomPart[] parts;
    private final float[] strength = new float[THREADS];
    private final int[] safeUntil = new int[THREADS];
    private int actTicks;
    private int rest = 40;
    private Vec3 aimWas = Vec3.ZERO;
    /** Only used on the client: the feet, and how much of each thread is there. */
    final LoomFeet feet = new LoomFeet();
    private final float[] spun = new float[THREADS], spunWas = new float[THREADS];

    public WalkingLoom(EntityType<? extends WalkingLoom> type, Level level) {
        super(type, level, LoomPose.SIZE, LoomPose.RISE_TICKS, LoomPose.DEATH_TICKS);
        List<LoomPart> boxes = new ArrayList<>();
        for (int t = 0; t < THREADS; t++) {
            Vec3 from = threadTop(t), to = threadFoot(t);
            for (int i = 0; i < THREAD_BOXES; i++) {
                Vec3 at = from.lerp(to, 0.25 + 0.25 * i);
                boxes.add(new LoomPart(this, t, at.subtract(0, 0.35, 0), 0.7F, 0.7F));
            }
        }
        wood(boxes, 0, 1.9, 0, 2, 3.6);
        wood(boxes, 0, 5.5, 0, 1.8, 1.7);
        for (int x = -1; x <= 1; x += 2) {
            wood(boxes, x * 1.56, 1.25, 0, 0.9, 5.2);
            wood(boxes, x * 2.5, 6, 0, 1.7, 1.6);
        }
        // The thighs and the feet. Between them the threads are tied, and those boxes must stay in reach.
        for (int side = 0; side < 2; side++) for (int leg = 0; leg < 3; leg++) {
            Vec3 hip = blocks(LoomPose.hip(side, leg)), knee = blocks(LoomPose.knee(side, leg)), foot = blocks(LoomPose.foot(side, leg));
            for (Vec3 at : new Vec3[]{hip.lerp(knee, 0.55), knee}) wood(boxes, at.x, at.y - 0.3, at.z, 0.9, 0.9);
            wood(boxes, foot.x, 0, foot.z, 0.8, 0.8);
        }
        parts = boxes.toArray(LoomPart[]::new);
        // Clients find a hit box by its id, so the boxes take the ids right after the loom's own.
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        Arrays.fill(strength, threadHealth());
    }

    private void wood(List<LoomPart> boxes, double x, double y, double z, double width, double height) {
        boxes.add(new LoomPart(this, LoomPart.BODY, new Vec3(x, y, z), (float) width, (float) height));
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 350).add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1.6);
    }

    static BossSpec fight() {
        return BossSpec.builder(ArsThaumaturgia.id("auric_loom_warden")).name(Component.translatable("entity.ars_thaumaturgia.auric_loom_warden"))
                .color(BossEvent.BossBarColor.PURPLE).arena(ArenaSpec.radius(RANGE, 16).leash()).build();
    }

    // --- shape ---

    /** Where a thread leaves the lower beam, before the loom turns. Even threads are on one side, odd ones on the other. */
    static Vec3 threadTop(int thread) {
        return blocks(LoomPose.threadTop(side(thread), leg(thread)));
    }

    /** Where a thread is tied to its leg. */
    static Vec3 threadFoot(int thread) {
        return blocks(LoomPose.threadFoot(side(thread), leg(thread)));
    }

    /** The side of its leg, as {@link LoomPose} counts them. */
    static int side(int thread) {
        return thread % 2 == 0 ? 1 : 0;
    }

    static int leg(int thread) {
        return 2 - thread / 2;
    }

    /** The middle of the woven eye. */
    public Vec3 eyeCentre() {
        return position().add(0, EYE, 0);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + 1 + i);
    }

    /** The boxes take the hits, so a swing between the beams reaches a thread and not the air around it. */
    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(act() == Act.TIE || act() == Act.BEAM ? RANGE : 4.5);
    }

    // --- how it stands ---

    @Override
    protected int move() {
        return act().ordinal();
    }

    @Override
    protected int riseMove() {
        return LoomPose.SPAWN;
    }

    @Override
    protected int deathMove() {
        return LoomPose.DEATH;
    }

    @Override
    protected void fill(float[] o, int move, int ticks) {
        Vec3 aim = new Vec3(entityData.get(AIM));
        float yaw = Mth.clamp(Mth.degreesDifference(yBodyRot, yaw(aim)), -50, 50);
        float pitch = Mth.clamp((float) (Mth.atan2(-aim.y, aim.horizontalDistance()) * Mth.RAD_TO_DEG), -30, 40);
        LoomPose.fill(o, move, ticks, yaw, pitch);
    }

    /** How much of a thread is there, from 0 when it is cut to 1. It is drawn from the leg it is tied to. */
    float spun(int thread, float partialTick) {
        return Mth.lerp(partialTick, spunWas[thread], spun[thread]);
    }

    // --- state ---

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CUT, 0);
        builder.define(ACT, 0);
        builder.define(ACT_BEGAN, -1L);
        builder.define(AIM, new Vector3f());
    }

    public boolean isCut(int thread) {
        return (entityData.get(CUT) & 1 << thread) != 0;
    }

    public int cutThreads() {
        return Integer.bitCount(entityData.get(CUT));
    }

    public Act act() {
        return Act.values()[Mth.clamp(entityData.get(ACT), 0, Act.values().length - 1)];
    }

    public int actTicks() {
        return actTicks;
    }

    /** From the eye to the far end of the thread or beam it aims. */
    public Vec3 aim(float partialTick) {
        return aimWas.lerp(new Vec3(entityData.get(AIM)), partialTick);
    }

    public void start(Act act) {
        start(act, 0);
    }

    private void start(Act act, int ticks) {
        if (act != Act.WALK) endRise();
        entityData.set(ACT, act.ordinal());
        entityData.set(ACT_BEGAN, level().getGameTime() - ticks);
        actTicks = ticks;
        if (act == Act.WALK) rest = PieceData.whole("loom.attack_gap");
        else getNavigation().stop();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) return;
        if (ACT.equals(key)) actTicks = 0;
        // A client that meets the loom in the middle of an act has missed its start.
        else if (ACT_BEGAN.equals(key) && tickCount == 0 && entityData.get(ACT_BEGAN) >= 0) actTicks = (int) Math.max(0, level().getGameTime() - entityData.get(ACT_BEGAN));
    }

    private void aimAt(Vec3 fromEye) {
        entityData.set(AIM, fromEye.toVector3f());
    }

    private static float threadHealth() {
        return (float) PieceData.number("loom.thread_health");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("CutThreads", entityData.get(CUT));
        ListTag left = new ListTag();
        for (float s : strength) left.add(FloatTag.valueOf(s));
        tag.put("ThreadHealth", left);
        if (act() == Act.WEAVE) tag.putInt("Weaving", actTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(CUT, tag.getInt("CutThreads") & ALL_CUT);
        ListTag left = tag.getList("ThreadHealth", Tag.TAG_FLOAT);
        for (int t = 0; t < THREADS; t++) {
            float s = left.getFloat(t);
            strength[t] = s > 0 ? Math.min(s, threadHealth()) : threadHealth();
        }
        if (tag.contains("Weaving") && entityData.get(CUT) != 0) start(Act.WEAVE, Math.max(0, tag.getInt("Weaving")));
    }

    // --- being hurt ---

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_FALL) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean full = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        return super.hurt(source, full ? amount : amount * (float) PieceData.number("loom.body_damage"));
    }

    boolean hurtThread(int thread, DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || isDeadOrDying() || isInvulnerableTo(source) || amount <= 0) return false;
        if (isCut(thread) || act() == Act.WEAVE || tickCount < safeUntil[thread]) return false;
        safeUntil[thread] = tickCount + 10;
        strength[thread] -= amount;
        if (source.getEntity() instanceof LivingEntity attacker && attacker != this) setLastHurtByMob(attacker);
        Vec3 middle = position().add(LoomPart.turned(threadTop(thread).lerp(threadFoot(thread), 0.5), yBodyRot));
        boolean cut = strength[thread] <= 0;
        if (ATFx.enabled()) {
            level.sendParticles(GlowParticleData.createData(ATFx.SOURCE_VIOLET, 0.25F, 0.9F, 24), middle.x, middle.y, middle.z, cut ? 24 : 5, 0.5, 0.2, 0.5, 0.05);
        }
        playSound(cut ? SoundEvents.SHEEP_SHEAR : SoundEvents.WOOL_HIT, 1.2F, cut ? 0.7F : 1.4F);
        if (!cut) return true;
        entityData.set(CUT, entityData.get(CUT) | 1 << thread);
        flinch();
        invulnerableTime = 0;
        super.hurt(source, getMaxHealth() * (float) PieceData.number("loom.cut_share"));
        if (isAlive() && entityData.get(CUT) == ALL_CUT) start(Act.WEAVE);
        return true;
    }

    // --- fighting ---

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        aimWas = new Vec3(entityData.get(AIM));
        super.tick();
        if (level().isClientSide) {
            actTicks++;
            feet.tick(this, rising());
            for (int t = 0; t < THREADS; t++) {
                spunWas[t] = spun[t];
                spun[t] = Mth.clamp(spun[t] + (isCut(t) || rising() && actTicks < LoomPose.RISE_TICKS - 14 || isDeadOrDying() ? -0.16F : 0.08F), 0, 1);
            }
        }
        for (LoomPart part : parts) part.follow(yBodyRot);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && !target.isAlive()) target = null;
        actTicks++;
        switch (act()) {
            case WALK -> walk(target);
            case STAMP -> stamp();
            case TIE -> tie(target);
            case BEAM -> beam(target);
            case WEAVE -> weave();
        }
    }

    private Vec3 home() {
        Boss boss = Bosses.get(this);
        return boss == null ? position() : boss.home();
    }

    private void walk(LivingEntity target) {
        // A loom saved with every thread cut goes on weaving.
        if (entityData.get(CUT) == ALL_CUT) {
            start(Act.WEAVE);
            return;
        }
        if (rising()) return;
        Vec3 home = home();
        if (target == null) {
            if (tickCount % 20 == 0 && position().distanceToSqr(home) > 9) getNavigation().moveTo(home.x, home.y, home.z, 1);
            return;
        }
        Vec3 to = target.position().subtract(home).multiply(1, 0, 1);
        double most = RANGE - 4;
        Vec3 goal = to.length() > most ? home.add(to.normalize().scale(most)) : target.position();
        double away = distanceTo(target);
        if (away <= 3.5) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
        if (getNavigation().isDone()) turnTo(target.position(), 6);
        if (--rest > 0 || away > RANGE) return;
        start(away < STAMP_REACH && random.nextBoolean() ? Act.STAMP : random.nextBoolean() ? Act.TIE : Act.BEAM);
        aimAt(target.getEyePosition().subtract(eyeCentre()));
    }

    private void stamp() {
        if (actTicks == STAMP_HIT && level() instanceof ServerLevel level) {
            float damage = (float) PieceData.number("loom.stamp_damage");
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(STAMP_REACH, 1, STAMP_REACH), this::canHit)) {
                // Six feet come down on the ground around it. A player who has jumped is over them.
                if (e.position().subtract(position()).horizontalDistance() > STAMP_REACH || e.getY() > getY() + 1 || !e.onGround()) continue;
                if (e.hurt(damageSources().mobAttack(this), damage)) {
                    e.setDeltaMovement(e.getDeltaMovement().add(0, 0.6, 0));
                    e.hurtMarked = true;
                }
            }
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.5F, 0.6F);
            if (ATFx.enabled()) {
                for (int i = 0; i < THREADS; i++) {
                    Vec3 foot = position().add(LoomPart.turned(blocks(LoomPose.foot(side(i), leg(i))), yBodyRot));
                    level.sendParticles(GlowParticleData.createData(ATFx.BRASS_GOLD, 0.35F, 0.9F, 20), foot.x, getY() + 0.1, foot.z, 8, 0.6, 0.05, 0.6, 0.04);
                }
            }
        }
        if (actTicks >= STAMP_END) start(Act.WALK);
    }

    private void tie(LivingEntity target) {
        if (actTicks <= TIE_LOCK && target != null) {
            turnTo(target.position(), 12);
            aimAt(target.getBoundingBox().getCenter().subtract(eyeCentre()));
        }
        if (actTicks == TIE_HIT) {
            Vec3 from = eyeCentre(), end = reach(aimDirection());
            LivingEntity first = null;
            for (LivingEntity e : inLine(from, end, 0.4)) {
                if (e instanceof Player && (first == null || e.distanceToSqr(from) < first.distanceToSqr(from))) first = e;
            }
            if (first != null) {
                end = first.getBoundingBox().getCenter();
                first.addEffect(new MobEffectInstance(ModPotions.SNARE_EFFECT, PieceData.whole("loom.tie_ticks")), this);
                first.setDeltaMovement(0, Math.min(0, first.getDeltaMovement().y), 0);
                first.hurtMarked = true;
            }
            aimAt(end.subtract(from));
            playSound(SoundEvents.FISHING_BOBBER_THROW, 1.5F, 0.6F);
        }
        if (actTicks >= TIE_END) start(Act.WALK);
    }

    private void beam(LivingEntity target) {
        Vec3 from = eyeCentre();
        if (target != null) {
            Vec3 want = target.getBoundingBox().getCenter().subtract(from);
            Vec3 way = actTicks < BEAM_START - 6 ? want.normalize() : turned(aimDirection(), want, BEAM_TURN);
            aimAt(reach(way).subtract(from));
        }
        turnTo(from.add(aimDirection()), 12);
        if (actTicks == BEAM_START) playSound(SoundEvents.BEACON_ACTIVATE, 1.5F, 1.4F);
        if (actTicks >= BEAM_START && (actTicks - BEAM_START) % 10 == 0 && actTicks < BEAM_END) {
            float damage = (float) PieceData.number("loom.beam_damage");
            for (LivingEntity e : inLine(from, reach(aimDirection()), 0.4)) e.hurt(damageSources().indirectMagic(this, this), damage);
        }
        if (actTicks >= BEAM_END) start(Act.WALK);
    }

    private void weave() {
        int each = PieceData.whole("loom.weave_ticks");
        if (actTicks % each == 0) {
            int cut = entityData.get(CUT);
            if (cut != 0) {
                int thread = Integer.numberOfTrailingZeros(cut);
                strength[thread] = threadHealth();
                entityData.set(CUT, cut & ~(1 << thread));
                playSound(SoundEvents.WOOL_PLACE, 1.2F, 1.2F);
            }
        }
        if (entityData.get(CUT) == 0) start(Act.WALK);
    }

    private boolean canHit(LivingEntity e) {
        return e != this && e.isAlive() && !isAlliedTo(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    private Vec3 aimDirection() {
        Vec3 way = new Vec3(entityData.get(AIM));
        return way.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, getYRot()) : way.normalize();
    }

    /** The point where a line from the eye meets a block, or the end of its range. */
    private Vec3 reach(Vec3 way) {
        Vec3 from = eyeCentre();
        return level().clip(new ClipContext(from, from.add(way.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
    }

    private List<LivingEntity> inLine(Vec3 from, Vec3 to, double wide) {
        return level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1), e -> canHit(e)
                && (e.getBoundingBox().inflate(wide).contains(from) || e.getBoundingBox().inflate(wide).clip(from, to).isPresent()));
    }

    /** {@code from} turned toward {@code to} by no more than {@code degrees}. */
    private static Vec3 turned(Vec3 from, Vec3 to, double degrees) {
        Vec3 a = from.normalize(), b = to.normalize();
        double angle = Math.acos(Mth.clamp(a.dot(b), -1, 1)) * Mth.RAD_TO_DEG;
        if (angle <= degrees) return b;
        Vec3 axis = a.cross(b);
        // Straight behind: any way round will do.
        if (axis.lengthSqr() < 1e-6) axis = new Vec3(0, 1, 0);
        Vec3 across = axis.normalize().cross(a);
        double turn = degrees * Mth.DEG_TO_RAD;
        return a.scale(Math.cos(turn)).add(across.scale(Math.sin(turn)));
    }
}
