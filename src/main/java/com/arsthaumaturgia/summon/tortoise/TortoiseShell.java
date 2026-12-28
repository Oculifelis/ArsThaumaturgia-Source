package com.arsthaumaturgia.summon.tortoise;

import com.arsthaumaturgia.piece.PieceData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Cuts the damage of those beside a Tortoise. A second Tortoise adds nothing. */
final class TortoiseShell {
    private TortoiseShell() {}

    static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity hurt = event.getEntity();
        DamageSource source = event.getSource();
        if (!(hurt.level() instanceof ServerLevel level) || event.getAmount() <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypeTags.BYPASSES_EFFECTS)) return;
        double radius = PieceData.number("tortoise.shell_radius");
        for (Tortoise tortoise : level.getEntitiesOfClass(Tortoise.class, hurt.getBoundingBox().inflate(radius + 1), Tortoise::isAlive)) {
            if (!tortoise.shelters(hurt) || !tortoise.inReach(hurt, radius) || fromCaster(tortoise, source.getEntity())) continue;
            event.setAmount((float) (event.getAmount() * (1 - PieceData.number("tortoise.shell_cut"))));
            return;
        }
    }

    /** It never shields anyone from its own caster. */
    private static boolean fromCaster(Tortoise tortoise, Entity attacker) {
        return attacker != null && attacker.getUUID().equals(tortoise.getOwnerUUID());
    }
}
