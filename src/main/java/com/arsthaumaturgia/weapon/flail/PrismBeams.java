package com.arsthaumaturgia.weapon.flail;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.piece.PieceData;
import com.fundamentum.flail.FlailSpec;
import com.hollingsworth.arsnouveau.client.particle.GlowParticleData;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A hit at full speed splits like light in a prism: beams fan out behind the target and each strikes the first creature in its way. */
public final class PrismBeams {
    private static final ParticleColor[] COLORS = {ATFx.AURA_TEAL, ATFx.BRASS_GOLD, ATFx.FLUX_MAGENTA};
    private static final double WIDTH = 0.3;
    private static final Map<ServerPlayer, Long> LAST = new WeakHashMap<>();

    private PrismBeams() {}

    /** Whether a head this fast splits. The speed is always the server's. */
    public static boolean fast(FlailSpec spec, double speed) {
        return speed >= spec.fullSpeed() * PieceData.number("prism_flail.beam_speed");
    }

    /** As {@link #fire}, unless the last split was too short a time ago. */
    static void split(ServerPlayer player, LivingEntity struck, Vec3 from, float dealt) {
        long now = player.serverLevel().getGameTime();
        Long last = LAST.get(player);
        if (last != null && now >= last && now - last < PieceData.whole("prism_flail.beam_cooldown")) return;
        LAST.put(player, now);
        fire(player, struck, from, dealt);
    }

    /** Sends the beams out from {@code from} along the player's look. Returns how many creatures they struck. */
    public static int fire(ServerPlayer player, LivingEntity struck, Vec3 from, float dealt) {
        ServerLevel level = player.serverLevel();
        int beams = PieceData.whole("prism_flail.beams");
        double range = PieceData.number("prism_flail.beam_range");
        float damage = dealt * (float) PieceData.number("prism_flail.beam_damage");
        Set<LivingEntity> done = new HashSet<>();
        for (int i = 0; i < beams; i++) {
            double turn = Math.toRadians(PieceData.number("prism_flail.beam_spread")) * (i - (beams - 1) / 2.0);
            Vec3 dir = player.getLookAngle().yRot((float) turn);
            Vec3 to = level.clip(new ClipContext(from, from.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
            LivingEntity hit = null;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1), e -> e != struck && !done.contains(e) && mayStrike(player, e))) {
                AABB box = e.getBoundingBox().inflate(WIDTH);
                Vec3 at = box.contains(from) ? from : box.clip(from, to).orElse(null);
                if (at == null) continue;
                hit = e;
                to = at;
            }
            if (hit != null) {
                done.add(hit);
                hit.hurt(level.damageSources().indirectMagic(player, player), damage);
            }
            draw(level, from, to, COLORS[i % COLORS.length]);
        }
        return done.size();
    }

    static boolean mayStrike(ServerPlayer player, LivingEntity e) {
        if (e == player || !e.isAlive() || !e.isAttackable() || e instanceof ArmorStand || e.isSpectator()) return false;
        if (player.isAlliedTo(e) || e.isAlliedTo(player) || player.isPassengerOfSameVehicle(e)) return false;
        if (e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) return false;
        return !(e instanceof Player other) || player.canHarmPlayer(other);
    }

    private static void draw(ServerLevel level, Vec3 from, Vec3 to, ParticleColor color) {
        if (!ATFx.enabled()) return;
        ParticleOptions glow = GlowParticleData.createData(color, 0.2F, 0.9F, 12);
        int steps = Math.max(2, (int) (from.distanceTo(to) * 4));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.lerp(to, (double) i / steps);
            level.sendParticles(glow, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }
}
