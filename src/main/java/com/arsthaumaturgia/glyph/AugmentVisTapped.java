package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nonnull;
import java.util.Set;

/**
 * Tier 2 Augment: halves the preceding effect's Ars Mana cost (applied in SpellCostCalcEvent)
 * and boosts spell power (+0.5 amp) by drawing local chunk Vis. Below 10% chunk Aura leaks minor Flux.
 */
public class AugmentVisTapped extends AbstractAugment {
    public static final AugmentVisTapped INSTANCE = new AugmentVisTapped();

    private AugmentVisTapped() {
        super(ArsThaumaturgia.id("glyph_vis_tapped"), "Vis-Tapped");
    }

    @Override
    public int getDefaultManaCost() {
        return 0;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.TWO;
    }

    @Override
    public SpellStats.Builder applyModifiers(SpellStats.Builder builder, AbstractSpellPart spellPart, HitResult rayTraceResult, Level world, LivingEntity shooter, SpellContext spellContext) {
        if (world instanceof ServerLevel sl && shooter != null) {
            float vis = AuraHelper.getVis(sl, shooter.blockPosition());
            int base = Math.max(1, AuraHelper.getAuraBase(sl, shooter.blockPosition()));
            float drained = AuraHelper.drainVis(sl, shooter.blockPosition(), 1.5f, false);
            if (drained > 0.25f) {
                builder.addAmplification(0.5);
                ATFx.spawnAuraRing(sl, shooter.blockPosition(), ATFx.AURA_TEAL, 6, 0.7, 0.9);
            }
            if (vis / (float) base < 0.10f) {
                AuraHelper.addFlux(sl, shooter.blockPosition(), 0.75f);
            }
        }
        return builder;
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.ELEMENTAL);
    }

    @Override
    public String getBookDescription() {
        return "Halves the Mana cost of the paired effect and adds spell power by tapping local chunk Vis. Overdrawing below 10% Aura leaks Flux.";
    }
}
