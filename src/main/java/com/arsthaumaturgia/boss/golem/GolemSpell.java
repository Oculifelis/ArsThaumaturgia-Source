package com.arsthaumaturgia.boss.golem;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;

/** The four spells the golem can draw, one for each crystal. */
public enum GolemSpell {
    FIRE(0xFF5A1E, ParticleTypes.FLAME),
    WATER(0x2E7DFF, ParticleTypes.SPLASH),
    EARTH(0x4FA83D, ParticleTypes.CRIT),
    AIR(0xF4E36B, ParticleTypes.CLOUD);

    public final int color;
    final SimpleParticleType particle;

    GolemSpell(int color, SimpleParticleType particle) {
        this.color = color;
        this.particle = particle;
    }

    DustParticleOptions dust(float size) {
        return new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), size);
    }
}
