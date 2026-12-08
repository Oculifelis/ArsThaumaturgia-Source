package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.damagesource.TTDamageSources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

import javax.annotation.Nonnull;
import java.util.Set;

/**
 * Tier 2 Effect: deals Thaumaturge Eldritch/Flux damage (feeding Fundamentum's flux element & reactions),
 * consuming up to 3.0 local chunk Flux for heavy bonus damage.
 */
public class EffectFluxLance extends AbstractEffect {
    public static final EffectFluxLance INSTANCE = new EffectFluxLance();

    private EffectFluxLance() {
        super(ArsThaumaturgia.id("glyph_flux_lance"), "Flux Lance");
    }

    @Override
    public void onResolveEntity(EntityHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl)) return;
        float baseDamage = (float) (5.0 + stats.getAmpMultiplier() * 2.5 + stats.getDamageModifier());
        float drainedFlux = AuraHelper.drainFlux(sl, hit.getEntity().blockPosition(), 3.0f, false);
        float totalDamage = baseDamage + drainedFlux * 2.5f;

        hit.getEntity().hurt(TTDamageSources.eldritchSpell(sl, shooter), totalDamage);
        ATFx.spawnBurst(sl, hit.getEntity().blockPosition().above(), ATFx.FLUX_MAGENTA, ATFx.SOURCE_VIOLET, drainedFlux > 0.1f ? 14 : 7);
    }

    @Override
    public int getDefaultManaCost() {
        return 55;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.TWO;
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAmplify.INSTANCE, AugmentVisTapped.INSTANCE, AugmentWarped.INSTANCE);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.NECROMANCY, SpellSchools.ELEMENTAL);
    }

    @Override
    public void addAugmentDescriptions(java.util.Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentAmplify.INSTANCE, "Increases base Eldritch Flux damage.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to halve Mana cost and add damage.");
        map.put(AugmentWarped.INSTANCE, "Greatly boosts damage at the cost of Temporary Warp.");
    }

    @Override
    public String getBookDescription() {
        return "Strikes with Eldritch Flux damage that triggers Flux elemental reactions. Consumes up to 3.0 local chunk Flux for heavy bonus damage.";
    }
}
