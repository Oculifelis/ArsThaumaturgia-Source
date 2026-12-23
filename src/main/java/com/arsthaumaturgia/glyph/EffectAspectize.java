package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanTarget;
import com.leclowndu93150.thaumaturge.api.research.scan.ScannedBlock;
import com.leclowndu93150.thaumaturge.api.research.scan.ScannedEntity;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Tier 1 Effect: remotely scans hit blocks or entities as a Thaumometer.
 * Augmenting with AOE scans surrounding blocks and creatures in one cast.
 */
public class EffectAspectize extends AbstractEffect {
    public static final EffectAspectize INSTANCE = new EffectAspectize();

    private EffectAspectize() {
        super(ArsThaumaturgia.id("glyph_aspectize"), "Aspectize");
    }

    @Override
    public void onResolveBlock(BlockHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl) || !(shooter instanceof Player player)) return;
        BlockPos center = hit.getBlockPos();
        int aoe = (int) Math.min(3, Math.round(stats.getAoeMultiplier()));

        if (aoe <= 0) {
            ScanningManager.scan(player, new ScannedBlock(center));
            ATFx.spawnAuraRing(sl, center, ATFx.AURA_TEAL, 8, 0.7, 0.6);
        } else {
            scanArea(sl, player, center, aoe, null);
        }
    }

    @Override
    public void onResolveEntity(EntityHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl) || !(shooter instanceof Player player)) return;
        int aoe = (int) Math.min(3, Math.round(stats.getAoeMultiplier()));
        if (aoe > 0) {
            scanArea(sl, player, hit.getEntity().blockPosition(), aoe, hit.getEntity());
            return;
        }
        ScanningManager.scan(player, new ScannedEntity(hit.getEntity()));
        if (hit.getEntity() instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false));
        }
        ATFx.spawnAuraRing(sl, hit.getEntity().blockPosition(), ATFx.AURA_TEAL, 8, 0.75, 1.0);
    }

    private static void scanArea(ServerLevel level, Player player, BlockPos center, int aoe,
                                 @javax.annotation.Nullable net.minecraft.world.entity.Entity hit) {
        List<ScanTarget> targets = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-aoe, -aoe, -aoe), center.offset(aoe, aoe, aoe))) {
            if (level.isLoaded(p) && !level.isEmptyBlock(p)) targets.add(new ScannedBlock(p.immutable()));
        }
        var nearby = level.getEntitiesOfClass(LivingEntity.class, new AABB(center).inflate(aoe + 1.0),
                entity -> entity != player && entity.isAlive());
        if (hit != null && hit != player && !nearby.contains(hit)) targets.add(new ScannedEntity(hit));
        for (LivingEntity entity : nearby) targets.add(new ScannedEntity(entity));
        // Read the effects that were present before the spell applied its own marker.
        ScanningManager.scanSilently(player, targets);
        for (LivingEntity entity : nearby) {
            entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false));
        }
        ATFx.spawnAuraRing(level, center, ATFx.AURA_TEAL, 14, aoe + 0.8, 0.6);
    }

    @Override
    public int getDefaultManaCost() {
        return 20;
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
        return setOf(SpellSchools.ABJURATION, SpellSchools.MANIPULATION);
    }

    @Override
    public void addAugmentDescriptions(java.util.Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentAOE.INSTANCE, "Scans surrounding blocks and creatures in a wider area.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to lower Mana cost.");
    }

    @Override
    public String getBookDescription() {
        return "Scans blocks and creatures at range like a Thaumometer, revealing aspects and granting research knowledge. AOE widens the sweep.";
    }
}
