package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.data.ATProgression;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Registers all 8 Ars Thaumaturgia crossover glyphs with Ars Nouveau.
 */
public final class ATGlyphs {
    private ATGlyphs() {}

    public static void registerAll() {
        GlyphRegistry.registerSpell(EffectAspectize.INSTANCE);
        GlyphRegistry.registerSpell(EffectSealCommand.INSTANCE);
        GlyphRegistry.registerSpell(EffectEssentiaSiphon.INSTANCE);
        GlyphRegistry.registerSpell(EffectPurifyAura.INSTANCE);
        GlyphRegistry.registerSpell(EffectFluxLance.INSTANCE);
        GlyphRegistry.registerSpell(EffectRunicWard.INSTANCE);
        GlyphRegistry.registerSpell(AugmentVisTapped.INSTANCE);
        GlyphRegistry.registerSpell(AugmentWarped.INSTANCE);
        GlyphRegistry.registerSpell(EffectInfuseAspect.INSTANCE);
        GlyphRegistry.registerSpell(EffectSummonWisp.INSTANCE);
    }

    public static boolean canScribe(Player player, ResourceLocation glyphId) {
        return ATResearchGate.missingChapter(player, ATProgression.GLYPHS, glyphId).isEmpty();
    }

    public static boolean canLearn(Player player, ResourceLocation glyphId) {
        if (canScribe(player, glyphId)) return true;
        var glyph = GlyphRegistry.getSpellPart(glyphId);
        var playerData = CapabilityRegistry.getPlayerDataCap(player);
        return glyph == null || (playerData != null && playerData.knowsGlyph(glyph));
    }

    public static void showResearchRequired(Player player, ResourceLocation glyphId) {
        ATResearchGate.missingChapter(player, ATProgression.GLYPHS, glyphId)
                .ifPresent(chapter -> ATResearchGate.showRequired(player, chapter));
    }
}
