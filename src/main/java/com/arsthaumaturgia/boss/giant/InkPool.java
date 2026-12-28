package com.arsthaumaturgia.boss.giant;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/** This is ink the giant spilled. It slows like any effect cloud, but it lies flat on the floor instead of filling the air. */
public class InkPool extends AreaEffectCloud {
    static final DustParticleOptions INK = new DustParticleOptions(new Vector3f(0.13F, 0.1F, 0.25F), 1.2F);
    /** How long it takes to spread, and to dry up at the end. */
    static final int SPREAD = 10;

    private float full;
    private float shown;
    private float lastShown;

    public InkPool(EntityType<? extends InkPool> type, Level level) {
        super(type, level);
        setWaitTime(SPREAD);
    }

    @Override
    public void tick() {
        if (!level().isClientSide) {
            super.tick();
            if (tickCount >= getDuration()) setRadius(0);
            return;
        }
        baseTick();
        full = Math.max(full, getRadius());
        lastShown = shown;
        shown = Mth.approach(shown, getRadius(), full / SPREAD);
        if (shown > lastShown) {
            for (int i = 0; i < 3; i++) {
                double turn = random.nextDouble() * Math.PI * 2;
                double x = Math.cos(turn), z = Math.sin(turn);
                level().addParticle(INK, getX() + x * shown * 0.8, getY() + 0.15, getZ() + z * shown * 0.8, x * 0.1, 0.1, z * 0.1);
            }
        }
    }

    float full() {
        return full;
    }

    /** This is how far the ink has spread, from 0 to 1. */
    float spread(float partialTick) {
        return full <= 0 ? 0 : Mth.lerp(partialTick, lastShown, shown) / full;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(full, 2, full);
    }
}
