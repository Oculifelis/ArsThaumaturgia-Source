package com.arsthaumaturgia;

import com.arsthaumaturgia.block.*;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.glyph.EffectRunicWard;
import com.arsthaumaturgia.item.SourceFocusItem;
import com.arsthaumaturgia.perk.ATPerks;
import com.arsthaumaturgia.registry.ATRegistry;
import com.fundamentum.damage.Elements;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Headless server verification suite for Ars Thaumaturgia 0.1 + 0.2 + 0.3.
 */
@EventBusSubscriber(modid = ArsThaumaturgia.MODID)
public final class ArsThaumSelfTest {
    private static boolean ran = false;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ran || !"true".equals(System.getProperty("ars_thaumaturgia.selfTest"))) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (server.getTickCount() < 5) {
            return;
        }
        ran = true;

        // Written to the log at once, so a run that is cut off still says what failed.
        List<String> failures = new ArrayList<>() {
            @Override
            public boolean add(String failure) {
                ArsThaumaturgia.LOGGER.error("SELFTEST failure: {}", failure);
                return super.add(failure);
            }
        };
        try {
            runChecks(server, failures);
            TablesSelfTest.run(server, failures);
            GlyphResearchSelfTest.run(server.overworld(), failures);
            CritterSelfTest.run(server, failures);
            AuditSelfTest.run(server.overworld(), failures);
            SpellGameplaySelfTest.run(server.overworld(), failures);
            InfusionSourceSelfTest.run(server.overworld(), failures);
            ThematicSelfTest.run(server.overworld(), failures);
            CrossoverSelfTest.run(server.overworld(), failures);
            ProgressionSelfTest.run(server.overworld(), failures);
            GatesSelfTest.run(server.overworld(), failures);
            GearSelfTest.run(server.overworld(), failures);
            LangSelfTest.run(server, failures);
            SourceRecipeSelfTest.run(server.overworld(), failures);
            CritterFaultsSelfTest.run(server, failures);
            RealPathSelfTest.run(server.overworld(), failures);
            RitualWandSelfTest.run(server.overworld(), failures);
            GlyphSelfTest.run(server.overworld(), failures);
            FocusPartsSelfTest.run(server.overworld(), failures);
            WorkshopSelfTest.run(server, failures);
            WeaponSelfTest.run(server.overworld(), failures);
            WornGearSelfTest.run(server.overworld(), failures);
            AddonGearSelfTest.run(server.overworld(), failures);
            CreatureSelfTest.run(server.overworld(), failures);
            UpkeepSelfTest.run(server.overworld(), failures);
            PiecesSelfTest.run(failures);
            BrazierResearchSelfTest.run(server.overworld(), failures);
            RootSerpentSelfTest.run(server.overworld(), failures);
            WalkingLoomSelfTest.run(server.overworld(), failures);
            FourArmedGolemSelfTest.run(server.overworld(), failures);
            InkGiantSelfTest.run(server.overworld(), failures);
            StagSelfTest.run(server.overworld(), failures);
            PageMothSelfTest.run(server.overworld(), failures);
            TortoiseSelfTest.run(server.overworld(), failures);
            PageScholarSelfTest.run(server.overworld(), failures);
            InfusionRingsSelfTest.run(server, failures);
            AntlerBowSelfTest.run(server.overworld(), failures);
            LoomFlailAndWhipSelfTest.run(server.overworld(), failures);
            LoomThrownSelfTest.run(server.overworld(), failures);
            GolemWeaponSelfTest.run(server.overworld(), failures);
            GiantWeaponSelfTest.run(server.overworld(), failures);
            BossLanceSelfTest.run(server.overworld(), failures);
            PechRecolorSelfTest.run(failures);
        } catch (Throwable t) {
            failures.add("Uncaught exception: " + t.getClass().getSimpleName() + ": " + t.getMessage());
            ArsThaumaturgia.LOGGER.error("SelfTest failed with exception", t);
        }

        try {
            Path marker = server.getServerDirectory().resolve("selftest.passed");
            if (failures.isEmpty()) {
                Files.writeString(marker, "PASS\n");
                ArsThaumaturgia.LOGGER.info("ARS_THAUMATURGIA SELFTEST PASS (including affinity, infusion and progression)");
            } else {
                Files.writeString(marker, "FAIL\n" + String.join("\n", failures) + "\n");
                for (String f : failures) {
                    ArsThaumaturgia.LOGGER.error("SELFTEST FAIL: {}", f);
                }
            }
        } catch (Exception e) {
            ArsThaumaturgia.LOGGER.error("Failed to write selftest marker", e);
        } finally {
            server.halt(false);
        }
    }

    private static void runChecks(MinecraftServer server, List<String> failures) {
        ServerLevel level = server.overworld();
        var aspectRegistry = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);

        // 1. Fundamentum DataTables loaded (0.1 + 0.2)
        if (ATDataTables.ASPECT_SOURCE_VALUES.entries().size() < 30) {
            failures.add("Expected >= 30 aspect_source_values entries, got " + ATDataTables.ASPECT_SOURCE_VALUES.entries().size());
        }
        if (ATDataTables.aspectValue(ResourceLocation.parse("thaumaturge:praecantatio")).source() != 26) {
            failures.add("Unexpected praecantatio source yield");
        }
        if (ATDataTables.condenserConfig().sourcePerVis() != 100) {
            failures.add("Unexpected vis_condenser sourcePerVis");
        }
        if (ATDataTables.focusPricing().tier3MaxGlyphs() != 10) {
            failures.add("Unexpected ars_focus_pricing tier3MaxGlyphs");
        }
        if (ATDataTables.prismEffect(ResourceLocation.parse("thaumaturge:ignis")) == null) {
            failures.add("Missing prism_aspects entry for thaumaturge:ignis");
        }

        // 2. Fundamentum crossover elements loaded
        if (Elements.get(ArsThaumaturgia.id("source")) == null) failures.add("Missing element source");
        if (Elements.get(ArsThaumaturgia.id("flux")) == null) failures.add("Missing element flux");

        // 3. Ars Nouveau items received Thaumaturge aspects
        Item sourceGem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:source_gem"));
        AspectList gemAspects = AspectIndexAccess.of(sourceGem);
        if (gemAspects == null || gemAspects.isEmpty()) {
            failures.add("ars_nouveau:source_gem has no Thaumaturge aspects");
        }

        // 4. All 0.1 + 0.2 recipes loaded cleanly
        var recipes = server.getRecipeManager();
        for (String id : List.of(
                "arcane_workbench/source_scribing_prism",
                "arcane_workbench/aurelian_sourcelink",
                "arcane_workbench/essentia_sourcelink",
                "arcane_workbench/prismatic_vis_condenser",
                "arcane_workbench/source_stabilizer_pylon",
                "infusion/hex_prism_upgrade",
                "imbuement/fire_essence_from_crystal",
                "arcane_workbench/source_focus_novice",
                "apparatus/source_focus_adept",
                "infusion/source_focus_archmage",
                "arcane_workbench/thaumic_spell_prism",
                "infusion/wand_rod_sourcewood",
                "infusion/staff_rod_sourcewood",
                "apparatus/wand_cap_source_gem",
                "apparatus/ring_dual_resonance",
                "apparatus/thread_revealing",
                "glyph_aspectize",
                "glyph_flux_lance",
                "glyph_vis_tapped",
                "glyph_warped"
        )) {
            if (recipes.byKey(ArsThaumaturgia.id(id)).isEmpty()) {
                failures.add("Missing recipe: " + id);
            }
        }

        // 5. All 8 Glyphs & 4 Threads registered in Ars registries + Item registry
        for (String g : List.of("glyph_aspectize", "glyph_seal_command", "glyph_essentia_siphon",
                "glyph_purify_aura", "glyph_flux_lance", "glyph_runic_ward", "glyph_vis_tapped", "glyph_warped")) {
            ResourceLocation rl = ArsThaumaturgia.id(g);
            if (GlyphRegistry.getSpellPart(rl) == null) failures.add("Missing glyph spell part: " + g);
            if (BuiltInRegistries.ITEM.get(rl) == Items.AIR) failures.add("Missing glyph item: " + g);
        }
        for (String t : List.of("thread_revealing", "thread_runic_warding", "thread_warp_warding", "thread_aura_siphoning")) {
            ResourceLocation rl = ArsThaumaturgia.id(t);
            if (!PerkRegistry.getPerkMap().containsKey(rl)) failures.add("Missing perk: " + t);
            if (BuiltInRegistries.ITEM.get(rl) == Items.AIR) failures.add("Missing thread item: " + t);
        }

        // 6. All 6 WandRods + Source Gem WandCap registered
        var rodReg = level.registryAccess().registryOrThrow(WandRod.REGISTRY_KEY);
        var capReg = level.registryAccess().registryOrThrow(WandCap.REGISTRY_KEY);
        if (!rodReg.containsKey(ArsThaumaturgia.id("sourcewood"))) failures.add("Missing WandRod sourcewood");
        if (!rodReg.containsKey(ArsThaumaturgia.id("sourcewood_staff"))) failures.add("Missing WandRod sourcewood_staff");
        var sourceGemCap = capReg.get(ArsThaumaturgia.id("source_gem"));
        if (sourceGemCap == null) {
            failures.add("Missing WandCap source_gem");
        } else {
            if (sourceGemCap.costModifier(TTAspects.ORDO) != 1.20f
                    || sourceGemCap.costModifier(TTAspects.PERDITIO) != 1.20f) {
                failures.add("Source Gem Wand Cap must charge 20% more for Ordo and Perditio");
            }
            if (List.of(TTAspects.AER, TTAspects.IGNIS, TTAspects.AQUA, TTAspects.TERRA).stream()
                    .anyMatch(aspect -> sourceGemCap.costModifier(aspect) != 0.80f)) {
                failures.add("Source Gem Wand Cap must discount Aer, Ignis, Aqua, and Terra by 20%");
            }
        }

        // 7. 3-Tier Source Foci recognized by Thaumaturge + live Ars Spell binding & tier gate checks
        ItemStack noviceFocus = new ItemStack(ATRegistry.SOURCE_FOCUS_NOVICE.get());
        ItemStack adeptFocus = new ItemStack(ATRegistry.SOURCE_FOCUS_ADEPT.get());
        ItemStack archmageFocus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        if (Spells.tierOf(noviceFocus).isEmpty() || Spells.tierOf(adeptFocus).isEmpty() || Spells.tierOf(archmageFocus).isEmpty()) {
            failures.add("Source Foci missing from thaumaturge:spell_focus data map");
        }
        Spell tier2Spell = new Spell(MethodSelf.INSTANCE, EffectRunicWard.INSTANCE).withName("Ward Self");
        // Tier 1 Novice focus must reject Tier 2 EffectRunicWard
        if (ATRegistry.SOURCE_FOCUS_NOVICE.get().bindSpell(noviceFocus, tier2Spell, null)) {
            failures.add("Novice Source Focus wrongly accepted a Tier 2 Ars spell");
        }
        // Tier 2 Adept focus must accept Tier 2 spell and stamp both Ars & Thaumaturge spell components
        if (!ATRegistry.SOURCE_FOCUS_ADEPT.get().bindSpell(adeptFocus, tier2Spell, null)) {
            failures.add("Adept Source Focus failed to bind valid Tier 2 Ars spell");
        } else {
            if (!adeptFocus.has(ATRegistry.BOUND_ARS_SPELL.get())) failures.add("Bound Ars spell component missing");
            if (Spells.spellOf(adeptFocus) == null || Spells.spellOf(adeptFocus).isEmpty()) failures.add("Stamped Thaumaturge spell missing on Source Focus");
            float visCost = SourceFocusItem.computeVisCost(tier2Spell);
            if (visCost < 1.0f) failures.add("Computed Vis cost too low: " + visCost);
        }

        // 8. Thaumic Spell Prism Essentia buffering
        BlockPos prismPos = new BlockPos(20, 80, 10);
        level.removeBlock(prismPos, false);
        level.setBlock(prismPos, ATRegistry.THAUMIC_SPELL_PRISM.get().defaultBlockState(), 3);
        if (level.getBlockEntity(prismPos) instanceof ThaumicSpellPrismBlockEntity tpBe) {
            Holder<IAspect> ignis = aspectRegistry.getHolderOrThrow(TTAspects.IGNIS);
            int acc = tpBe.addEssentia(ignis, 4, Direction.DOWN);
            if (acc != 4 || tpBe.getStoredAmount() != 4) {
                failures.add("ThaumicSpellPrism failed to buffer Ignis essentia: acc=" + acc);
            }
            var saved = tpBe.saveWithoutMetadata(level.registryAccess());
            level.removeBlock(prismPos, false);
            level.setBlock(prismPos, ATRegistry.THAUMIC_SPELL_PRISM.get().defaultBlockState(), 3);
            var restored = (ThaumicSpellPrismBlockEntity) level.getBlockEntity(prismPos);
            restored.loadWithComponents(saved, level.registryAccess());
            var projectile = new com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell(level, 20, 80, 10);
            restored.infuseProjectile(level, projectile);
            if (!ignis.equals(restored.getStoredAspect()) || restored.getStoredAmount() != 3
                    || !projectile.getPersistentData().getString(ThaumicSpellPrismBlockEntity.PROJ_ASPECT_TAG).equals("thaumaturge:ignis")) {
                failures.add("Restored Ignis prism failed to infuse a projectile");
            }
        } else {
            failures.add("ThaumicSpellPrism BE missing");
        }

        BlockPos scribingPos = prismPos.east(20);
        level.removeBlock(scribingPos, false);
        level.setBlock(scribingPos, ATRegistry.SOURCE_SCRIBING_PRISM.get().defaultBlockState(), 3);
        var scribing = (SourceScribingPrismBlockEntity) level.getBlockEntity(scribingPos);
        int cost = com.arsthaumaturgia.config.ATConfig.SCRIBING_PRISM_SOURCE_COST.get();
        scribing.getSourceStorage().setSource(cost);
        if (scribing.trySpendForResearchSave() != SourceScribingPrismBlockEntity.SAVE_CHANCE
                || scribing.getSource() != 0
                || (cost > 0 && scribing.trySpendForResearchSave() != 0)) {
            failures.add("Scribing prism did not pay exactly the configured cost");
        }

        // 9. 0.1 Energy Bridges regression check
        BlockPos esPos = new BlockPos(10, 80, 10);
        level.removeBlock(esPos, false);
        level.setBlock(esPos, ATRegistry.ESSENTIA_SOURCELINK.get().defaultBlockState(), 3);
        if (level.getBlockEntity(esPos) instanceof EssentiaSourcelinkBlockEntity esBe) {
            Holder<IAspect> prae = aspectRegistry.getHolderOrThrow(TTAspects.PRAECANTATIO);
            if (esBe.addEssentia(prae, 1, Direction.DOWN) != 1 || esBe.getSource() != 26) {
                failures.add("EssentiaSourcelink regression: source=" + esBe.getSource());
            }
            int per = ATDataTables.aspectValue(TTAspects.PRAECANTATIO.location()).source();
            esBe.getSourceStorage().setSource(esBe.getMaxSource() - per);
            if (esBe.getSuctionAmount(Direction.DOWN) <= 0 || esBe.addEssentia(prae, 2, Direction.DOWN) != 1 || esBe.getSource() != esBe.getMaxSource()
                    || esBe.getSuctionAmount(Direction.DOWN) != 0 || esBe.addEssentia(prae, 1, Direction.DOWN) != 0) {
                failures.add("Essentia sourcelink consumed more units than fit");
            }
        }

        BlockPos condPos = new BlockPos(14, 80, 10);
        level.removeBlock(condPos, false);
        level.setBlock(condPos, ATRegistry.PRISMATIC_VIS_CONDENSER.get().defaultBlockState(), 3);
        if (level.getBlockEntity(condPos) instanceof PrismaticVisCondenserBlockEntity condBe) {
            condBe.getSourceStorage().receiveSource(500, false);
            Holder<IAspect> ignis = aspectRegistry.getHolderOrThrow(TTAspects.IGNIS);
            var fakePlayer = FakePlayerFactory.getMinecraft(level);
            condBe.tryInsertCrystalLens(EssentiaCrystalAccess.create(ignis, 1), fakePlayer);
            try (Transaction tx = Transaction.openRoot()) {
                condBe.drainCentivis(TTAspects.IGNIS, 100, tx);
            }
            if (condBe.getSource() != 500) failures.add("Condenser abort regression: source=" + condBe.getSource());
            try (Transaction tx = Transaction.openRoot()) {
                condBe.drainCentivis(TTAspects.IGNIS, 100, tx);
                tx.commit();
            }
            if (condBe.getSource() != 400) failures.add("Condenser commit regression: source=" + condBe.getSource());
        }

        BlockPos auPos = new BlockPos(12, 80, 10);
        level.removeBlock(auPos, false);
        level.setBlock(auPos, ATRegistry.AURELIAN_SOURCELINK.get().defaultBlockState(), 3);
        if (level.getBlockEntity(auPos) instanceof AurelianSourcelinkBlockEntity auBe) {
            AuraHelper.addFlux(level, auPos, 2.0f);
            auBe.getSourceStorage().setSource(auBe.getMaxSource() - 1);
            float beforeFlux = AuraHelper.getFlux(level, auPos);
            float beforeVis = AuraHelper.getVis(level, auPos);
            for (int i = 0; i < 20; i++) {
                AurelianSourcelinkBlockEntity.serverTick(level, auPos, level.getBlockState(auPos), auBe);
            }
            float spentFlux = beforeFlux - AuraHelper.getFlux(level, auPos);
            if (Math.abs(spentFlux - 0.2f) > 0.001f || AuraHelper.getVis(level, auPos) != beforeVis
                    || auBe.getSource() != auBe.getMaxSource())
                failures.add("Aurelian last slot spent " + spentFlux + " Flux, Source " + auBe.getSource());
            auBe.getSourceStorage().setSource(0);
            for (int i = 0; i < 20; i++) {
                AurelianSourcelinkBlockEntity.serverTick(level, auPos, level.getBlockState(auPos), auBe);
            }
            if (auBe.getSource() <= 0) failures.add("AurelianSourcelink regression");
        }
    }
}
