package com.arsthaumaturgia.glyph;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Registers all 8 Ars Thaumaturgia crossover glyphs with Ars Nouveau.
 */
public final class ATGlyphs {
    public static final ResourceLocation RESEARCH = ArsThaumaturgia.id("crossover_glyphs");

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
        return !ArsThaumaturgia.MODID.equals(glyphId.getNamespace())
                || ATResearchGate.hasCompletedResearch(player, RESEARCH);
    }

    public static boolean canLearn(Player player, ResourceLocation glyphId) {
        if (canScribe(player, glyphId)) return true;
        var glyph = GlyphRegistry.getSpellPart(glyphId);
        var playerData = CapabilityRegistry.getPlayerDataCap(player);
        return glyph == null || (playerData != null && playerData.knowsGlyph(glyph));
    }

    public static void showResearchRequired(Player player) {
        player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.glyph_research_required")
                .withStyle(ChatFormatting.RED), true);
    }
}
