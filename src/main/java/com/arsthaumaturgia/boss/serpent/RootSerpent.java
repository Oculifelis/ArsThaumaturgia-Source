package com.arsthaumaturgia.boss.serpent;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.boss.ModelBoss;
import com.arsthaumaturgia.boss.ModelPart;
import com.arsthaumaturgia.boss.serpent.SerpentFight.Attack;
import com.arsthaumaturgia.boss.serpent.SerpentFight.Element;
import com.arsthaumaturgia.boss.serpent.SerpentFight.Kind;
import com.fundamentum.boss.ArenaSpec;
import com.fundamentum.boss.BossSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Grows out of the ground and fights coiled up. The lit crystal shows the next attack, and breaking a crystal takes its attack
 * away. With all four broken the jaws open and hits land in full until the crystals grow back. After a few attacks it uncoils and
 * crawls to a new spot, with the crystals still on its back.
 */
public final class RootSerpent extends ModelBoss {
    private static final EntityDataAccessor<Byte> BROKEN = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> LIT = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.BYTE);
    /** The move on show, as {@link SerpentPose} numbers it. */
    private static final EntityDataAccessor<Byte> SHOW = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> WINDUP = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.INT);
    /** Which way the neck is wound, in degrees. It may go a little past half a turn, but then it has to unwind. */
    private static final EntityDataAccessor<Float> WIND = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.FLOAT);
    /** Where a bite goes, from its feet. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.VECTOR3);
    /** Which way the coil is turned, in degrees. {@link #WIND} counts from there. */
    private static final EntityDataAccessor<Float> COIL = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.FLOAT);
    /** The {@link SerpentWay} it crawls, or empty. */
    private static final EntityDataAccessor<CompoundTag> WAY = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.COMPOUND_TAG);
    /** How many ticks of the way are done. Only sent now and then. */
    private static final EntityDataAccessor<Integer> CRAWLED = SynchedEntityData.defineId(RootSerpent.class, EntityDataSerializers.INT);
    private static final int TELL = 10;
    private static final float MOST_WIND = 215;
    private static final Vector3f[] CRYSTALS = Arrays.stream(Element.ALL).map(e -> pixels(e.place)).toArray(Vector3f[]::new);
    private static final int ALL_BROKEN = 0b1111;
    /** The default range from anywhere the default leash lets it crawl to. It is fixed when the game starts, so a pack can't move it. */
    private static final int ARENA = 48;
    /** An attack stops following its target this many ticks before it lands, so it can be dodged. */
    static final int LOCK = 12;
    private static final int FIRST_REST = 60, SETTLED_REST = 20;
    private static final double ROOT_WIDTH = 1.5;

    /** Width and height of the upper coil, the two halves of the neck, the head and the jaws, and then of each part of the lower coil. */
    private static final float[][] NECK = {{1.6F, 1.4F}, {1.5F, 1.8F}, {1.5F, 1.6F}, {2, 1.8F}, {2.2F, 2}};
    private static final float[] COILED = {1.4F, 1.3F};

    private final SerpentCrystal[] crystals;
    /** The upper coil, the two halves of the neck, the head and the jaws, then the lower coil from the tail up. */
    private final ModelPart[] body;
    private final PartEntity<?>[] parts;
    private final float[] crystalHealth = new float[Element.ALL.length];
    private final float[] lastHit = new float[Element.ALL.length];
    private final int[] hitAt = new int[Element.ALL.length];
    private int openTicks;
    private int rest = FIRST_REST;
    private int windup;
    private @Nullable Player prey;
    private @Nullable Vec3 aim;
    /** Where the head was when it stopped following. */
    private @Nullable Vec3 lunge;
    private int showTicks;
    private final List<Vec3> spots = new ArrayList<>();
    /** The way it crawls. It is kept for a moment after, while the body settles. */
    private @Nullable SerpentWay way;
    private CompoundTag wayTag = new CompoundTag();
    private float crawled, crawledWas;
    /** What the server last said about {@link #crawled}, counted on. */
    private int told;
    private int settle;
    /** Attacks since it last moved. */
    private int fought;
    private @Nullable Vec3 home;

    public RootSerpent(EntityType<? extends RootSerpent> type, Level level) {
        super(type, level, SerpentPose.SIZE, SerpentPose.RISE_TICKS, SerpentPose.DEATH_TICKS);
        crystals = Arrays.stream(Element.ALL).map(e -> new SerpentCrystal(this, e)).toArray(SerpentCrystal[]::new);
        body = Stream.concat(Arrays.stream(NECK).map(size -> new ModelPart(this, size[0], size[1])),
                Stream.generate(() -> new ModelPart(this, COILED[0], COILED[1])).limit(SerpentPose.LOWER.length)).toArray(ModelPart[]::new);
        parts = Stream.concat(Arrays.stream(crystals), Arrays.stream(body)).toArray(PartEntity<?>[]::new);
        Arrays.fill(crystalHealth, SerpentFight.get().crystalHealth());
        Arrays.fill(hitAt, -100);
        // The parts need the ids right after the serpent's own, the same on both sides.
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        placeParts();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    static BossSpec fight() {
        return BossSpec.builder(ArsThaumaturgia.id("archwood_serpent")).name(Component.translatable("entity.ars_thaumaturgia.archwood_serpent"))
                .color(BossEvent.BossBarColor.GREEN).visibleInRange(48)
                .arena(ArenaSpec.radius(ARENA, ARENA).resetWhenEmpty(600)).build();
    }

    // --- crystals ---

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BROKEN, (byte) 0);
        builder.define(LIT, (byte) -1);
        builder.define(SHOW, (byte) SerpentPose.NONE);
        builder.define(WINDUP, 40);
        builder.define(WIND, 0F);
        builder.define(AIM, new Vector3f());
        builder.define(COIL, 0F);
        builder.define(WAY, new CompoundTag());
        builder.define(CRAWLED, 0);
    }

    public SerpentCrystal crystal(Element element) {
        return crystals[element.ordinal()];
    }

    public boolean broken(Element element) {
        return (entityData.get(BROKEN) & element.bit()) != 0;
    }

    /** The crystal of the attack being wound up, or null. */
    public @Nullable Element lit() {
        int i = entityData.get(LIT);
        return i < 0 ? null : Element.ALL[i];
    }

    /** True while all four crystals are broken and the node lies bare. */
    public boolean open() {
        return entityData.get(BROKEN) == ALL_BROKEN;
    }

    float crystalHealth(Element element) {
        return crystalHealth[element.ordinal()];
    }

    int windup() {
        return windup;
    }

    boolean hurtCrystal(Element element, DamageSource source, float amount) {
        if (level().isClientSide || amount <= 0 || !isAlive() || broken(element) || isInvulnerableTo(source) || outOfRange(source)) return false;
        int i = element.ordinal();
        // As with any mob, a second hit within half a second only counts for what it does above the first.
        float taken = amount;
        if (tickCount - hitAt[i] < 10) {
            if (amount <= lastHit[i]) return false;
            taken -= lastHit[i];
        } else {
            hitAt[i] = tickCount;
        }
        lastHit[i] = amount;
        crystalHealth[i] -= taken;
        Vec3 at = crystals[i].getBoundingBox().getCenter();
        if (crystalHealth[i] > 0) {
            sound(SoundEvents.AMETHYST_BLOCK_HIT, at, 1);
            particles(dust(element), at, 6, 0.3);
            return true;
        }
        crystalHealth[i] = 0;
        entityData.set(BROKEN, (byte) (entityData.get(BROKEN) | element.bit()));
        sound(SoundEvents.AMETHYST_CLUSTER_BREAK, at, 0.8F);
        particles(dust(element), at, 30, 0.4);
        flinch();
        if (lit() == element) stop(SerpentFight.get().attack(element).rest());
        if (open()) {
            stop(0);
            openTicks = SerpentFight.get().regrowTicks();
            sound(SoundEvents.RAVAGER_ROAR, position(), 0.7F);
        }
        return true;
    }

    /** Shuts the jaws and grows all four crystals back. */
    void regrow() {
        openTicks = 0;
        Arrays.fill(crystalHealth, SerpentFight.get().crystalHealth());
        entityData.set(BROKEN, (byte) 0);
        stop(FIRST_REST);
        if (level().isClientSide) return;
        sound(SoundEvents.AMETHYST_BLOCK_RESONATE, position(), 0.8F);
        for (SerpentCrystal crystal : crystals) particles(dust(crystal.element), crystal.getBoundingBox().getCenter(), 15, 0.3);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (outOfRange(source)) return false;
            if (!open()) amount *= SerpentFight.get().closedShare();
        }
        return super.hurt(source, amount);
    }

    /** Nobody may shoot it from where it can't answer. */
    private boolean outOfRange(DamageSource source) {
        Entity from = source.getEntity();
        SerpentFight fight = SerpentFight.get();
        double range = fight.range();
        // While the jaws are shut it can only answer with the crystals it has left.
        if (!open()) range = Math.min(range, Arrays.stream(Element.ALL).filter(e -> !broken(e)).mapToDouble(e -> fight.attack(e).reach()).max().orElse(range));
        // An arrow without an owner names itself.
        if (from instanceof Projectile && from == source.getDirectEntity()) from = null;
        // Nobody is named for a dispenser's arrow or for lit TNT, so those count only while a player stands where it can answer.
        if (from == null) return !level().hasNearbyAlivePlayer(getX(), getY(), getZ(), range);
        return from.level() == level() && from.distanceToSqr(this) > range * range;
    }

    // --- parts ---

    @Override
    public void setPos(double x, double y, double z) {
        super.setPos(x, y, z);
        // On its way the parts lie along the track, wherever its own box is.
        if (parts != null && way == null) placeParts();
    }

    /** Whether all of it has room there while it rests, up to the head. */
    public static boolean fits(Level level, Vec3 at, float coil) {
        float[] rest = new float[SerpentPose.SIZE];
        SerpentPose.fill(rest, SerpentPose.NONE, 0, 1, 0, new Vector3f());
        Vector3f[][] parts = SerpentPose.boxes(rest, CRYSTALS, new SerpentPose.Place(coil, new Vector3f(), null, new Vector3f(), 0));
        for (int i = 0; i < parts[0].length; i++) {
            float[] size = i < NECK.length ? NECK[i] : COILED;
            if (!level.noCollision(AABB.ofSize(at.add(parts[0][i].x, parts[0][i].y, -parts[0][i].z), size[0], size[1], size[0]))) return false;
        }
        for (Vector3f crystal : parts[1]) {
            if (!level.noCollision(AABB.ofSize(at.add(crystal.x, crystal.y, -crystal.z), SerpentCrystal.SIZE, SerpentCrystal.SIZE, SerpentCrystal.SIZE))) return false;
        }
        return true;
    }

    private void placeParts() {
        Vector3f[][] at = SerpentPose.boxes(pose(), CRYSTALS, place(position(), 1));
        for (int i = 0; i < body.length; i++) body[i].centre(position().add(at[0][i].x, at[0][i].y, -at[0][i].z));
        for (int i = 0; i < crystals.length; i++) {
            Vec3 to = position().add(at[1][i].x, at[1][i].y - SerpentCrystal.SIZE / 2, -at[1][i].z);
            crystals[i].setOldPosAndRot();
            crystals[i].setPos(to);
        }
    }

    /** Its own box only fits the coil. While it is stretched out, its parts are hit instead. */
    @Override
    public boolean isPickable() {
        return super.isPickable() && stretched() < 0.5F;
    }

    @Override
    public boolean isInWall() {
        return !crawling() && super.isInWall();
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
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
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    protected void doPush(Entity entity) {}

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(14, 8, 14);
    }

    @Override
    public void aiStep() {
        // Only falling is left, for when the ground under it is dug away. Crawling goes by the track.
        setDeltaMovement(0, crawling() ? 0 : Math.min(0, getDeltaMovement().y), 0);
        super.aiStep();
    }

    // --- how it holds itself ---

    @Override
    protected boolean posedOnServer() {
        return true;
    }

    @Override
    protected int move() {
        return crawling() ? SerpentPose.SLITHER : open() ? SerpentPose.OPEN : entityData.get(SHOW);
    }

    @Override
    protected int riseMove() {
        return SerpentPose.SPAWN;
    }

    @Override
    protected int deathMove() {
        return SerpentPose.DEATH;
    }

    @Override
    protected void fill(float[] o, int move, int ticks) {
        Vector3f aim = entityData.get(AIM);
        SerpentPose.fill(o, move, ticks, entityData.get(WINDUP), entityData.get(WIND), new Vector3f(aim.x, aim.y, -aim.z).rotateY(-entityData.get(COIL) * Mth.DEG_TO_RAD));
        if (move == SerpentPose.DEATH && crawling()) SerpentPose.fallen(o, ticks);
    }

    @Override
    protected int fade(int from, int to) {
        if (to == SerpentPose.SLITHER) return SerpentPose.UNCOIL_TICKS;
        if (from == SerpentPose.SLITHER && to != SerpentPose.DEATH) return SerpentPose.COILED_TICKS;
        // The blow itself follows straight on from the windup.
        return to == from + SerpentPose.STRUCK && from > SerpentPose.NONE && to < SerpentPose.OPEN ? 1 : 8;
    }

    @Override
    public void tick() {
        if (!entityData.get(WAY).equals(wayTag)) take(entityData.get(WAY));
        crawledWas = crawled;
        super.tick();
        if (crawling()) crawl();
        else if (way != null && --settle <= 0) way = null;
        placeParts();
    }

    // --- crawling to a new spot ---

    public boolean crawling() {
        return !wayTag.isEmpty();
    }

    /** 0 coiled to 1 stretched out along its way. */
    public float stretched() {
        return way == null ? 0 : pose()[SerpentPose.LIE];
    }

    /** Where its coil and its way are, seen from the point it is drawn at. */
    SerpentPose.Place place(Vec3 drawn, float partialTick) {
        if (way == null) return new SerpentPose.Place(entityData.get(COIL), new Vector3f(), null, new Vector3f(), 0);
        float tick = Mth.lerp(partialTick, crawledWas, crawled);
        // Half way along, all of the body lies on the track, so nobody sees the coil change places.
        boolean there = !crawling() || tick > way.ticks / 2F;
        return new SerpentPose.Place(there ? way.track.yaw() : way.coil, pixels((there ? way.to : way.from).subtract(drawn)), way.track, pixels(way.from.subtract(drawn)), way.gone(tick));
    }

    private void take(CompoundTag tag) {
        wayTag = tag;
        SerpentWay next = SerpentWay.load(tag);
        if (next != null) {
            way = next;
            crawled = crawledWas = entityData.get(CRAWLED);
        } else {
            wayTag = new CompoundTag();
            if (way == null) return;
            crawled = crawledWas = way.ticks;
            settle = SerpentPose.COILED_TICKS + 2;
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        // Small gaps close on their own, so nothing jumps.
        if (CRAWLED.equals(key) && level().isClientSide && Math.abs(entityData.get(CRAWLED) - crawled) > 8) crawled = crawledWas = entityData.get(CRAWLED);
        if (CRAWLED.equals(key)) told = entityData.get(CRAWLED);
    }

    private void crawl() {
        if (isDeadOrDying()) {
            if (!level().isClientSide) setPos(way.middle(crawled));
            return;
        }
        resetFallDistance();
        if (level().isClientSide) {
            told++;
            crawled = Math.min(way.ticks, crawled + 1 + Mth.clamp((told - crawled) * 0.2F, -0.4F, 0.4F));
            dig();
            return;
        }
        crawled++;
        if (crawled % TELL == 0) entityData.set(CRAWLED, (int) crawled);
        // By now the neck lies on the ground, so it can forget which way it looked.
        if (crawled == SerpentPose.UNCOIL_TICKS + 2) entityData.set(WIND, 0F);
        if (crawled % 7 == 0) sound(SoundEvents.ROOTED_DIRT_STEP, mouth(), 0.5F);
        if (crawled % 23 == 0) sound(SoundEvents.ROOTED_DIRT_BREAK, position(), 0.5F);
        if (crawled < way.ticks) {
            setPos(way.middle(crawled));
            return;
        }
        setPos(way.to);
        entityData.set(COIL, way.track.yaw());
        entityData.set(WAY, new CompoundTag());
        take(entityData.get(WAY));
        fought = 0;
        rest = Math.max(rest, SETTLED_REST);
    }

    /** Dust where the body rubs over the ground. */
    private void dig() {
        if (stretched() < 0.9F) return;
        ModelPart part = body[random.nextInt(body.length)];
        BlockPos below = BlockPos.containing(part.getX(), part.getY() - 0.3, part.getZ());
        var state = level().getBlockState(below);
        if (state.getRenderShape() == RenderShape.INVISIBLE) return;
        double turn = random.nextDouble() * Math.PI * 2;
        level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), part.getX() + Math.cos(turn) * 0.7, below.getY() + 1.1, part.getZ() + Math.sin(turn) * 0.7, 0, 0.1, 0);
    }

    /** Sets off for a new spot. False when there is none it can get to. */
    private boolean slither(Player player) {
        SerpentFight fight = SerpentFight.get();
        if (home == null) home = position();
        double reach = Math.min(fight.range(), Arrays.stream(Element.ALL).filter(e -> !broken(e)).mapToDouble(e -> fight.attack(e).reach()).max().orElse(fight.range()));
        SerpentWay next = SerpentWay.find(level(), random, position(), entityData.get(COIL), home, player, reach, fight.slither());
        if (next == null) return false;
        stop(0);
        entityData.set(CRAWLED, 0);
        entityData.set(WAY, next.save());
        take(entityData.get(WAY));
        sound(SoundEvents.ROOTED_DIRT_BREAK, position(), 0.5F);
        return true;
    }

    private void show(int move, int ticks) {
        entityData.set(SHOW, (byte) move);
        showTicks = ticks;
    }

    /** Turns the neck after whoever is near. */
    private void wind() {
        if (rising() || windup > 0 && windup < LOCK || entityData.get(SHOW) > SerpentPose.STRUCK) return;
        Player near = prey != null ? prey : level().getNearestPlayer(getX(), getY(), getZ(), SerpentFight.get().range(), EntitySelector.NO_SPECTATORS);
        if (near == null) return;
        float wind = entityData.get(WIND), to = wind + Mth.degreesDifference(wind, yaw(near.position().subtract(position())) - entityData.get(COIL));
        if (Math.abs(to) > MOST_WIND) to = Mth.wrapDegrees(to);
        float most = open() ? 2 : 12, step = Mth.clamp((to - wind) * 0.3F, -most, most);
        if (Math.abs(step) > 0.05F) entityData.set(WIND, wind + step);
    }

    // --- attacks ---

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (home == null && onGround()) home = position();
        // The jaws of an open serpent only shut again once it lies coiled.
        if (crawling()) return;
        wind();
        if (showTicks > 0 && --showTicks == 0) show(SerpentPose.NONE, 0);
        if (openTicks > 0) {
            if (--openTicks == 0) regrow();
            else if (openTicks % 5 == 0) particles(ParticleTypes.END_ROD, new Vec3(getX(), getY(1), getZ()), 3, 0.3);
            return;
        }
        Element element = lit();
        if (element == null) {
            if (rest > 0) rest--;
            else begin();
            return;
        }
        Attack attack = SerpentFight.get().attack(element);
        windup--;
        if (aim == null || windup >= LOCK) follow(attack);
        if (windup == LOCK || lunge == null) lunge = mouth();
        warn(element, attack);
        if (windup > 0) return;
        strike(element, attack);
        fought++;
        stop(attack.rest());
        show(element.ordinal() + 1 + SerpentPose.STRUCK, SerpentPose.STRUCK_TICKS);
    }

    private void begin() {
        SerpentFight fight = SerpentFight.get();
        Player near = level().getNearestPlayer(getX(), getY(), getZ(), fight.range(), EntitySelector.NO_CREATIVE_OR_SPECTATOR);
        if (near == null) {
            rest = 10;
            return;
        }
        int most = fight.slither().attacks();
        if (most > 0 && fought >= most && slither(near)) return;
        double away = near.distanceTo(this);
        List<Element> ready = Arrays.stream(Element.ALL).filter(e -> !broken(e) && fight.attack(e).reach() >= away).toList();
        if (ready.isEmpty()) {
            if (most > 0 && slither(near)) return;
            rest = 20;
            return;
        }
        Element next = ready.get(random.nextInt(ready.size()));
        prey = near;
        windup = fight.attack(next).windup();
        entityData.set(LIT, (byte) next.ordinal());
        entityData.set(WINDUP, windup);
        entityData.set(AIM, near.getBoundingBox().getCenter().subtract(position()).toVector3f());
        show(next.ordinal() + 1, 0);
        sound(SoundEvents.AMETHYST_BLOCK_CHIME, crystal(next).position(), 0.6F + next.ordinal() * 0.2F);
    }

    /** Ends whatever is being wound up and waits before the next attack. */
    private void stop(int rest) {
        entityData.set(LIT, (byte) -1);
        show(SerpentPose.NONE, 0);
        this.rest = rest;
        windup = 0;
        prey = null;
        aim = null;
        lunge = null;
        spots.clear();
    }

    private void follow(Attack attack) {
        if (prey == null || prey.isRemoved() || prey.level() != level()) {
            // Someone who left is not chased. A bite goes where they last stood.
            if (aim == null) aim = position();
            return;
        }
        aim = prey.getBoundingBox().getCenter();
        entityData.set(AIM, aim.subtract(position()).toVector3f());
        if (attack.kind() != Kind.ROOTS) return;
        spots.clear();
        for (Player player : level().players()) {
            if (EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player) && player.isAlive() && player.distanceTo(this) <= attack.reach()) {
                Vec3 ground = ground(player);
                if (ground != null) spots.add(ground);
            }
        }
    }

    /** The top of the ground under someone, or null when they are too high up for roots. */
    private @Nullable Vec3 ground(Player player) {
        Vec3 feet = player.position().add(0, 0.1, 0);
        var hit = level().clip(new ClipContext(feet, feet.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? null : hit.getLocation();
    }

    private Vec3 mouth() {
        return body[3].getBoundingBox().getCenter();
    }

    private void warn(Element element, Attack attack) {
        if (tickCount % 2 != 0) return;
        particles(dust(element), crystal(element).getBoundingBox().getCenter(), 3, 0.3);
        switch (attack.kind()) {
            case BITE -> particles(dust(element), mouth(), 3, 0.4);
            case ROOTS -> spots.forEach(spot -> particles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), spot, 6, ROOT_WIDTH / 3));
            case SWEEP -> ring(dust(element), attack.reach());
        }
    }

    private void strike(Element element, Attack attack) {
        switch (attack.kind()) {
            case BITE -> bite(element, attack);
            case SWEEP -> sweep(element, attack);
            case ROOTS -> roots(element, attack);
        }
    }

    /** A straight lunge that walls stop. */
    private void bite(Element element, Attack attack) {
        Vec3 from = lunge, way = aim.subtract(from).normalize();
        // The reach counts along the ground, however high the head was.
        double length = Math.min(attack.reach() / Math.max(0.1, way.horizontalDistance()), attack.reach() + from.y - getY());
        Vec3 to = level().clip(new ClipContext(from, from.add(way.scale(length)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        sound(SoundEvents.EVOKER_FANGS_ATTACK, from, 0.6F);
        for (double d = 0; d < from.distanceTo(to); d += 0.75) particles(dust(element), from.add(way.scale(d)), 4, 0.25);
        for (LivingEntity target : targets(new AABB(from, to).inflate(1))) {
            AABB box = target.getBoundingBox().inflate(0.6);
            if (box.contains(from) || box.clip(from, to).isPresent()) hit(element, attack, target);
        }
    }

    /** All around the coil and close to the ground, so a jump clears it. */
    private void sweep(Element element, Attack attack) {
        double reach = attack.reach();
        sound(SoundEvents.PLAYER_ATTACK_SWEEP, position(), 0.5F);
        ring(ParticleTypes.SWEEP_ATTACK, reach * 0.6);
        for (LivingEntity target : targets(new AABB(position(), position()).inflate(reach, 0, reach).expandTowards(0, 1, 0).expandTowards(0, -1, 0))) {
            double x = target.getX() - getX(), z = target.getZ() - getZ();
            if (x * x + z * z <= reach * reach) hit(element, attack, target);
        }
    }

    private void roots(Element element, Attack attack) {
        List<LivingEntity> struck = new ArrayList<>();
        for (Vec3 spot : spots) {
            sound(SoundEvents.ROOTED_DIRT_BREAK, spot, 0.6F);
            particles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()), spot.add(0, 0.8, 0), 40, ROOT_WIDTH / 3);
            AABB box = AABB.ofSize(spot.add(0, 1, 0), ROOT_WIDTH, 2.2, ROOT_WIDTH);
            for (LivingEntity target : targets(box)) if (!struck.contains(target)) struck.add(target);
        }
        for (LivingEntity target : struck) hit(element, attack, target);
    }

    /** Players and what fights at their side. Other monsters are left alone unless they are after the serpent. */
    private List<LivingEntity> targets(AABB box) {
        return level().getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e)
                && (!(e instanceof Enemy) || e instanceof Mob mob && mob.getTarget() == this));
    }

    private void hit(Element element, Attack attack, LivingEntity target) {
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * attack.damage();
        if (!target.hurt(damageSources().mobAttack(this), damage)) return;
        switch (element) {
            case IGNIS -> target.igniteForSeconds(4);
            case AQUA -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
            case TERRA -> {
                target.setDeltaMovement(target.getDeltaMovement().add(0, 0.6, 0));
                target.hurtMarked = true;
            }
            case AER -> {
                target.knockback(1.5, getX() - target.getX(), getZ() - target.getZ());
                target.hurtMarked = true;
            }
        }
    }

    // --- effects ---

    private static ParticleOptions dust(Element element) {
        return new DustParticleOptions(Vec3.fromRGB24(element.color).toVector3f(), 1.2F);
    }

    private void particles(ParticleOptions kind, Vec3 at, int count, double spread) {
        if (level() instanceof ServerLevel server) server.sendParticles(kind, at.x, at.y, at.z, count, spread, spread, spread, 0);
    }

    private void ring(ParticleOptions kind, double radius) {
        for (int i = 0; i < 24; i++) {
            double turn = Math.PI * 2 * i / 24;
            particles(kind, position().add(Math.cos(turn) * radius, 0.3, Math.sin(turn) * radius), 1, 0);
        }
    }

    private void sound(SoundEvent sound, Vec3 at, float pitch) {
        level().playSound(null, BlockPos.containing(at), sound, getSoundSource(), 1.5F, pitch);
    }

    // --- saving ---

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag health = new ListTag();
        for (float h : crystalHealth) health.add(FloatTag.valueOf(h));
        tag.put("Crystals", health);
        tag.putInt("JawsOpen", openTicks);
        tag.putFloat("Coil", entityData.get(COIL));
        tag.putInt("Fought", fought);
        if (crawling()) {
            tag.put("Way", wayTag.copy());
            tag.putInt("Crawled", (int) crawled);
        }
        if (home == null) return;
        tag.putDouble("HomeX", home.x);
        tag.putDouble("HomeY", home.y);
        tag.putDouble("HomeZ", home.z);
    }

    /** An attack that was being wound up starts over after a reload. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(COIL, tag.getFloat("Coil"));
        fought = tag.getInt("Fought");
        home = tag.contains("HomeX") ? new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ")) : null;
        if (SerpentWay.load(tag.getCompound("Way")) != null) {
            entityData.set(CRAWLED, tag.getInt("Crawled"));
            entityData.set(WAY, tag.getCompound("Way").copy());
            take(entityData.get(WAY));
        }
        ListTag health = tag.getList("Crystals", Tag.TAG_FLOAT);
        if (health.size() != crystalHealth.length) return;
        int broken = 0;
        for (Element element : Element.ALL) {
            float h = Math.max(0, health.getFloat(element.ordinal()));
            crystalHealth[element.ordinal()] = h;
            if (h == 0) broken |= element.bit();
        }
        entityData.set(BROKEN, (byte) broken);
        // Never leave it open for good, whatever the file says.
        openTicks = broken == ALL_BROKEN ? Math.max(1, tag.getInt("JawsOpen")) : 0;
    }
}
