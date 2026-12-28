package com.arsthaumaturgia.summon.stag;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.piece.PieceData;
import com.hollingsworth.arsnouveau.common.entity.familiar.FamiliarEntity;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;

/**
 * The Stag familiar, a ground mount with four antler powers that all work at once. Its owner alone can ride it.
 * Aer jumps again in the air, Aqua runs on water, Terra climbs full blocks and Ignis burns what it charges into.
 *
 * <p>The game of the rider moves it, as with a horse, and the server only hears where it went. What the server decides
 * (burning, falls) is therefore read from the way it has come and never from its speed.
 */
public class Stag extends FamiliarEntity implements PlayerRideableJumping {
    public static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/entity/familiar_archwood_stag.png");

    /** Ticks after running over an edge in which a jump still counts as one from the ground. */
    private static final int EDGE = 3;
    private static final int BURN_PAUSE = 20;
    /** No ride is this fast, so a longer way in one tick was a teleport. */
    private static final double TELEPORT = 10;

    /** When it was called, in the time of the world. It rises from the ground for a moment then. */
    private static final EntityDataAccessor<Long> CALLED = SynchedEntityData.defineId(Stag.class, EntityDataSerializers.LONG);

    /** The top of the saddle in pixels: up, and behind the middle of the body. */
    private static final double SADDLE_UP = 47.2, SADDLE_BACK = 5;
    /** Degrees the body turns in a tick. */
    private static final float TURN = 16;

    /** Only where it is drawn. */
    private final StagMotion motion = new StagMotion();
    private boolean moved;
    private double[] seat = {0, SADDLE_UP, SADDLE_BACK};

    private float jumpPending;
    private int airTicks;
    private boolean airJumped;

    private Vec3 lastPos;
    private Vec3 lastMove = Vec3.ZERO;
    private boolean lastGround = true;
    private long lastLeap;
    private final Int2LongOpenHashMap burned = new Int2LongOpenHashMap();

    public Stag(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    static boolean aer() {
        return PieceData.flag("stag.aer");
    }

    static boolean aqua() {
        return PieceData.flag("stag.aqua");
    }

    static boolean terra() {
        return PieceData.flag("stag.terra");
    }

    static boolean ignis() {
        return PieceData.flag("stag.ignis");
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CALLED, 0L);
    }

    void called() {
        entityData.set(CALLED, level().getGameTime());
    }

    // --- riding ---

    private boolean owns(Entity e) {
        return e.getUUID().equals(getOwnerID());
    }

