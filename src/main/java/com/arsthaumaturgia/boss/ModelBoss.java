package com.arsthaumaturgia.boss;

import com.arsthaumaturgia.boss.model.Motion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A boss with one of the big block models. It rises when it appears, and takes its time to fall. */
public abstract class ModelBoss extends ATBoss {
    private static final EntityDataAccessor<Boolean> RISING = SynchedEntityData.defineId(ModelBoss.class, EntityDataSerializers.BOOLEAN);
    /** The game time its move began at, for someone who first sees it in the middle of one. Only for a boss posed on the server. */
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(ModelBoss.class, EntityDataSerializers.LONG);
    private static final byte FLINCH = 70;
    private static final int FLINCH_TICKS = 10;

    private final Motion motion;
    private final int riseTicks, deathTicks;
    private int rose;
    private int shown = -1;
    private int shownTicks;
    private int flinch, flinchWas;

    protected ModelBoss(EntityType<? extends ModelBoss> type, Level level, int numbers, int riseTicks, int deathTicks) {
        super(type, level);
        motion = new Motion(numbers);
        this.riseTicks = riseTicks;
        this.deathTicks = deathTicks;
    }

    /** What it is doing, as its pose class numbers it. Only asked while it is alive and up. */
    protected abstract int move();

    protected abstract int riseMove();

    protected abstract int deathMove();

    /** Writes how it stands this many ticks into the move. */
    protected abstract void fill(float[] o, int move, int ticks);

    /** How long one move fades into the next. */
    protected int fade(int from, int to) {
        return 7;
    }

    /** True for a boss whose hit boxes follow its pose. */
    protected boolean posedOnServer() {
        return false;
    }

    // --- model space: pixels, up is y, front is -z, and x to the right for someone who looks at its front ---

    /** From the model to blocks from its feet, before it turns. */
    public static Vec3 blocks(Vector3f px) {
        return new Vec3(px.x / 16, px.y / 16, -px.z / 16);
    }

    public static Vector3f pixels(Vec3 blocks) {
        return new Vector3f((float) blocks.x * 16, (float) blocks.y * 16, (float) -blocks.z * 16);
    }

    public static Vec3 turned(Vec3 offset, float yaw) {
        return offset.yRot(-yaw * Mth.DEG_TO_RAD);
    }

    /** Which way something lies, as a yaw. */
    protected static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
    }

    // --- state ---

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RISING, true);
        builder.define(SINCE, -1L);
    }

    public boolean rising() {
        return entityData.get(RISING);
    }

    protected void endRise() {
        if (rising()) entityData.set(RISING, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Risen", !rising());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(RISING, !tag.getBoolean("Risen"));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && rising() && ++rose >= riseTicks) endRise();
        if (level().isClientSide || posedOnServer()) tickPose();
    }

    private void tickPose() {
        int move = isDeadOrDying() ? deathMove() : rising() ? riseMove() : move();
        if (move != shown) {
            boolean first = shown < 0;
            if (!first) motion.change(fade(shown, move));
            shown = move;
            shownTicks = 0;
            if (!level().isClientSide) entityData.set(SINCE, level().getGameTime());
            else if (first && posedOnServer()) shownTicks = into(entityData.get(SINCE), level().getGameTime());
        } else {
            shownTicks++;
        }
        motion.tick(o -> fill(o, shown, shownTicks));
        flinchWas = flinch;
        flinch = Math.max(hurtTime, Math.max(0, flinch - 1));
        if (level().isClientSide && (shown == riseMove() || shown == deathMove())) dig();
    }

    /** How far into its move it is. A new boss reaches the players around it before its first tick, with no start time yet. */
    public static int into(long since, long now) {
        return since < 0 ? 0 : (int) Mth.clamp(now - since, 0, 10000);
    }

    /** The ground breaks up around it as it comes and goes. */
    private void dig() {
        BlockPos below = BlockPos.containing(getX(), getY() - 0.2, getZ());
        var state = level().getBlockState(below);
        if (state.getRenderShape() == RenderShape.INVISIBLE) return;
        for (int i = 0; i < 4; i++) {
            double turn = random.nextDouble() * Math.PI * 2, out = getBbWidth() * (0.3 + 0.5 * random.nextDouble());
            level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), getX() + Math.cos(turn) * out, getY() + 0.1, getZ() + Math.sin(turn) * out, 0, 0.2, 0);
        }
    }

    protected int shown() {
        return shown;
    }

    protected int shownTicks() {
        return shownTicks;
    }

    protected float[] pose() {
        return motion.now();
    }

    public float[] pose(float partialTick) {
        return motion.at(partialTick);
    }

    /** 1 right after a hit, 0 once it is over it. */
    public float flinch(float partialTick) {
        return Mth.lerp(partialTick, flinchWas, flinch) / FLINCH_TICKS;
    }

    /** It flinches from a hit that costs it no health of its own. */
    protected void flinch() {
        level().broadcastEntityEvent(this, FLINCH);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == FLINCH) flinch = FLINCH_TICKS;
        else super.handleEntityEvent(id);
    }

    @Override
    protected void tickDeath() {
        if (++deathTime < deathTicks || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    // The boxes and attacks turn with the body, so the body always faces the way the server says.
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = getYRot();
            }
        };
    }

    protected void turnTo(Vec3 at, float most) {
        float yaw = Mth.approachDegrees(getYRot(), yaw(at.subtract(position())), most);
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
    }
}
