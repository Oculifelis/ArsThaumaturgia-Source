package com.arsthaumaturgia.summon.moth;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.piece.PieceData;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.hollingsworth.arsnouveau.common.entity.familiar.FlyingFamiliarEntity;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.Locale;

/**
 * The Page Moth familiar, a flying mount that runs on Source. The rider's client moves it, as with a horse, and the server
 * counts the Source. The Source is kept with the owner's familiar data, so calling the moth again does not refill it.
 */
public class PageMoth extends FlyingFamiliarEntity {
    public static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/entity/familiar_manuscript_moth.png");
    private static final String SOURCE_TAG = "moth_source";
    private static final EntityDataAccessor<Integer> SOURCE = SynchedEntityData.defineId(PageMoth.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Boolean> FRESH = SynchedEntityData.defineId(PageMoth.class, EntityDataSerializers.BOOLEAN);
    private static final int SPAWN_TICKS = 26;
    private static final int DEATH_TICKS = 30;
    private static final RawAnimation SPAWN = RawAnimation.begin().thenPlayAndHold("spawn");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    /** What it does with its wings and legs. */
    private enum Gait {
        IDLE, WALK, HOVER, FLY, CLIMB, GLIDE;

        private final RawAnimation move = RawAnimation.begin().thenLoop(name().toLowerCase(Locale.ROOT));

        boolean inAir() {
            return ordinal() >= HOVER.ordinal();
        }
    }

    /** Ticks in the air since Source was last taken. Landing does not reset it, so short hops are not free. */
    private int flown;
    private int burns;
    // Client only: what to show, smoothed.
    private Gait gait = Gait.IDLE;
    private int gaitTicks;
    private float pace, rise, nose, noseO, bank, bankO, yaw;

    public PageMoth(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SOURCE, 0);
        builder.define(FRESH, true);
    }

    // --- Source ---

    public static int capacity() {
        return PieceData.whole("moth.source_capacity");
    }

    public int source() {
        return entityData.get(SOURCE);
    }

    public void setSource(int source) {
        entityData.set(SOURCE, Mth.clamp(source, 0, capacity()));
        if (level().isClientSide || getHolderID() == null) return;
        var cap = CapabilityRegistry.getPlayerDataCap(getOwner());
        var data = cap == null ? null : cap.getFamiliarData(getHolderID());
        if (data != null) data.entityTag.putInt(SOURCE_TAG, source());
    }

