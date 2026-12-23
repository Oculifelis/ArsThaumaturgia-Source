package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtract;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;
import java.util.Set;

/**
 * Tier 2 Effect: scrubs local chunk Flux; Extract precipitates a Vitium Vis Crystal from scrubbed Flux.
 */
public class EffectPurifyAura extends AbstractEffect {
    public static final EffectPurifyAura INSTANCE = new EffectPurifyAura();

    private EffectPurifyAura() {
        super(ArsThaumaturgia.id("glyph_purify_aura"), "Purify Aura");
    }

    @Override
    public void onResolve(HitResult hit, Level world, LivingEntity shooter, SpellStats stats, SpellContext ctx, SpellResolver resolver) {
        if (!(world instanceof ServerLevel sl)) return;
        Vec3 pos = safelyGetHitPos(hit);
        BlockPos bp = BlockPos.containing(pos);

        float amount = 2.5f + (float) (Math.max(0.0, stats.getAmpMultiplier()) * 1.5);
        float drained = AuraHelper.drainFlux(sl, bp, amount, false);
        if (drained > 0.0f) {
            ATFx.spawnAuraRing(sl, bp, ATFx.AURA_TEAL, 12, 1.2, 0.5);
            if (stats.hasBuff(AugmentExtract.INSTANCE) && drained >= 1.5f) {
                var reg = sl.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
                Holder<IAspect> vitium = reg.getHolderOrThrow(TTAspects.VITIUM);
                ItemStack crystal = EssentiaCrystalAccess.create(vitium, 1);
                Containers.dropItemStack(sl, pos.x, pos.y + 0.25, pos.z, crystal);
            }
        }
    }

    @Override
    public int getDefaultManaCost() {
        return 85;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.TWO;
    }

    @Nonnull
    @Override
    protected Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAmplify.INSTANCE, AugmentExtract.INSTANCE, AugmentVisTapped.INSTANCE);
    }

    @Nonnull
    @Override
    protected Set<SpellSchool> getSchools() {
        return setOf(SpellSchools.ABJURATION);
    }

    @Override
    public void addAugmentDescriptions(java.util.Map<AbstractAugment, String> map) {
        super.addAugmentDescriptions(map);
        map.put(AugmentAmplify.INSTANCE, "Increases the amount of Flux scrubbed per cast.");
        map.put(AugmentExtract.INSTANCE, "Yields a Vitium Vis Crystal when the spell removes at least 1.5 Flux.");
        map.put(AugmentVisTapped.INSTANCE, "Draws local chunk Vis to lower Mana cost and boost scrubbing.");
    }

    @Override
    public String getBookDescription() {
        return "Scrubs Flux from the local chunk Aura. Extract yields a Vitium Vis Crystal after removing at least 1.5 Flux in one cast.";
    }
}
