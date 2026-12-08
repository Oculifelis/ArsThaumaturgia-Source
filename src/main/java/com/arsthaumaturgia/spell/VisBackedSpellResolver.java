package com.arsthaumaturgia.spell;

import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ars Nouveau SpellResolver whose mana cost has already been paid as Thaumaturge Vis.
 * Preserves Vis-backed execution across chained child contexts (Delay, Linger, Burst, Orbit, Wall).
 */
public class VisBackedSpellResolver extends SpellResolver {
    public VisBackedSpellResolver(SpellContext spellContext) {
        super(spellContext);
    }

    @Override
    protected boolean enoughMana(LivingEntity entity) {
        return true;
    }

    @Override
    public void expendMana() {
        // Vis was already paid through Thaumaturge's wand/aura cast pipeline.
    }

    @Override
    public SpellResolver getNewResolver(SpellContext context) {
        return new VisBackedSpellResolver(context).withSilent(this.silent);
    }
}
