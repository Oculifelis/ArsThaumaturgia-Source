package com.arsthaumaturgia.summon.scholar;

import com.arsthaumaturgia.summon.ATSummon;
import com.arsthaumaturgia.summon.SummonGlyph;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.api.spell.SpellTier;
import net.minecraft.world.level.Level;

public class EffectSummonScholar extends SummonGlyph {
    public static final EffectSummonScholar INSTANCE = new EffectSummonScholar();

    private EffectSummonScholar() {
        super("glyph_summon_scholar", "Summon Page Scholar", 1200, 1200);
    }

    @Override
    protected ATSummon create(Level level, SpellStats stats) {
        return new PageScholar(PageScholarContent.SUMMONED_SCHOLAR.get(), level);
    }

    @Override
    public int getDefaultManaCost() {
        return 300;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.THREE;
    }

    @Override
    public String getBookDescription() {
        return "Calls a Page Scholar that repeats each damaging spell of its caster at 40 percent strength.";
    }
}
