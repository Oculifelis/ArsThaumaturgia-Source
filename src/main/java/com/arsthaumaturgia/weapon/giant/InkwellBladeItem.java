package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.golem.BossWeaponItem;
import com.arsthaumaturgia.weapon.golem.SwingClock;
import com.arsthaumaturgia.weapon.golem.WeaponBurst;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * The Inkwell Blade. Each swing splashes an {@link InkwellBladePool} on the ground, under the creature it hit or in front of
 * the player. Using it on one of your pools sinks you into it and brings you up in another, the one you look toward most.
 * The held spell goes off on whatever stands around that pool.
 */
public class InkwellBladeItem extends BossWeaponItem {
    private static final int SINK_COOLDOWN = 20;
    private static final double AHEAD = 2.5;
    private static final double DROP = 4.0;
    /** A splash this close to a pool tops that pool up. */
    private static final double SAME_POOL = 1.5;

    public InkwellBladeItem(Properties properties) {
        super(properties);
    }

    @Override
    protected void swung(ServerPlayer player, ItemStack stack, @Nullable LivingEntity struck) {
        Vec3 over = struck != null ? struck.position().add(0, 0.5, 0)
                : player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(AHEAD)).add(0, 1, 0);
        var ground = player.level().clip(new ClipContext(over, over.subtract(0, DROP, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (ground.getType() == HitResult.Type.MISS || ground.isInside()) return;
        Vec3 at = ground.getLocation();
        int ticks = PieceData.whole("inkwell_blade.pool_ticks");
        for (InkwellBladePool pool : InkEntity.of(player, InkwellBladePool.class)) {
            if (pool.position().distanceTo(at) <= SAME_POOL) {
                pool.lastFor(ticks);
                return;
            }
        }
        var pool = GiantWeaponContent.POOL.get().create(player.serverLevel());
        if (pool != null) pool.place(player, stack, at, ticks, PieceData.whole("inkwell_blade.pools"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        List<InkwellBladePool> pools = InkEntity.of(player, InkwellBladePool.class);
        InkwellBladePool from = pools.stream().filter(p -> p.under(player)).min(Comparator.comparingDouble(p -> p.distanceToSqr(player))).orElse(null);
        InkwellBladePool to = from == null || player.isPassenger() ? null : wayOut(player, pools, from);
        if (to == null || player instanceof ServerPlayer server && !sink(server, stack, from, to)) return InteractionResultHolder.pass(stack);
        return InteractionResultHolder.consume(stack);
    }

    /** The pool the player looks toward most, of those near enough with room to stand in. */
    @Nullable
    private static InkwellBladePool wayOut(Player player, List<InkwellBladePool> pools, InkwellBladePool from) {
        double range = PieceData.number("inkwell_blade.travel_range");
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        return pools.stream().filter(p -> p != from && p.distanceToSqr(player) <= range * range && fits(player, p.position()))
                .max(Comparator.comparingDouble(p -> p.position().subtract(eye).normalize().dot(look))).orElse(null);
    }

    private static boolean sink(ServerPlayer player, ItemStack stack, InkwellBladePool from, InkwellBladePool to) {
        // Asks first, so whatever stops teleporting stops this too.
        var move = EventHooks.onEnderTeleport(player, to.getX(), to.getY(), to.getZ());
        if (move.isCanceled()) return false;

        ServerLevel level = player.serverLevel();
        splash(level, from.position());
        SwingClock.mark(player);
        player.teleportTo(move.getTargetX(), move.getTargetY(), move.getTargetZ());
        player.resetFallDistance();
        splash(level, to.position());
        double around = PieceData.number("inkwell_blade.pool_radius") + 1;
        WeaponBurst.cast(player, stack, WeaponBurst.foes(player, to.getBoundingBox().inflate(around, 1.5, around)));
        player.getCooldowns().addCooldown(stack.getItem(), SINK_COOLDOWN);
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        return true;
    }

    private static boolean fits(Player player, Vec3 at) {
        return player.level().getWorldBorder().isWithinBounds(at) && player.level().isLoaded(BlockPos.containing(at))
                && player.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(at));
    }

    private static void splash(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.2, at.z, 20, 0.4, 0.2, 0.4, 0.05);
        level.playSound(null, BlockPos.containing(at), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.6F, 0.7F);
    }
}
