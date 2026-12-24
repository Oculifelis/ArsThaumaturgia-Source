package com.arsthaumaturgia;

import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.glyph.ATGlyphs;
import com.arsthaumaturgia.glyph.EffectAspectize;
import com.arsthaumaturgia.glyph.EffectFluxLance;
import com.hollingsworth.arsnouveau.common.block.ScribesBlock;
import com.hollingsworth.arsnouveau.common.block.ThreePartBlock;
import com.hollingsworth.arsnouveau.common.block.tile.ScribesTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.GlyphRecipe;
import com.hollingsworth.arsnouveau.common.items.data.CodexData;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.research.IResearchCategory;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanTarget;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

final class GlyphResearchSelfTest {
    private GlyphResearchSelfTest() {}

    private static final ResourceLocation GLYPHS = ArsThaumaturgia.id("crossover_glyphs");
    private static final ResourceLocation GLYPHS_2 = ArsThaumaturgia.id("crossover_glyphs_2");

    static void run(ServerLevel level, List<String> failures) {
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ATGlyphTest"));
        var knowledge = PlayerResearchAccess.of(player);
        var category = level.registryAccess().registryOrThrow(IResearchCategory.REGISTRY_KEY)
                .get(ArsThaumaturgia.id("ars_thaumaturgia"));
        var entry = level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).get(GLYPHS);
        var unlock = ArsThaumaturgia.id("unlock_ars_thaumaturgia");
        if (category == null || entry == null || entry.category().value() != category
                || !category.requiredResearch().equals(java.util.Optional.of(unlock))) {
            failures.add("Crossover Glyphs is missing from the dedicated scan-gated Ars Thaumaturgia tab");
            return;
        }
        if (ResearchManager.unlockRequested(player, GLYPHS)) {
            failures.add("Crossover Glyphs was accessible before discovering the Ars Thaumaturgia tab");
        }
        var sourceGem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:source_gem"));
        ResearchManager.complete(player, ResourceLocation.parse("thaumaturge:base_auromancy"));
        ScanningManager.scan(player, ScanTarget.stack(new ItemStack(sourceGem)));
        if (!knowledge.hasCompleted(unlock) || !ResearchManager.unlockRequested(player, GLYPHS)) {
            failures.add("Scanning a Source Gem did not reveal the Ars Thaumaturgia tab and its glyph research");
            return;
        }
        if (ResearchManager.advanceStage(player, GLYPHS) || knowledge.hasCompleted(GLYPHS)) {
            failures.add("Crossover Glyphs completed without its theory and spell book");
        }

        var id = EffectAspectize.INSTANCE.getRegistryName();
        var holder = level.getRecipeManager().byKey(id).orElseThrow();
        var recipe = new RecipeHolder<>(holder.id(), (GlyphRecipe) holder.value());
        var tableState = BlockRegistry.SCRIBES_BLOCK.get().defaultBlockState().setValue(ScribesBlock.PART, ThreePartBlock.HEAD);
        var table = new ScribesTile(BlockPos.ZERO, tableState);
        player.giveExperiencePoints(recipe.value().getExp() + 20);
        int xp = ScribesTile.getTotalPlayerExperience(player);
        table.setRecipe(recipe, player);
        if (table.recipe != null || ScribesTile.getTotalPlayerExperience(player) != xp) {
            failures.add("Scribe's Table started a locked glyph or charged XP for it");
        }

        var playerData = CapabilityRegistry.getPlayerDataCap(player);
        var glyph = recipe.value().output.copy();
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, glyph);
        glyph.getItem().use(level, player, hand);
        if (glyph.getCount() != 1 || playerData.knowsGlyph(EffectAspectize.INSTANCE)) {
            failures.add("Locked glyph was consumed or learned by using its item");
        }

        var codex = new ItemStack(ItemsRegistry.ANNOTATED_CODEX.get());
        codex.set(DataComponentRegistry.CODEX_DATA,
                new CodexData(UUID.randomUUID(), "Author", List.of(EffectFluxLance.INSTANCE.getRegistryName())));
        player.setItemInHand(hand, codex);
        codex.getItem().use(level, player, hand);
        if (codex.getCount() != 1 || playerData.knowsGlyph(EffectFluxLance.INSTANCE)) {
            failures.add("Annotated Codex was consumed or bypassed glyph research");
        }
        if (!ATGlyphs.canScribe(player, MethodSelf.INSTANCE.getRegistryName())) {
            failures.add("Ars Nouveau glyph was affected by the crossover research gate");
        }

        boolean gating = ATConfig.REQUIRE_RESEARCH_GATING.get();
        try {
            ATConfig.REQUIRE_RESEARCH_GATING.set(false);
            if (!ATGlyphs.canScribe(player, id) || !ATGlyphs.canLearn(player, id)) {
                failures.add("Disabling the server research setting did not bypass glyph research");
            }
        } finally {
            ATConfig.REQUIRE_RESEARCH_GATING.set(gating);
        }

        ResearchManager.complete(player, GLYPHS);
        table.setRecipe(recipe, player);
        if (table.recipe != recipe) failures.add("Researched glyph could not be scribed");
        player.setItemInHand(hand, glyph);
        glyph.getItem().use(level, player, hand);
        if (!glyph.isEmpty() || !playerData.knowsGlyph(EffectAspectize.INSTANCE)) {
            failures.add("Researched glyph could not be learned from its item");
        }
        player.setItemInHand(hand, codex);
        codex.getItem().use(level, player, hand);
        if (codex.getCount() != 1 || playerData.knowsGlyph(EffectFluxLance.INSTANCE)) {
            failures.add("The first glyph chapter opened a glyph of the second");
        }
        ResearchManager.complete(player, GLYPHS_2);
        codex.getItem().use(level, player, hand);
        if (!codex.isEmpty() || !playerData.knowsGlyph(EffectFluxLance.INSTANCE)) {
            failures.add("Researched glyph could not be learned from an Annotated Codex");
        }
    }
}
