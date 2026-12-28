package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.registry.ATRegistry;
import net.minecraft.core.component.DataComponents;
import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATGolemTables;
import com.arsthaumaturgia.registry.ATCritters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Sourcestone Bulwark: a slow 2.5-block guardian. While Source Jars near it can pay its upkeep it holds a ward
 * (no hostile spawns in range) and taunts nearby monsters onto itself; ward size, upkeep and pace come from
 * {@code ars_thaumaturgia/golem_bulwark/defaults.json}. It keeps to the spot it was set down, strikes monsters that
 * reach it, mends with Sourcestone, and folds back into its item on a sneaking empty-hand use.
 */
public class SourcestoneBulwark extends PathfinderMob {
    public static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/entity/sourcestone_bulwark.png");
    public static final ResourceLocation GLOW = ArsThaumaturgia.id("textures/entity/sourcestone_bulwark_glow.png");
    private static final EntityDataAccessor<Boolean> FED = SynchedEntityData.defineId(SourcestoneBulwark.class, EntityDataSerializers.BOOLEAN);
    private static final int HOME_RADIUS = 6;
    private int attackAnim;

    public SourcestoneBulwark(EntityType<? extends SourcestoneBulwark> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 400.0)
                .add(Attributes.ARMOR, 16.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.0)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FED, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, false, false,
                e -> e instanceof Enemy && e.distanceToSqr(this) < 64));
    }

    /** Keep it near where it was set down. */
    public void setHome(BlockPos pos) {
        restrictTo(pos, HOME_RADIUS);
    }

    public boolean isFed() {
        return entityData.get(FED);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (attackAnim > 0) attackAnim--;
        if (level() instanceof ServerLevel server) {
            if (!hasRestriction()) setHome(blockPosition());
            ATGolemTables.BulwarkConfig cfg = ATGolemTables.bulwark();
            if (tickCount % cfg.pulseTicks() == 1) entityData.set(FED, ArchwoodGolemEvents.bulwarkPulse(server, this, cfg));
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        attackAnim = 10;
        level().broadcastEntityEvent(this, (byte) 4);
        return super.doHurtTarget(target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4) attackAnim = 10;
        else super.handleEntityEvent(id);
    }

    public int attackAnim() {
        return attackAnim;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof Player) && super.canAttack(target);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty() && player.isShiftKeyDown()) {
            if (!level().isClientSide) {
                ItemStack item = new ItemStack(ATCritters.SOURCESTONE_BULWARK_ITEM.get());
                if (getHealth() < getMaxHealth()) item.set(ATRegistry.BULWARK_HEALTH.get(), getHealth());
                if (hasCustomName()) item.set(DataComponents.CUSTOM_NAME, getCustomName());
                if (!player.addItem(item)) spawnAtLocation(item);
                ArchwoodGolemEvents.removeWard(level(), getUUID());
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (held.is(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "sourcestone"))) && getHealth() < getMaxHealth()) {
            if (!level().isClientSide) {
                heal(25.0F);
                held.consume(1, player);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        // It has to be mended again, the same as one picked up hurt.
        ItemStack item = new ItemStack(ATCritters.SOURCESTONE_BULWARK_ITEM.get());
        item.set(ATRegistry.BULWARK_HEALTH.get(), 1.0F);
        if (hasCustomName()) item.set(DataComponents.CUSTOM_NAME, getCustomName());
        spawnAtLocation(item);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) ArchwoodGolemEvents.removeWard(level(), getUUID());
        super.remove(reason);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (hasRestriction()) tag.put("Home", NbtUtils.writeBlockPos(getRestrictCenter()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "Home").ifPresent(this::setHome);
    }
}
