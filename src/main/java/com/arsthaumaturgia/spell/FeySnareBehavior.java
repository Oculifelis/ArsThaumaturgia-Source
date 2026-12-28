package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.weapon.golem.WeaponBurst;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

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
        if (target.entity().isPresent() && target.entity().get() instanceof LivingEntity living && foe(ctx, living)) {
            int duration = Math.max(40, Math.round(70 * power));
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 4, false, true));
            living.setDeltaMovement(0, Math.min(0, living.getDeltaMovement().y), 0);
            living.hurtMarked = true;

            // A cast that hits many creatures gives its Mana back once.
            IManaCap mana = ctx.caster() == null ? null : CapabilityRegistry.getMana(ctx.caster());
            if (mana != null && SourceFocusCasts.firstRefund(ctx.level(), ctx.castId())) {
                mana.addMana(20.0 * power);
            }
            ATFx.spawnAuraRing(ctx.level(), living.blockPosition(), ATFx.AURA_TEAL, 8, 0.75, 0.8);
        }
    }

    /** Friends, own pets, armor stands and players who may not be fought are left alone. */
    private static boolean foe(CastContext ctx, LivingEntity target) {
        if (ctx.caster() instanceof ServerPlayer player) return WeaponBurst.foe(player, target);
        if (target == ctx.caster() || !target.isAlive() || target instanceof ArmorStand || ctx.isAlly(target)) return false;
        // The caster of a delayed part can be gone, and then nothing tells friends and forbidden fights apart.
        return ctx.caster() != null || !(target instanceof Player) && !(target instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
    }
}
