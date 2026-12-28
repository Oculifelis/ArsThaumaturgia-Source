package com.arsthaumaturgia.boss.golem;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.boss.ModelBoss;
import com.fundamentum.boss.BossPhase;
import com.fundamentum.boss.BossSpec;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * This is the Runebound Golem, a stone guardian that walks on its fists.
 * <p>
 * It punches whoever stands close and draws a spell circle now and then. Hits on enough different hands break the circle before
 * it closes. Which parts of it count as hands is the list {@link #LIMBS}. When its last circle breaks it kneels, and the jar in its chest takes extra damage. Late in the fight it draws two
 * circles at once. The numbers are in {@link GolemFight}.
 */
public class FourArmedGolem extends ModelBoss {
    /** A hit box that moves with the pose. The numbers are blocks to the left, up from the feet and ahead. */
    record Limb(float width, float height, Vec3 resting, Vec3 raised, Vec3 kneeling) {
        static Limb arm(int side) {
            return new Limb(1.6F, 3.6F, new Vec3(side * 2.9, 0, 0.8), new Vec3(side * 3.3, 4.7, 0.1), new Vec3(side * 3, 0.3, 1.9));
        }

        static Limb knee(int side) {
            Vec3 at = new Vec3(side * 0.9, 0.1, -0.75);
            return new Limb(1.1F, 2.3F, at, at, at);
        }

        Vec3 at(float raise, float kneel) {
            return resting.lerp(raised, raise).lerp(kneeling, kneel);
        }
    }

    /** What counts as a hand: a hit on one while it draws helps to break the circle. Two circles need all of a list of four. */
    static final List<Limb> LIMBS = List.of(Limb.arm(1), Limb.arm(-1), Limb.knee(1), Limb.knee(-1));
    public static final int HANDS = LIMBS.size();
    private static final Limb JAR = new Limb(1.7F, 1.7F, new Vec3(0, 3.1, 0.6), new Vec3(0, 3.9, 0.3), new Vec3(0, 2.9, 0.7));
    private static final Limb BODY = new Limb(2.4F, 3.9F, new Vec3(0, 2.6, 0), new Vec3(0, 2.8, -0.4), new Vec3(0, 2.4, 0));
    /** How much of the way an arm goes in one tick. */
    private static final float LIMB_SPEED = 1 / 14F;
    /** Added to every second attack in ACT, so that two of the same kind in a row still count as a new move. */
    private static final int AGAIN = 16;
    /** The most it turns in one tick, in degrees. */
    private static final float TURN = 12;
    private static final double RING_HEIGHT = 8.7;
    private static final EntityDataAccessor<Byte> FIRST_SPELL = SynchedEntityData.defineId(FourArmedGolem.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SECOND_SPELL = SynchedEntityData.defineId(FourArmedGolem.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> STRUCK_HANDS = SynchedEntityData.defineId(FourArmedGolem.class, EntityDataSerializers.BYTE);
    /** What it does besides walking, drawing and kneeling: SLAM or PUNCH of {@link GolemPose}, else NONE. */
    private static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(FourArmedGolem.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DRAW_TICKS = SynchedEntityData.defineId(FourArmedGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> KNEELING = SynchedEntityData.defineId(FourArmedGolem.class, EntityDataSerializers.BOOLEAN);

    private final GolemPart[] parts;
    private final GolemPart jar, body;
    /** Ticks left of the rest or the kneeling, or ticks spent on the circles. */
    private int clock;
    private int punchWait;
    private int actTicks;
    private boolean again;
    private float raise, kneel;
    /** Only used on the client: how far it has walked in pixels, and how fast it goes in blocks a tick. */
    private float walked, pace;
    private double wasX, wasZ;
    private boolean walks;
    /** How many of the circles in this round are already broken. */
    private int broken;
    /** Where the fire line and the spikes will come up, once the golem has settled on it. */
    private List<Vec3> aim = List.of();

    public FourArmedGolem(EntityType<? extends FourArmedGolem> type, Level level) {
        super(type, level, GolemPose.SIZE, GolemPose.RISE_TICKS, GolemPose.DEATH_TICKS);
        parts = new GolemPart[HANDS + 2];
        for (int i = 0; i < HANDS; i++) parts[i] = new GolemPart(this, i, LIMBS.get(i).width, LIMBS.get(i).height);
        parts[HANDS] = jar = new GolemPart(this, GolemPart.JAR, JAR.width, JAR.height);
        parts[HANDS + 1] = body = new GolemPart(this, GolemPart.BODY, BODY.width, BODY.height);
        moveControl = new MoveControl(this) {
            // It is too big to turn on the spot in one tick.
            @Override
            protected float rotlerp(float from, float to, float most) {
                return super.rotlerp(from, to, Math.min(most, TURN));
            }
        };
        // The client counts part ids up from the golem's own id, so the server keeps that many free.
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        clock = GolemFight.get().restTicks() / 2;
        xpReward = 100;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1.6);
    }

    static BossSpec fight() {
        return BossSpec.builder(ArsThaumaturgia.id("runebound_golem")).name(Component.translatable("entity.ars_thaumaturgia.runebound_golem"))
                .color(BossEvent.BossBarColor.YELLOW).visibleInRange(48)
                .phase(BossPhase.when("two_circles", e -> e instanceof FourArmedGolem golem && golem.drawsTwo()).color(BossEvent.BossBarColor.RED))
                .build();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FIRST_SPELL, (byte) -1).define(SECOND_SPELL, (byte) -1).define(STRUCK_HANDS, (byte) 0).define(KNEELING, false)
                .define(ACT, (byte) GolemPose.NONE).define(DRAW_TICKS, GolemFight.DEFAULT.drawTicks());
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new FightGoal());
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // --- what the model can read ---

    /** The spells whose crystals are lit, none when it is not drawing. */
    public List<GolemSpell> spells() {
        List<GolemSpell> lit = new ArrayList<>(2);
        for (var slot : List.of(FIRST_SPELL, SECOND_SPELL)) {
            byte spell = entityData.get(slot);
            if (spell >= 0) lit.add(GolemSpell.values()[spell]);
        }
        return lit;
    }

    public boolean isDrawing() {
        return entityData.get(FIRST_SPELL) >= 0 || entityData.get(SECOND_SPELL) >= 0;
    }

    public boolean isStruck(int hand) {
        return (entityData.get(STRUCK_HANDS) >> hand & 1) != 0;
    }

    public boolean isKneeling() {
        return entityData.get(KNEELING);
    }

    public boolean drawsTwo() {
        return getHealth() < getMaxHealth() * GolemFight.get().secondCircle();
    }

    // --- parts ---

    public GolemPart hand(int hand) {
        return parts[hand];
    }

    public GolemPart jar() {
        return jar;
    }

    public GolemPart body() {
        return body;
    }

    /** The parts take the hits, so a swing past its body reaches the knees. */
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
        return getBoundingBox().inflate(4, 4, 4);
    }

    // --- how it stands ---

    @Override
    protected int move() {
        if (isKneeling()) return GolemPose.KNEEL;
        if (isDrawing()) return GolemPose.CAST;
        int act = entityData.get(ACT);
        return act != GolemPose.NONE ? act : walks ? GolemPose.WALK : GolemPose.NONE;
    }

    @Override
    protected int riseMove() {
        return GolemPose.SPAWN;
    }

    @Override
    protected int deathMove() {
        return GolemPose.DEATH;
    }

    @Override
    protected int fade(int from, int to) {
        // The slam goes on where the cast ends.
        if (from == GolemPose.CAST && to % AGAIN == GolemPose.SLAM) return 1;
        return from == GolemPose.KNEEL || to == GolemPose.DEATH ? 12 : 7;
    }

    @Override
    protected void fill(float[] o, int move, int ticks) {
        GolemPose.fill(o, move % AGAIN, ticks, entityData.get(DRAW_TICKS), walked);
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            float step = (float) new Vec3(getX() - wasX, 0, getZ() - wasZ).length();
            if (firstTick || step > 2) step = 0;
            wasX = getX();
            wasZ = getZ();
            walked += step * 16;
            pace = Mth.lerp(0.4F, pace, step);
            walks = pace > (walks ? 0.01F : 0.025F);
        }
        super.tick();
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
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
    public void aiStep() {
        super.aiStep();
        raise = Mth.approach(raise, isDrawing() ? 1 : 0, LIMB_SPEED);
        kneel = Mth.approach(kneel, isKneeling() ? 1 : 0, LIMB_SPEED);
        for (int i = 0; i < HANDS; i++) place(parts[i], LIMBS.get(i));
        place(jar, JAR);
        place(body, BODY);
    }

    private void place(GolemPart part, Limb limb) {
        part.setOldPosAndRot();
        part.setPos(position().add(turned(limb.at(raise, kneel), yBodyRot)));
    }

    boolean hurtPart(GolemPart part, DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (!level().isClientSide && part.isHand() && amount > 0 && source.getEntity() instanceof LivingEntity attacker && attacker != this) {
            // A hand counts even when the golem was hurt a moment ago, so two players can strike together.
            strike(part.hand);
        }
        return hurt(source, part.isJar() && isKneeling() ? amount * GolemFight.get().jarMultiplier() : amount);
    }

    private void strike(int hand) {
        if (!isDrawing() || isStruck(hand) || !(level() instanceof ServerLevel server)) return;
        int struck = entityData.get(STRUCK_HANDS) | 1 << hand;
        entityData.set(STRUCK_HANDS, (byte) struck);
        Vec3 at = parts[hand].getBoundingBox().getCenter();
        server.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.4, 0.4, 0.4, 0.2);
        playSound(SoundEvents.AMETHYST_BLOCK_HIT, 2, 0.8F);
        if (Integer.bitCount(struck) < GolemFight.get().handsPerCircle() * (broken + 1)) return;
        broken++;
        entityData.set(entityData.get(FIRST_SPELL) >= 0 ? FIRST_SPELL : SECOND_SPELL, (byte) -1);
        playSound(SoundEvents.GLASS_BREAK, 2, 0.6F);
        if (!isDrawing()) kneel();
    }

    // --- the fight ---

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server)) return;
        GolemFight fight = GolemFight.get();
        if (rising()) return;
        if (isKneeling()) {
            if (--clock <= 0) rest(fight);
            else if (tickCount % 4 == 0) dust(server, jar, new DustParticleOptions(DustParticleOptions.REDSTONE_PARTICLE_COLOR, 1.5F));
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (acts()) act(fight);
        if (isDrawing()) {
            if (target == null) rest(fight);
            else draw(server, fight, target);
        } else if (target != null && --clock <= 0 && !acts() && distanceTo(target) <= fight.spellRange()) {
            List<GolemSpell> all = new ArrayList<>(List.of(GolemSpell.values()));
            GolemSpell first = all.remove(random.nextInt(all.size()));
            begin(first, drawsTwo() ? all.get(random.nextInt(all.size())) : null);
        }
        if (--punchWait <= 0 && !isDrawing() && !acts() && inReach(fight) != null) {
            punchWait = fight.punchTicks();
            start(GolemPose.PUNCH);
        }
    }

    private boolean acts() {
        return entityData.get(ACT) != GolemPose.NONE;
    }

    private void start(int act) {
        again = !again;
        entityData.set(ACT, (byte) (act + (act != GolemPose.NONE && again ? AGAIN : 0)));
        actTicks = 0;
        if (act != GolemPose.NONE) getNavigation().stop();
    }

    private void act(GolemFight fight) {
        boolean punches = entityData.get(ACT) % AGAIN == GolemPose.PUNCH;
        actTicks++;
        if (punches && actTicks == GolemPose.PUNCH_HIT) {
            LivingEntity close = inReach(fight);
            if (close != null) doHurtTarget(close);
        }
        if (actTicks >= (punches ? Math.min(GolemPose.PUNCH_TICKS, Math.max(GolemPose.PUNCH_HIT, fight.punchTicks() - 1)) : GolemPose.SLAM_TICKS)) start(GolemPose.NONE);
    }

    /** Starts one circle, or two. */
    public void begin(GolemSpell first, @Nullable GolemSpell second) {
        endRise();
        start(GolemPose.NONE);
        entityData.set(DRAW_TICKS, GolemFight.get().drawTicks());
        entityData.set(KNEELING, false);
        entityData.set(STRUCK_HANDS, (byte) 0);
        entityData.set(FIRST_SPELL, (byte) first.ordinal());
        entityData.set(SECOND_SPELL, (byte) (second == null ? -1 : second.ordinal()));
        clock = 0;
        broken = 0;
        aim = List.of();
        playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2, 0.7F);
    }

    private void draw(ServerLevel server, GolemFight fight, LivingEntity target) {
        clock++;
        List<GolemSpell> lit = spells();
        if (aim.isEmpty() && clock >= fight.drawTicks() - fight.aimTicks()) {
            // The target is first, so the fire line goes to it and the spikes come up under everyone else too.
            List<Vec3> spots = new ArrayList<>();
            spots.add(target.position());
            for (LivingEntity e : victims(fight.spellRange())) if (e != target) spots.add(e.position());
            aim = spots;
        }
        if (clock < fight.drawTicks()) {
            warn(server, fight, lit);
            return;
        }
        for (GolemSpell spell : lit) cast(server, fight, spell);
        rest(fight);
        start(GolemPose.SLAM);
    }

    private void rest(GolemFight fight) {
        entityData.set(FIRST_SPELL, (byte) -1);
        entityData.set(SECOND_SPELL, (byte) -1);
        entityData.set(STRUCK_HANDS, (byte) 0);
        entityData.set(KNEELING, false);
        clock = fight.restTicks();
    }

    private void kneel() {
        entityData.set(STRUCK_HANDS, (byte) 0);
        entityData.set(KNEELING, true);
        clock = GolemFight.get().kneelTicks();
        getNavigation().stop();
        playSound(SoundEvents.IRON_GOLEM_DAMAGE, 2, 0.5F);
    }

    /** Who a punch would hit now. */
    @Nullable
    private LivingEntity inReach(GolemFight fight) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(fight.punchReach(), 0.5, fight.punchReach()), this::fights)
                .stream().filter(this::hasLineOfSight).min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    /** Players who can be hurt, what it is after, and mobs that are after it. */
    private boolean fights(LivingEntity e) {
        return e != this && e.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e)
                && (e instanceof Player || e == getTarget() || e instanceof Mob mob && mob.getTarget() == this);
    }

    private List<LivingEntity> victims(double range) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range), e -> fights(e) && distanceTo(e) <= range);
    }

    private void cast(ServerLevel server, GolemFight fight, GolemSpell spell) {
        DamageSource source = damageSources().indirectMagic(this, this);
        playSound(switch (spell) {
            case FIRE -> SoundEvents.BLAZE_SHOOT;
            case WATER -> SoundEvents.PLAYER_SPLASH_HIGH_SPEED;
            case EARTH -> SoundEvents.DRIPSTONE_BLOCK_BREAK;
            case AIR -> SoundEvents.BREEZE_WIND_CHARGE_BURST.value();
        }, 2, 0.8F);
        List<LivingEntity> near = victims(fight.spellRange());
        switch (spell) {
            case FIRE -> {
                Vec3 end = fireEnd(fight);
                for (double d = 1; d <= fight.spellRange(); d += 0.5) {
                    Vec3 at = position().lerp(end, d / fight.spellRange());
                    server.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.6, at.z, 6, 0.3, 0.5, 0.3, 0.02);
                }
                for (LivingEntity e : near) {
                    if (offLine(e.position(), end) > 1.2 || Math.abs(e.getY() - getY()) > 4) continue;
                    if (e.hurt(source, fight.spellDamage())) e.igniteForSeconds(fight.burnSeconds());
                }
            }
            case WATER -> {
                burst(server, ParticleTypes.SPLASH, fight.spellRange() / 2);
                for (LivingEntity e : near) {
                    if (distanceTo(e) > fight.spellRange() / 2) continue;
                    e.hurt(source, fight.spellDamage() / 2);
                    Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
                    away = away.lengthSqr() < 1.0E-4 ? getLookAngle().multiply(1, 0, 1).normalize() : away.normalize();
                    throwTo(e, away.scale(fight.push()).add(0, 0.4, 0));
                }
            }
            case EARTH -> {
                var stone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POINTED_DRIPSTONE.defaultBlockState());
                for (Vec3 spot : aim) server.sendParticles(stone, spot.x, spot.y + 1, spot.z, 60, 0.4, 0.9, 0.4, 0.1);
                for (LivingEntity e : near) {
                    if (aim.stream().noneMatch(spot -> spot.subtract(e.position()).horizontalDistance() <= 1.4 && Math.abs(e.getY() - spot.y) <= 2)) continue;
                    e.hurt(source, fight.spellDamage());
                }
            }
            case AIR -> {
                burst(server, ParticleTypes.CLOUD, fight.spellRange() / 2);
                for (LivingEntity e : near) {
                    if (distanceTo(e) > fight.spellRange() / 2) continue;
                    // Whoever is in the air when the circle closes stays out of the gust.
                    if (!e.onGround()) continue;
                    e.hurt(source, fight.spellDamage() / 2);
                    throwTo(e, new Vec3(0, fight.lift(), 0));
                }
            }
        }
    }

    private static void throwTo(LivingEntity e, Vec3 motion) {
        e.setDeltaMovement(motion);
        e.hasImpulse = true;
        e.hurtMarked = true;
    }

    private Vec3 fireEnd(GolemFight fight) {
        Vec3 way = (aim.isEmpty() ? getLookAngle() : aim.getFirst().subtract(position())).multiply(1, 0, 1);
        way = way.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, yBodyRot) : way.normalize();
        return position().add(way.scale(fight.spellRange()));
    }

    /** How far to the side of the fire line a spot is. */
    private double offLine(Vec3 spot, Vec3 end) {
        Vec3 line = end.subtract(position());
        double along = Mth.clamp(spot.subtract(position()).dot(line) / line.lengthSqr(), 0, 1);
        return spot.subtract(position().add(line.scale(along))).horizontalDistance();
    }

    // --- what players see of it ---

    private void warn(ServerLevel server, GolemFight fight, List<GolemSpell> lit) {
        double left = 1 - (double) clock / fight.drawTicks();
        for (int i = 0; i < lit.size(); i++) {
            GolemSpell spell = lit.get(i);
            // The dust goes once around the ring over its head as the spell is drawn. A second spell goes around the first.
            double angle = left * Math.PI * 2;
            Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
            Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
            double size = 1.4 + i * 0.4;
            Vec3 at = position().add(ahead).add(side.scale(Math.cos(angle) * size)).add(0, RING_HEIGHT + Math.sin(angle) * size, 0);
            server.sendParticles(spell.dust(2), at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0);
            if (clock % 3 == 0) server.sendParticles(spell.dust(2), getX(), getY() + RING_HEIGHT + 2.2 + i * 0.6, getZ(), 6, 0.2, 0.15, 0.2, 0);
            if (!aim.isEmpty() && clock % 2 == 0) aimed(server, fight, spell);
        }
        if (clock % 3 == 0) {
            for (int i = 0; i < HANDS; i++) {
                dust(server, parts[i], isStruck(i) ? ParticleTypes.SMOKE : lit.getFirst().dust(1));
            }
        }
    }

    private void aimed(ServerLevel server, GolemFight fight, GolemSpell spell) {
        switch (spell) {
            case FIRE -> {
                Vec3 end = fireEnd(fight);
                for (double d = 1; d <= fight.spellRange(); d++) {
                    Vec3 at = position().lerp(end, d / fight.spellRange());
                    server.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y + 0.1, at.z, 1, 0.1, 0, 0.1, 0);
                }
            }
            case EARTH -> {
                for (Vec3 spot : aim) server.sendParticles(spell.dust(1.5F), spot.x, spot.y + 0.1, spot.z, 4, 0.6, 0, 0.6, 0);
            }
            case WATER, AIR -> server.sendParticles(spell.particle, getX(), getY() + 0.2, getZ(), 12, fight.spellRange() / 5, 0.1, fight.spellRange() / 5, 0);
        }
    }

    private void burst(ServerLevel server, ParticleOptions particle, double radius) {
        for (int i = 0; i < 48; i++) {
            double angle = i * Math.PI / 24;
            for (double r = 2; r <= radius; r += 2) {
                server.sendParticles(particle, getX() + Math.cos(angle) * r, getY() + 0.3, getZ() + Math.sin(angle) * r, 1, 0.2, 0.2, 0.2, 0.02);
            }
        }
    }

    private static void dust(ServerLevel server, Entity part, ParticleOptions particle) {
        AABB box = part.getBoundingBox();
        Vec3 at = box.getCenter();
        server.sendParticles(particle, at.x, at.y, at.z, 5, box.getXsize() / 3, box.getYsize() / 3, box.getZsize() / 3, 0);
    }

    /** Walks up to the target between spells, and stands still while it draws or kneels. */
    private class FightGoal extends Goal {
        private int repath;

        FightGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return !rising() && (isKneeling() || getTarget() != null && getTarget().isAlive());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (isKneeling() || target == null) {
                getNavigation().stop();
                return;
            }
            getLookControl().setLookAt(target, 30, 30);
            if (isDrawing() || acts() || distanceTo(target) < 2.5) {
                getNavigation().stop();
                // It keeps its way once a spell is aimed or a fist comes down.
                if (isDrawing() ? aim.isEmpty() : !acts()) turnTo(target.position(), isDrawing() ? TURN / 3 : TURN);
            } else if (--repath <= 0) {
                repath = 10;
                getNavigation().moveTo(target, 1);
            }
        }
    }
}
