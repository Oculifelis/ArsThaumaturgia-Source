package com.arsthaumaturgia.summon;

import com.hollingsworth.arsnouveau.api.event.FamiliarSummonEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Finds room for a big summon, so it does not appear on top of its caster and fill the view. */
public final class SummonPlace {
    /** Free blocks from the middle of the caster to the side of the summon. */
    private static final double GAP = 2.5;
    /** Turns from where the caster looks. The first ones are at the edge of the view. */
    private static final int[] TURNS = {-45, 45, -65, 65, -90, 90, -120, 120, 180};
    private static final double[] RISES = {0, 1, -1, 2, -2};

    private SummonPlace() {}

    /** {@code at} when that is clear of the caster, or else a free spot beside them. With no room anywhere it stays {@code at}. */
    public static Vec3 clear(LivingEntity caster, Entity summon, Vec3 at) {
        double away = GAP + summon.getBbWidth() / 2;
        if (at.distanceToSqr(caster.position()) >= away * away) return at;
        for (int turn : TURNS) {
            float yaw = (caster.getYRot() + turn) * Mth.DEG_TO_RAD;
            Vec3 beside = caster.position().add(-Mth.sin(yaw) * (away + 0.3), 0, Mth.cos(yaw) * (away + 0.3));
            for (double rise : RISES) {
                Vec3 spot = beside.add(0, rise, 0);
                if (fits(caster, summon, spot)) return spot;
            }
        }
        return at;
    }

    /** Free of blocks, on the ground, and not behind a wall. */
    private static boolean fits(LivingEntity caster, Entity summon, Vec3 spot) {
        var level = caster.level();
        AABB box = summon.getDimensions(summon.getPose()).makeBoundingBox(spot);
        if (!level.noCollision(summon, box.deflate(1.0E-4)) || level.noCollision(summon, box.move(0, -0.6, 0))) return false;
        return level.clip(new ClipContext(caster.getEyePosition(), box.getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster))
                .getType() == HitResult.Type.MISS;
    }

    /** Ars Nouveau calls every familiar right where its owner stands, which puts a big one around their head. */
    public static void familiar(FamiliarSummonEvent event, Class<? extends Entity> type) {
        Entity familiar = event.getEntity();
        if (type.isInstance(familiar) && event.owner instanceof Player owner) familiar.setPos(clear(owner, familiar, familiar.position()));
    }
}
