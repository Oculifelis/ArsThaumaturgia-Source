package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.block.IPrismaticBlock;
import com.hollingsworth.arsnouveau.common.block.VoidPrism;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Thaumaturge Focus Delivery: fires a prismatic beam that refracts through Ars Nouveau Spell Prisms
 * (up to 4 bounces) and terminates cleanly in Void Prisms.
 */
public final class PrismRayBehavior implements SpellBehavior {
    public static final PrismRayBehavior INSTANCE = new PrismRayBehavior();
    public static final MapCodec<PrismRayBehavior> CODEC = MapCodec.unit(INSTANCE);
    private static final double RANGE = 24.0;
    private static final int MAX_BOUNCES = 4;

    private PrismRayBehavior() {}

    @Override
    public SpellBehaviorType<?> type() {
        return ATRegistry.BEHAVIOR_PRISM_RAY.get();
    }

    @Override
    public void execute(CastContext ctx, List<SpellTarget> incoming) {
        // A delayed or echoed part can come due after its caster logged out or changed dimension.
        if (ctx.caster() == null) return;
        List<SpellTarget> delivered = new ArrayList<>();
        for (SpellTarget origin : incoming) {
            Vec3 dir = origin.direction().normalize();
            if (dir.lengthSqr() < 1.0E-4) {
                dir = ctx.caster().getLookAngle();
            }
            SpellTarget hit = trace(ctx.level(), ctx.caster(), origin.position(), dir, RANGE);
            if (hit != null) delivered.add(hit);
        }
        if (!delivered.isEmpty()) {
            ctx.proceed(delivered);
        }
    }

    /**
     * Traces one prismatic ray from {@code start}: Spell Prisms turn it (up to 4 times), a Void Prism ends it.
     * Returns the creature or block it stops on, or null when it hits nothing or is swallowed.
     */
    public static SpellTarget trace(ServerLevel level, Entity caster, Vec3 start, Vec3 dir, double range) {
        for (int bounce = 0; bounce <= MAX_BOUNCES; bounce++) {
            Vec3 end = start.add(dir.scale(range));
            BlockHitResult blockHit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            Vec3 clipEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : end;

            AABB box = new AABB(start, clipEnd).inflate(0.5);
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, caster, start, clipEnd, box,
                    e -> e != caster && e.isPickable() && e.isAlive());

            if (entityHit != null) {
                Entity hitEntity = entityHit.getEntity();
                ATFx.spawnArcBeam(level, BlockPos.containing(start), hitEntity.blockPosition(), ATFx.SOURCE_VIOLET, 10);
                return SpellTarget.entity(hitEntity, dir);
            }

            if (blockHit.getType() == HitResult.Type.BLOCK) {
                BlockPos hitPos = blockHit.getBlockPos();
                BlockState state = level.getBlockState(hitPos);
                ATFx.spawnArcBeam(level, BlockPos.containing(start), hitPos, ATFx.SOURCE_VIOLET, 10);

                if (state.getBlock() instanceof VoidPrism) {
                    ATFx.spawnBurst(level, hitPos, ATFx.FLUX_MAGENTA, ATFx.SOURCE_VIOLET, 8);
                    return null;
                }
                if (state.getBlock() instanceof IPrismaticBlock && state.hasProperty(BlockStateProperties.FACING)) {
                    Direction facing = state.getValue(BlockStateProperties.FACING);
                    dir = Vec3.atLowerCornerOf(facing.getNormal());
                    start = Vec3.atCenterOf(hitPos).add(dir.scale(0.6));
                    ATFx.spawnBurst(level, hitPos, ATFx.BRASS_GOLD, ATFx.SOURCE_VIOLET, 6);
                    continue;
                }
                return SpellTarget.of(blockHit, dir);
            }
            ATFx.spawnArcBeam(level, BlockPos.containing(start), BlockPos.containing(end), ATFx.SOURCE_VIOLET, 10);
            return null;
        }
        return null;
    }
}
