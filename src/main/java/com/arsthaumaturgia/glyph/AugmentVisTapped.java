package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.spell.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nonnull;
import java.util.Set;

/**
 * Tier 2 Augment: lowers the preceding effect's Ars Mana cost (applied in SpellCostCalcEvent)
 * and boosts spell power (+0.5 amp) by drawing local chunk Vis, once for each cast. Below 10% chunk Aura the drawn Vis
 * leaks minor Flux.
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
            CastTap tap = CastTap.of(spellContext);
            float share = tap.draw(sl, shooter.blockPosition(), spellContext.getSpell());
            if (share > 1 / 6f && tap.boost(builder)) builder.addAmplification(0.5);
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
        return "Draws up to 1.5 local Vis to cover up to half the paired effect’s Mana cost and adds a little spell power. Drawing Vis below 10% Aura leaks Flux.";
    }
}
