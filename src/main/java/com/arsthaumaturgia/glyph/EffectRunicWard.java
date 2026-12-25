package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

import javax.annotation.Nonnull;
import java.util.Set;

/**
 * Tier 2 Effect: weaves a Thaumic Runic Ward around the target (scaled Absorption + golden arcane ring FX).
 */
public class EffectRunicWard extends AbstractEffect {
    public static final EffectRunicWard INSTANCE = new EffectRunicWard();

    private EffectRunicWard() {
        super(ArsThaumaturgia.id("glyph_runic_ward"), "Runic Ward");
    }

    @Override
    public void onResolveEntity(EntityHitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl)) return;
        if (!(hit.getEntity() instanceof LivingEntity target)) return;

        int amplifier = Math.max(0, (int) Math.round(stats.getAmpMultiplier()));
        int duration = 20 * (25 + (int) (stats.getDurationMultiplier() * 15));
        target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, duration, amplifier, false, true));
        ATFx.spawnAuraRing(sl, target.blockPosition(), ATFx.BRASS_GOLD, 10, 0.85, 1.0);
    }

    @Override
    public int getDefaultManaCost() {
        return 75;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.TWO;
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAmplify.INSTANCE, AugmentExtendTime.INSTANCE, AugmentVisTapped.INSTANCE);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.ABJURATION);
    }

    @Override
    public void addAugmentDescriptions(java.util.Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentAmplify.INSTANCE, "Increases the strength of the Runic Ward absorption.");
        map.put(AugmentExtendTime.INSTANCE, "Extends the duration of the Runic Ward.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to lower Mana cost and boost ward strength.");
    }

    @Override
    public String getBookDescription() {
        return "Surrounds the target with a temporary Runic Ward that absorbs incoming blows for 25 seconds. Extend Time adds 15 seconds.";
    }
}