    @Override
    public void setTagData(@Nullable CompoundTag tag) {
        super.setTagData(tag);
        if (tag != null) entityData.set(SOURCE, Mth.clamp(tag.getInt(SOURCE_TAG), 0, capacity()));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("fresh", entityData.get(FRESH));
        tag.putInt(SOURCE_TAG, source());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SOURCE, Mth.clamp(tag.getInt(SOURCE_TAG), 0, capacity()));
        entityData.set(FRESH, tag.getBoolean("fresh"));
    }

    @Override
    public double getManaReserveModifier() {
        return PieceData.number("moth.mana_reserve");
    }

    /** Nothing solid right under it. The ground flag is only as good as the last packet, so the server looks for itself. */
    public boolean airborne() {
        return level().noCollision(this, getBoundingBox().move(0, -0.1, 0));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            pose();
            return;
        }
        if (tickCount >= SPAWN_TICKS) entityData.set(FRESH, false);
        if (!isAlive()) return;
        boolean flying = airborne();
        if (getControllingPassenger() instanceof Player rider) {
            // Without this the server takes a hovering mount for a cheat and drops the player.
            setNoGravity(true);
            if (flying && source() > 0 && ++flown >= 20) {
                flown = 0;
                burn(rider);
            }
        }
        if (!flying && tickCount % 20 == 0) drink();
    }

    private void burn(Player rider) {
        setSource(source() - PieceData.whole("moth.source_per_second"));
        if (source() == 0) {
            rider.displayClientMessage(Component.translatable("ars_thaumaturgia.familiar_manuscript_moth.empty"), true);
        } else if (++burns % 5 == 0 || source() < capacity() / 10) {
            tellSource(rider);
        }
    }

    private void tellSource(Player rider) {
        rider.displayClientMessage(Component.translatable("ars_thaumaturgia.familiar_manuscript_moth.source", source(), capacity()), true);
    }

    /** Takes what it can from Source Jars beside it. */
    private void drink() {
        int range = PieceData.whole("moth.fill_range");
        int want = Math.min(PieceData.whole("moth.fill_per_second"), capacity() - source());
        if (want <= 0 || range <= 0 || getOwner() == null) return;
        int there = 0;
        for (var jar : SourceUtil.canTakeSource(blockPosition(), level(), range)) there = Math.min(want, there + jar.getSource().getSource());
        if (there <= 0 || SourceUtil.takeSourceMultipleWithParticles(blockPosition(), level(), range, there) == null) return;
        setSource(source() + there);
        if (getControllingPassenger() instanceof Player rider) tellSource(rider);
    }

    // --- riding ---

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || isVehicle() || !player.getUUID().equals(getOwnerID())) return super.mobInteract(player, hand);
        if (!level().isClientSide && player.startRiding(this)) {
            getNavigation().stop();
            tellSource(player);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : super.getControllingPassenger();
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide) setNoGravity(false);
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions size, float scale) {
        return new Vec3(0, size.height() * PieceData.number("moth.seat_height"), 0);
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        setRot(rider.getYRot(), rider.getXRot() * 0.5F);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    @Override
    public void travel(Vec3 input) {
        if (!(getControllingPassenger() instanceof Player rider) || !isControlledByLocalInstance()) {
            super.travel(input);
            return;
        }
        boolean up = level().isClientSide && PageMothClient.wantsUp(rider);
        var steer = new PageMothFlight.Steering(rider.getYRot(), rider.getXRot(), rider.zza, rider.xxa, up);
        setDeltaMovement(PageMothFlight.next(getDeltaMovement(), steer, source() > 0, !airborne(), tickCount, PageMothFlight.Tuning.config()));
        move(MoverType.SELF, getDeltaMovement());
        calculateEntityAnimation(true);
    }

    @Override
    public ResourceLocation getTexture() {
        return TEXTURE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            boolean fresh = deathTime == 0 && entityData.get(FRESH);
            state.getController().transitionLength(fresh ? 0 : 5);
            return state.setAndContinue(deathTime > 0 ? DEATH : fresh ? SPAWN : gait.move);
        }));
    }

    /** Picks the move from how it really goes, so it is the same for its rider and for those who watch. */
    private void pose() {
        pace = Mth.lerp(0.3F, pace, (float) Math.hypot(getX() - xo, getZ() - zo));
        rise = Mth.lerp(0.3F, rise, (float) (getY() - yo));
        boolean air = airborne();
        noseO = nose;
        bankO = bank;
        nose = Mth.lerp(0.15F, nose, air ? Mth.clamp(-getXRot() * 0.35F, -12, 12) : 0);
        bank = Mth.lerp(0.15F, bank, air ? Mth.clamp(Mth.wrapDegrees(getYRot() - yaw) * 1.5F, -8, 8) : 0);
        yaw = getYRot();
        Gait next;
        if (!air) next = pace > 0.03F ? Gait.WALK : Gait.IDLE;
        else if (isVehicle() && source() == 0) next = Gait.GLIDE;
        else if (rise > 0.12F) next = Gait.CLIMB;
        else next = pace > 0.1F ? Gait.FLY : Gait.HOVER;
        gaitTicks++;
        // Changes in the air wait for a good part of a wing beat.
        if (next == gait || next.inAir() && gait.inAir() && gaitTicks < 12) return;
        gait = next;
        gaitTicks = 0;
    }

    float nose(float partialTick) {
        return Mth.lerp(partialTick, noseO, nose);
    }

    float bank(float partialTick) {
        return Mth.lerp(partialTick, bankO, bank);
    }

    @Override
    protected void tickDeath() {
        if (++deathTime < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    /** The wings reach far past the body. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.6, 1, 3.6).expandTowards(0, 2.5, 0);
    }
}