    @Override
    protected @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || isVehicle() || player.isSecondaryUseActive() || !owns(player)) return super.mobInteract(player, hand);
        // Dyes, name tags and familiar cosmetics go on before the rider does.
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty()) {
            InteractionResult used = held.interactLivingEntity(player, this, hand);
            if (used.consumesAction()) return used;
        }
        if (!level().isClientSide) {
            getNavigation().stop();
            player.setYRot(getYRot());
            player.setXRot(getXRot());
            player.startRiding(this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected boolean canAddPassenger(@NotNull Entity passenger) {
        return super.canAddPassenger(passenger) && owns(passenger);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : super.getControllingPassenger();
    }

    /** In the saddle. Where it is drawn, the rider goes up and down with the back, and less so in the rider's own eyes. */
    @Override
    protected @NotNull Vec3 getPassengerAttachmentPoint(@NotNull Entity rider, @NotNull EntityDimensions size, float scale) {
        boolean drawn = level().isClientSide;
        double yaw = Math.toRadians(drawn ? yBodyRot : getYRot()), sway = !drawn ? 0 : rider instanceof Player player && player.isLocalPlayer() ? 0.5 : 1;
        double side = seat[0] * sway, up = SADDLE_UP + (seat[1] - SADDLE_UP) * sway, back = SADDLE_BACK + (seat[2] - SADDLE_BACK) * sway;
        return new Vec3(-Math.cos(yaw) * side + Math.sin(yaw) * back, up, -Math.sin(yaw) * side - Math.cos(yaw) * back).scale(scale / 16);
    }

    @Override
    public boolean canTeleport() {
        return !isVehicle() && super.canTeleport();
    }

    @Override
    protected @NotNull Vec3 getRiddenInput(Player player, @NotNull Vec3 input) {
        return new Vec3(player.xxa * 0.5F, 0, player.zza > 0 ? player.zza : player.zza * 0.25F);
    }

    /** The familiar's own speed is for following. Effects that change it change the ride by the same share. */
    @Override
    protected float getRiddenSpeed(@NotNull Player player) {
        double own = getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        return (float) (PieceData.number("stag.speed") * (own > 0 ? getAttributeValue(Attributes.MOVEMENT_SPEED) / own : 1));
    }

    @Override
    protected void tickRidden(@NotNull Player player, @NotNull Vec3 input) {
        super.tickRidden(player, input);
        setRot(player.getYRot(), player.getXRot() * 0.5F);
        yRotO = yBodyRot = yHeadRot = getYRot();
        if (!isControlledByLocalInstance()) return;
        if (onGround()) {
            airTicks = 0;
            airJumped = false;
        } else {
            airTicks++;
        }
        if (jumpPending <= 0) return;
        if (airTicks <= EDGE) {
            airTicks = EDGE + 1;
            leap(PieceData.number("stag.leap") * jumpPending, jumpPending, input);
        } else if (aer()) {
            if (!airJumped) {
                airJumped = true;
                leap(PieceData.number("stag.air_leap"), 1, input);
            }
        } else {
            return;
        }
        jumpPending = 0;
    }

    private void leap(double up, float push, Vec3 input) {
        Vec3 move = getDeltaMovement();
        Vec3 ahead = input.z > 0 ? Vec3.directionFromRotation(0, getYRot()).scale(0.4 * push) : Vec3.ZERO;
        setDeltaMovement(move.x + ahead.x, up * getBlockJumpFactor() + getJumpBoostPower(), move.z + ahead.z);
        hasImpulse = true;
        resetFallDistance();
        CommonHooks.onLivingJump(this);
    }

    /** Stays true in the air, because the game drops the rider's key press otherwise and the second jump would never come. */
    @Override
    public boolean canJump() {
        return isVehicle();
    }

    @Override
    public void onPlayerJump(int power) {
        jumpPending = power >= 90 ? 1 : 0.4F + 0.4F * Math.max(power, 0) / 90F;
    }

    /** The server sees the leap itself in {@link #tick()}, because a short tap never sends this. */
    @Override
    public void handleStartJump(int power) {}

    @Override
    public void handleStopJump() {}

    @Override
    public boolean causeFallDamage(float distance, float multiplier, @NotNull DamageSource source) {
        float past = distance - PieceData.whole("stag.safe_fall");
        return past > 0 && super.causeFallDamage(past, multiplier, source);
    }

    @Override
    public @NotNull Vec3 getDismountLocationForPassenger(@NotNull LivingEntity rider) {
        float side = rider.getMainArm() == HumanoidArm.RIGHT ? 90 : -90;
        for (float turn : new float[] {side, -side, 180, 0}) {
            Vec3 spot = dismount(rider, getCollisionHorizontalEscapeVector(getBbWidth(), rider.getBbWidth(), getYRot() + turn));
            if (spot != null) return spot;
        }
        return position();
    }

    private @Nullable Vec3 dismount(LivingEntity rider, Vec3 off) {
        double x = getX() + off.x, z = getZ() + off.z, top = getBoundingBox().maxY + 0.75;
        for (Pose pose : rider.getDismountPoses()) {
            for (BlockPos.MutableBlockPos pos = BlockPos.containing(x, getY(), z).mutable(); pos.getY() < top; pos.move(0, 1, 0)) {
                double floor = level().getBlockFloorHeight(pos);
                if (pos.getY() + floor > top) break;
                if (!DismountHelper.isBlockFloorValid(floor)) continue;
                Vec3 spot = new Vec3(x, pos.getY() + floor, z);
                if (DismountHelper.canDismountTo(level(), rider, rider.getLocalBoundsForPose(pose).move(spot))) {
                    rider.setPose(pose);
                    return spot;
                }
            }
        }
        return null;
    }

    // --- Terra ---

    /** A player on its back would lift any mob over a full block, so without Terra this has to say no. */
    @Override
    public float maxUpStep() {
        float own = (float) getAttributeValue(Attributes.STEP_HEIGHT);
        return terra() ? Math.max(own, (float) PieceData.number("stag.climb")) : own;
    }

    // --- Aqua ---

    @Override
    public boolean canStandOnFluid(@NotNull FluidState fluid) {
        return aqua() && fluid.is(FluidTags.WATER);
    }

    @Override
    public boolean isPushedByFluid() {
        return !aqua() && super.isPushedByFluid();
    }

    /** Water carries it at half a block, as lava does a Strider. Once under, it comes up. */
    private void rise() {
        if (!isInWater() || !isControlledByLocalInstance()) return;
        BlockPos pos = blockPosition();
        FluidState fluid = level().getFluidState(pos);
        if (!fluid.is(FluidTags.WATER)) return;
        double up = getDeltaMovement().y;
        boolean deep = level().getFluidState(pos.above()).is(FluidTags.WATER);
        if (!deep && CollisionContext.of(this).isAbove(LiquidBlock.STABLE_SHAPE, pos, true)) {
            if (up <= 0) setOnGround(true);
        } else if (up < 0.2 && (deep || fluid.isSource() || !onGround())) {
            setDeltaMovement(getDeltaMovement().multiply(0.8, 0.5, 0.8).add(0, 0.1, 0));
        }
    }

    // --- what the server makes of the way it came ---

    @Override
    public void tick() {
        super.tick();
        if (isRemoved()) return;
        if (aqua()) rise();
        if (level() instanceof ServerLevel server) follow(server);
        else move();
    }

    private void follow(ServerLevel server) {
        Vec3 move = lastPos == null ? Vec3.ZERO : position().subtract(lastPos);
        lastPos = position();
        if (move.length() > TELEPORT) move = Vec3.ZERO;
        if (getControllingPassenger() instanceof Player rider) {
            // A fall starts over at the top of every jump, the second one too.
            if (move.y > 0) resetFallDistance();
            if (move.y - lastMove.y > 0.3 && !onGround() && server.getGameTime() - lastLeap > EDGE) {
                lastLeap = server.getGameTime();
                playSound(SoundEvents.HORSE_JUMP, 0.4F, 1);
                if (!lastGround) server.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 12, 0.5, 0.1, 0.5, 0.05);
            }
            // The rider's game can send two steps in one tick and none in the next.
            double speed = move.add(lastMove).horizontalDistance() / 2 * 20;
            if (ignis() && move.horizontalDistanceSqr() > 0 && speed >= PieceData.number("stag.charge_speed")) charge(server, rider, move);
        }
        lastMove = move;
        lastGround = onGround();
    }

    // --- Ignis ---

    private void charge(ServerLevel server, Player rider, Vec3 move) {
        long now = server.getGameTime();
        if (now % 2 == 0) server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.3, getZ(), 4, 0.5, 0.2, 0.5, 0.01);
        burned.values().removeIf(at -> now - at >= BURN_PAUSE);
        AABB path = getBoundingBox().expandTowards(move.reverse()).inflate(0.5, 0.2, 0.5);
        float damage = (float) PieceData.number("stag.burn_damage");
        for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, path, e -> foe(rider, e) && !burned.containsKey(e.getId()))) {
            if (damage > 0 && !e.hurt(damageSources().source(DamageTypes.IN_FIRE, this, rider), damage)) continue;
            e.igniteForSeconds(PieceData.whole("stag.burn_seconds"));
            burned.put(e.getId(), now);
        }
    }

    /** Monsters and whatever the rider fights already. Villagers, livestock and pets are safe to ride past. */
    private boolean foe(Player rider, LivingEntity e) {
        if (e == this || e == rider || !e.isAlive() || e.fireImmune() || e.isPassengerOfSameVehicle(this) || rider.isAlliedTo(e)) return false;
        if (e instanceof Player other && !rider.canHarmPlayer(other)) return false;
        if (e == getTarget() || e == rider.getLastHurtMob()) return true;
        if (e instanceof Mob mob && (mob.getTarget() == rider || mob.getTarget() == this)) return true;
        return e instanceof Enemy && !(e instanceof NeutralMob);
    }

    // --- look ---

    /** One tick of its gait. The body turns towards where it goes, while the head looks where the rider does. */
    private void move() {
        float want = yBodyRot;
        double dx = getX() - xo, dz = getZ() - zo;
        if (isVehicle() && dx * dx + dz * dz > 0.002) {
            double off = Math.atan2(dz, dx) - Math.PI / 2 - Math.toRadians(getYRot());
            want = getYRot() + (float) (30 * Math.sin(2 * off));
        }
        yBodyRot = moved ? yBodyRotO + Mth.clamp(Mth.wrapDegrees(want - yBodyRotO), -TURN, TURN) : want;
        moved = true;
        double size = getScale(), risen = (double) (level().getGameTime() - entityData.get(CALLED)) / StagMotion.LIFE_RISE;
        motion.tick(getX() / size, getY() / size, getZ() / size, yBodyRot, onGround() || isInWater(), Mth.clamp(risen, 0, 1), Mth.clamp((double) deathTime / StagMotion.LIFE_FALL, 0, 1));
        motion.frame(1, getX() / size, getZ() / size, yBodyRot, 0, 0, 0);
        seat = motion.seat(0, SADDLE_UP, SADDLE_BACK);
    }

    StagMotion motion() {
        if (!moved) move();
        return motion;
    }

    @Override
    public @NotNull AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.2, 0.3, 2.2).expandTowards(0, 3.4, 0);
    }

    @Override
    public ResourceLocation getTexture() {
        return TEXTURE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
}
