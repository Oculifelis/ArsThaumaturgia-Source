package com.arsthaumaturgia.fx;

import com.arsthaumaturgia.config.ATConfig;
import com.hollingsworth.arsnouveau.client.particle.GlowParticleData;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.entity.EntityFollowProjectile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Code-driven Arcane Brass / Source / Aura particle and stream FX helpers.
 */
public final class ATFx {
    public static final ParticleColor SOURCE_VIOLET = new ParticleColor(181, 107, 255);
    public static final ParticleColor BRASS_GOLD = new ParticleColor(235, 192, 86);
    public static final ParticleColor FLUX_MAGENTA = new ParticleColor(168, 38, 214);
    public static final ParticleColor AURA_TEAL = new ParticleColor(92, 224, 212);

    private ATFx() {}

    public static boolean enabled() {
        return !ATConfig.SERVER_SPEC.isLoaded() || ATConfig.ENABLE_AMBIENT_FX.get();
    }

    public static void spawnSourceStream(ServerLevel level, BlockPos from, BlockPos to, ParticleColor color) {
        if (!enabled()) return;
        EntityFollowProjectile.spawn(level, from, to, color.getRedInt(), color.getGreenInt(), color.getBlueInt());
    }

    public static void spawnAuraRing(ServerLevel level, BlockPos pos, ParticleColor color, int count, double radius, double yOffset) {
        if (!enabled()) return;
        ParticleOptions data = GlowParticleData.createData(color, 0.25f, 0.85f, 24);
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + yOffset;
        double cz = pos.getZ() + 0.5;
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count + (level.getGameTime() * 0.08);
            double px = cx + Math.cos(angle) * radius;
            double pz = cz + Math.sin(angle) * radius;
            level.sendParticles(data, px, cy, pz, 1, 0.02, 0.04, 0.02, 0.01);
        }
    }

    public static void spawnEssentiaBubbles(ServerLevel level, BlockPos pos, int rgb, int count) {
        if (!enabled()) return;
        ParticleColor color = ParticleColor.fromInt(rgb);
        ParticleOptions data = GlowParticleData.createData(color, 0.28f, 0.9f, 28);
        RandomSource rand = level.getRandom();
        for (int i = 0; i < count; i++) {
            double px = pos.getX() + 0.25 + rand.nextDouble() * 0.5;
            double py = pos.getY() + 0.85 + rand.nextDouble() * 0.35;
            double pz = pos.getZ() + 0.25 + rand.nextDouble() * 0.5;
            level.sendParticles(data, px, py, pz, 1, 0.0, 0.06, 0.0, 0.02);
        }
    }

    public static void spawnBurst(ServerLevel level, BlockPos pos, ParticleColor primary, ParticleColor secondary, int count) {
        if (!enabled()) return;
        ParticleOptions p1 = GlowParticleData.createData(primary, 0.32f, 0.95f, 30);
        ParticleOptions p2 = GlowParticleData.createData(secondary, 0.24f, 0.85f, 26);
        Vec3 c = Vec3.atCenterOf(pos).add(0, 0.35, 0);
        level.sendParticles(p1, c.x, c.y, c.z, count, 0.35, 0.35, 0.35, 0.06);
        level.sendParticles(p2, c.x, c.y, c.z, Math.max(4, count / 2), 0.25, 0.25, 0.25, 0.04);
    }

    public static void spawnArcBeam(ServerLevel level, BlockPos from, BlockPos to, ParticleColor color, int steps) {
        if (!enabled()) return;
        ParticleOptions data = GlowParticleData.createData(color, 0.22f, 0.9f, 18);
        Vec3 start = Vec3.atCenterOf(from).add(0, 0.35, 0);
        Vec3 end = Vec3.atCenterOf(to).add(0, 0.35, 0);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double arcY = Math.sin(t * Math.PI) * 0.65;
            double x = start.x + (end.x - start.x) * t;
            double y = start.y + (end.y - start.y) * t + arcY;
            double z = start.z + (end.z - start.z) * t;
            level.sendParticles(data, x, y, z, 1, 0.01, 0.01, 0.01, 0.005);
        }
    }
}
