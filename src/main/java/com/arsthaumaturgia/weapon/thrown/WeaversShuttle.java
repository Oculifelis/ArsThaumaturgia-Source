package com.arsthaumaturgia.weapon.thrown;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.fundamentum.thrown.ThrownFlight;
import com.fundamentum.thrown.ThrownStats;
import com.fundamentum.thrown.ThrownWeapon;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.HashSet;
import java.util.Set;

/**
 * A thrown Weaver's Shuttle. It sticks where it lands, and its spell goes off once per throw: on the first creature it
 * strikes, or else on the block it sticks in. When the thrower uses an empty hand it flies home and cuts every creature
 * on the way.
 */
public class WeaversShuttle extends ThrownWeapon {
    /** On its way home. Only the server runs the flight, so the client is told. */
    private static final EntityDataAccessor<Boolean> HOMING = SynchedEntityData.defineId(WeaversShuttle.class, EntityDataSerializers.BOOLEAN);

    private boolean spellSpent;
    /** Creatures that stopped it on this leg of the flight. */
    private final Set<Integer> parried = new HashSet<>();

    public WeaversShuttle(EntityType<? extends WeaversShuttle> type, Level level) {
        super(type, level);
        // The thread to the thrower shows even when the shuttle itself is out of view.
        noCulling = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HOMING, false);
    }

    @Override
    public boolean returning() {
        return level().isClientSide() ? entityData.get(HOMING) : super.returning();
    }

    /** Turns every shuttle this player has out nearby home. The main hand has to be empty to catch it. */
    public static void call(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !player.getMainHandItem().isEmpty()) return;
        for (WeaversShuttle shuttle : player.level().getEntitiesOfClass(WeaversShuttle.class, player.getBoundingBox().inflate(LEASH),
                shuttle -> shuttle.answers(player) && shuttle.distanceToSqr(player) < LEASH * LEASH)) {
            shuttle.recall();
        }
    }

    /** True while it is out and a call from this player would turn it home. */
    boolean answers(Player player) {
        return isAlive() && !returning() && getOwner() == player;
    }

    /** Turns it home from wherever it is, also out of a block. */
    private void recall() {
        ThrownStats s = stats();
        double speed = PieceData.number("shuttle.recall_speed");
        var home = new ThrownStats.Returns(1, speed, speed / 8, true, 0);
        var stats = new ThrownStats(s.throwSpeed(), 0, s.pierce(), s.damage(), s.damageMultiplier(), s.sticksInTarget(), false, false,
                s.maxTicks(), home);
        // A flight keeps its stats for good, so a new one is loaded in its place. It starts as one that has flown its
        // whole range: turning home by itself also clears the list of creatures already hit.
        CompoundTag tag = new CompoundTag();
        addAdditionalSaveData(tag);
        tag.putString("stats", stats.toJson().toString());
        tag.putString("flight", ThrownFlight.Phase.OUTBOUND.name());
        tag.putDouble("travelled", home.range());
        tag.putInt("age", 0);
        tag.putInt("home_ticks", 0);
        readAdditionalSaveData(tag);
    }

    /** On the way home a tick can cross more than one creature, and the game's own check stops at the nearest. */
    @Override
    protected void flightTick(ServerLevel level) {
        super.flightTick(level);
        entityData.set(HOMING, returning());
        if (!returning()) return;
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());
        for (Entity e : level.getEntities(this, getBoundingBox().expandTowards(getDeltaMovement()).inflate(1), this::canHitEntity)) {
            var box = e.getBoundingBox().inflate(0.3);
            if (!box.contains(from) && box.clip(from, to).isEmpty()) continue;
            var hit = new EntityHitResult(e);
            // As in the game's own check, a shield or a ward may stop it here.
            if (EventHooks.onProjectileImpact(this, hit)) {
                parried.add(e.getId());
                return;
            }
            onHitEntity(hit);
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return !parried.contains(target.getId()) && super.canHitEntity(target);
    }

    @Override
    protected void onTurnHome(ServerLevel level) {
        super.onTurnHome(level);
        parried.clear();
    }

    @Override
    protected float strikeDamage(ServerLevel level, Entity target, float damage) {
        return returning() ? damage * (float) PieceData.number("shuttle.recall_damage") : damage;
    }

    @Override
    protected void onStrike(ServerLevel level, Entity target, boolean hurt) {
        if (hurt && !returning() && !spellSpent && target instanceof LivingEntity living && getOwner() instanceof ServerPlayer player) {
            spellSpent = WeaponSpells.struck(player, getItem(), living);
        }
    }

    @Override
    protected void onStick(ServerLevel level, BlockHitResult result) {
        super.onStick(level, result);
        if (!spellSpent && getOwner() instanceof ServerPlayer player) spellSpent = WeaponSpells.cast(player, getItem(), result);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("spell_spent", spellSpent);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        spellSpent = tag.getBoolean("spell_spent");
    }
}
