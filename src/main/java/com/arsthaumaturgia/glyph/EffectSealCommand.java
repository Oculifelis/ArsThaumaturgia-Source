package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.Set;

/**
 * Tier 1 Effect: directs nearby Thaumaturge Golems to rally at a hit block or engage a hit hostile mob.
 */
public class EffectSealCommand extends AbstractEffect {
    public static final EffectSealCommand INSTANCE = new EffectSealCommand();

    private EffectSealCommand() {
        super(ArsThaumaturgia.id("glyph_seal_command"), "Seal Command");
    }

    @Override
    public void onResolveEntity(EntityHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        double range = 14.0 + stats.getAoeMultiplier() * 6.0;
        List<Mob> mobs = sl.getEntitiesOfClass(Mob.class, new AABB(target.blockPosition()).inflate(range), m -> m instanceof IGolemAPI);
        for (Mob golem : mobs) {
            if (target != shooter && target != golem) {
                golem.setTarget(target);
                ATFx.spawnArcBeam(sl, golem.blockPosition(), target.blockPosition(), ATFx.BRASS_GOLD, 8);
            }
        }
    }

    @Override
    public void onResolveBlock(BlockHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl)) return;
        BlockPos dest = hit.getBlockPos().relative(hit.getDirection());
        double range = 14.0 + stats.getAoeMultiplier() * 6.0;
        List<Mob> mobs = sl.getEntitiesOfClass(Mob.class, new AABB(dest).inflate(range), m -> m instanceof IGolemAPI);
        for (Mob golem : mobs) {
            golem.getNavigation().moveTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, 1.15);
            ATFx.spawnArcBeam(sl, golem.blockPosition(), dest, ATFx.BRASS_GOLD, 8);
        }
    }

    @Override
    public int getDefaultManaCost() {
        return 25;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.ONE;
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAOE.INSTANCE, AugmentVisTapped.INSTANCE);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.MANIPULATION);
    }

    @Override
    public void addAugmentDescriptions(java.util.Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentAOE.INSTANCE, "Extends the radius in which nearby golems respond.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to halve Mana cost.");
    }

    @Override
    public String getBookDescription() {
        return "Directs nearby Thaumaturge Golems to rally at a targeted block or engage a marked foe.";
    }
}
