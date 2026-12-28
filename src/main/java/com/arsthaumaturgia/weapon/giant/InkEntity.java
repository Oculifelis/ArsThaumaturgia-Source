package com.arsthaumaturgia.weapon.giant;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ink a weapon leaves in the world. It belongs to the player who made it, holds the weapon as it was at that moment, and is
 * gone when its time is up, when that player is gone, or when the world is saved and loaded.
 */
public abstract class InkEntity extends Entity {
    static final DustParticleOptions INK = new DustParticleOptions(new Vector3f(0.09F, 0.07F, 0.14F), 1.3F);
    /** Known to clients too, so that a player's own client can tell whether a right click has anything to do. */
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(InkEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    /** How far from a player their own ink is looked for. */
    private static final double SEARCH = 64;

    private ItemStack weapon = ItemStack.EMPTY;
    private int end;

    protected InkEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Puts it into the world. When its owner already has {@code most} of this kind near, the oldest go. */
    void place(ServerPlayer owner, ItemStack stack, Vec3 at, int ticks, int most) {
        List<? extends InkEntity> old = of(owner, getClass());
        for (int i = 0; i <= old.size() - most; i++) old.get(i).discard();
        entityData.set(OWNER, Optional.of(owner.getUUID()));
        weapon = stack.copy();
        lastFor(ticks);
        setPos(at);
        owner.serverLevel().addFreshEntity(this);
    }

    /** This player's ink of one kind, oldest first. */
    static <T extends InkEntity> List<T> of(Player owner, Class<T> kind) {
        List<T> found = owner.level().getEntitiesOfClass(kind, owner.getBoundingBox().inflate(SEARCH), e -> e.isAlive() && ((InkEntity) e).ownerId().filter(owner.getUUID()::equals).isPresent());
        found.sort(Comparator.comparingInt((T e) -> e.tickCount).reversed());
        return found;
    }

    void lastFor(int ticks) {
        end = tickCount + ticks;
    }

    protected ItemStack weapon() {
        return weapon;
    }

    Optional<UUID> ownerId() {
        return entityData.get(OWNER);
    }

    @Nullable
    private ServerPlayer owner() {
        return ownerId().map(level()::getPlayerByUUID).orElse(null) instanceof ServerPlayer player && player.isAlive() ? player : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            show();
            return;
        }
        ServerPlayer owner = owner();
        if (owner == null) discard();
        else if (tickCount > end) timeUp(owner);
        else act(owner);
    }

    /** One server tick. */
    protected abstract void act(ServerPlayer owner);

    protected void timeUp(ServerPlayer owner) {
        discard();
    }

    /** One client tick: the ink itself is particles until it has a finished look. */
    protected abstract void show();

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, Optional.empty());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }
}
