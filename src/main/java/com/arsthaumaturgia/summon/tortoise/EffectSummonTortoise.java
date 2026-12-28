package com.arsthaumaturgia.summon.tortoise;

import com.arsthaumaturgia.summon.ATSummon;
import com.arsthaumaturgia.summon.SummonGlyph;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.api.spell.SpellTier;
import net.minecraft.world.level.Level;

public class EffectSummonTortoise extends SummonGlyph {
    public static final EffectSummonTortoise INSTANCE = new EffectSummonTortoise();

    private EffectSummonTortoise() {
        super("glyph_summon_tortoise", "Summon Archwood Tortoise", 1200, 1200);
    }

    @Override
    protected ATSummon create(Level level, SpellStats stats) {
        return new Tortoise(TortoiseContent.SUMMONED_TORTOISE.get(), level);
    }

    @Override
    public int getDefaultManaCost() {
        return 200;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.THREE;
    }

    @Override
    public String getBookDescription() {
        return "Calls an Archwood Tortoise that shields those around it for 60 seconds.";
    }
}
