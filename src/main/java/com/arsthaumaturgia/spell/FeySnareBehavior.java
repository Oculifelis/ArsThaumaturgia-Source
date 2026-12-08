package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Thaumaturge Focus Effect: roots hit foes in glowing Archwood vines and restores Ars Mana to the caster.
 */
public final class FeySnareBehavior extends AbstractEffectBehavior {
    public static final FeySnareBehavior INSTANCE = new FeySnareBehavior();
    public static final MapCodec<FeySnareBehavior> CODEC = MapCodec.unit(INSTANCE);

    private FeySnareBehavior() {}

    @Override
    public SpellBehaviorType<?> type() {
        return ATRegistry.BEHAVIOR_FEY_SNARE.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        if (target.entity().isPresent() && target.entity().get() instanceof LivingEntity living && living != ctx.caster()) {
            int duration = Math.max(40, Math.round(70 * power));
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 4, false, true));
            living.setDeltaMovement(0, Math.min(0, living.getDeltaMovement().y), 0);

            IManaCap mana = CapabilityRegistry.getMana(ctx.caster());
            if (mana != null) {
                mana.addMana(20.0 * power);
            }
            ATFx.spawnAuraRing(ctx.level(), living.blockPosition(), ATFx.AURA_TEAL, 8, 0.75, 0.8);
        }
    }
}
