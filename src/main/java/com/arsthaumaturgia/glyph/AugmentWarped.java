package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nonnull;
import java.util.Set;

/**
 * Tier 3 Augment: grants heavy spell power (+1.25 amp, +3.0 damage modifier) at the cost of
 * inflicting Temporary Warp on the caster.
 */
public class AugmentWarped extends AbstractAugment {
    public static final AugmentWarped INSTANCE = new AugmentWarped();

    private AugmentWarped() {
        super(ArsThaumaturgia.id("glyph_warped"), "Warped");
    }

    @Override
    public int getDefaultManaCost() {
        return 35;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.THREE;
    }

    @Override
    public SpellStats.Builder applyModifiers(SpellStats.Builder builder, AbstractSpellPart spellPart, HitResult rayTraceResult, Level world, LivingEntity shooter, SpellContext spellContext) {
        builder.addAmplification(1.25);
        builder.addDamageModifier(3.0);
        if (shooter instanceof ServerPlayer sp && world instanceof ServerLevel sl) {
            WarpHelper.addWarp(sp, 2, WarpType.TEMPORARY);
            ATFx.spawnBurst(sl, sp.blockPosition().above(), ATFx.FLUX_MAGENTA, ATFx.SOURCE_VIOLET, 8);
        }
        return builder;
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.NECROMANCY);
    }

    @Override
    public String getBookDescription() {
        return "Greatly empowers the paired spell effect at the cost of inflicting Temporary Warp on the caster.";
    }
}
