package com.arsthaumaturgia.boss.giant;

import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.EntitySpellResolver;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.LivingCaster;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

/** The Ink Giant hears the spells players cast and throws a weaker copy back as a projectile. */
final class SpellCopy {
    private SpellCopy() {}

    static void onCast(SpellCastEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer || event.spell.isEmpty()) return;
        double range = InkGiantRules.get().copy().range();
        List<AbstractSpellPart> spell = null;
        for (InkGiant giant : player.serverLevel().getEntitiesOfClass(InkGiant.class, player.getBoundingBox().inflate(range))) {
            if (spell == null) spell = List.copyOf(event.spell.unsafeList());
            giant.hear(player, spell);
        }
    }

    /** The damage comes from the giant and not from a fake player, so it also works on servers with PvP off. */
    static void onDamage(SpellDamageEvent.Pre event) {
        if (!(event.caster instanceof InkGiant giant)) return;
        event.damage *= InkGiantRules.get().copy().damage();
        event.damageSource = giant.damageSources().indirectMagic(giant, giant);
    }

    /** Keeps the listed effects and the augments behind them. The result is empty when nothing is left to throw. */
    static List<AbstractSpellPart> of(List<AbstractSpellPart> spell, InkGiantRules.Copy rules) {
        List<AbstractSpellPart> copy = new ArrayList<>();
        int effects = 0;
        boolean keep = false;
        for (AbstractSpellPart part : spell) {
            if (!(part instanceof AbstractAugment)) {
                keep = part instanceof AbstractEffect && effects < rules.maxEffects() && rules.effects().contains(part.getRegistryName());
                if (keep) effects++;
            }
            if (keep) copy.add(part);
        }
        return copy;
    }

    static void cast(InkGiant giant, Vec3 from, ServerPlayer target, List<AbstractSpellPart> effects, InkGiantRules.Copy rules) {
        if (effects.isEmpty()) return;
        List<AbstractSpellPart> parts = new ArrayList<>(effects);
        parts.addFirst(MethodProjectile.INSTANCE);
        var context = new SpellContext(giant.level(), new Spell(parts), giant, LivingCaster.from(giant));
        var copy = new EntityProjectileSpell(giant.level(), new EntitySpellResolver(context));
        copy.setPos(from);
        Vec3 way = target.getBoundingBox().getCenter().subtract(from);
        copy.shoot(way.x, way.y, way.z, rules.speed(), 0);
        giant.level().addFreshEntity(copy);
    }
}
