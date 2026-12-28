package com.arsthaumaturgia.weapon;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.fundamentum.whip.WhipDefinition;
import com.fundamentum.whip.WhipHit;
import com.fundamentum.whip.WhipHooks;
import com.fundamentum.whip.Whips;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

/**
 * The two 0.4.0 weapons on Fundamentum's weapon types. The Archwood Spell Whip is a cord whip whose cracking tip casts
 * the Ars spell written on it at the Scribe's Table (see {@link WeaponSpells}). The Sourcewood Lance is a spear
 * item ({@link SourcewoodLanceItem}).
 */
public final class ATWeapons {
    public static void init() {
        Whips.register(ArsThaumaturgia.id("spell_whip"), spellWhip());
    }

    static WhipDefinition spellWhip() {
        return WhipDefinition.builder(ArsThaumaturgia.id("spell_whip"))
                .tuning(t -> t.length(5.0).damage(6.0))
                .coiled().homing(20).shockwave(0xC0B07CE8)
                .texture(ArsThaumaturgia.id("textures/entity/whip/spell_whip.png")).width(0.12F, 0.04F)
                .summonTag(new WhipDefinition.SummonTag(240, 2, 1.0, 0.05))
                .sounds(SoundEvents.PLAYER_ATTACK_SWEEP, SoundEvents.AMETHYST_BLOCK_CHIME)
                .crackParticle(ParticleTypes.WITCH)
                .hooks(new WhipHooks() {
                    @Override
                    public void landed(WhipHit hit, boolean hurt) {
                        LivingEntity target = hit.living();
                        if (hurt && hit.crit && target != null) {
                            WeaponSpells.struck(hit.player, hit.stack, target);
                        }
                    }
                })
                .build();
    }

    static ResourceLocation id(String path) {
        return ArsThaumaturgia.id(path);
    }

    private ATWeapons() {}
}
