package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.registry.ATCritters;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.documentation.ReloadDocumentationEvent;
import com.hollingsworth.arsnouveau.api.documentation.builder.DocEntryBuilder;
import com.hollingsworth.arsnouveau.api.registry.DocumentationRegistry;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.minecraft.network.chat.Component;

/**
 * Mirrors Ars Thaumaturgia entries into Ars Nouveau's Worn Notebook.
 */
public final class ATDocumentation {
    private ATDocumentation() {}

    private static net.minecraft.world.item.Item item(String path) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ArsThaumaturgia.id(path));
    }

    /** The Source an infusion of ours costs, read from the synced table so a datapack's number shows. */
    private static String cost(String infusion) {
        return String.format(java.util.Locale.ROOT, "%,d", com.arsthaumaturgia.data.ATDataTables.infusionSourceCost(ArsThaumaturgia.id("infusion/" + infusion)));
    }

    private static net.minecraft.world.item.Item item(String modid, String path) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(modid, path));
    }

    /** The focus as a page icon, or a Source Gem when the foci group is off. */
    private static net.minecraft.world.item.Item focusIcon(net.neoforged.neoforge.registries.DeferredItem<? extends net.minecraft.world.item.Item> focus) {
        return focus.isBound() ? focus.get() : item("ars_nouveau", "source_gem");
    }

    /** One notebook entry with a text page for each of {@code parts}, found by searching for any of {@code items}. */
    private static void page(com.hollingsworth.arsnouveau.api.documentation.DocCategory category, String name,
                             net.minecraft.world.item.Item icon, java.util.List<String> parts, net.minecraft.world.item.Item... items) {
        String key = "ars_nouveau.page.ars_thaumaturgia." + name + ".";
        DocEntryBuilder page = new DocEntryBuilder(ArsThaumaturgia.MODID, category, name, ArsThaumaturgia.id("doc_" + name))
                .withTitle(Component.translatable(key + "title"))
                .withIcon(icon);
        for (String part : parts) page.withTextPage(Component.translatable(key + part));
        for (net.minecraft.world.item.Item it : items) {
            if (it != net.minecraft.world.item.Items.AIR) page.addConnectedSearch(it);
        }
        DocumentationRegistry.registerEntry(category, page.build());
    }

    /** Pages for what blocks, gear and spells do without a recipe or a screen to show it. */
    private static void addMechanicPages() {
        boolean exploration = OptionalCompat.active(OptionalCompat.EXPLORATION);
        boolean tainted = OptionalCompat.active(OptionalCompat.TAINTED);

        page(DocumentationRegistry.SOURCE, "aura_groves", item("ars_nouveau", "blue_archwood_sapling"),
                ATFeatures.MACHINES.on() ? java.util.List.of("text", "effect") : java.util.List.of("text"),
                item("ars_nouveau", "blue_archwood_sapling"), item("ars_nouveau", "red_archwood_sapling"),
                item("ars_nouveau", "green_archwood_sapling"), item("ars_nouveau", "purple_archwood_sapling"));

        java.util.List<String> gear = new java.util.ArrayList<>(java.util.List.of("text", "cost"));
        if (exploration) gear.add("exploration");
        if (tainted) gear.add("tainted");
        page(DocumentationRegistry.SPELL_CASTING, "spellbound_gear", item("thaumaturge", "traveller_boots"), gear,
                item("thaumaturge", "traveller_boots"), item("thaumaturgicexploration", "meteor_boots"),
                item("thaumaturgicexploration", "comet_boots"));

        page(DocumentationRegistry.SPELL_CASTING, "elements", BlockRegistry.SOURCE_JAR.get().asItem(), java.util.List.of("text", "reactions"));
        if (ATFeatures.GLYPHS.on()) {
            page(DocumentationRegistry.SPELL_CASTING, "infuse_aspect", item("glyph_infuse_aspect"),
                    java.util.List.of("text", "good", "bad"), item("glyph_infuse_aspect"));
        }
        if (ATFeatures.MACHINES.on()) {
            page(DocumentationRegistry.SOURCE, "prism_aspects", ATRegistry.THAUMIC_SPELL_PRISM_ITEM.get(), java.util.List.of("text"),
                    ATRegistry.THAUMIC_SPELL_PRISM_ITEM.get());
        }
        page(DocumentationRegistry.RITUAL_INDEX, "ritual_candles", item("ars_nouveau", "ritual_brazier"),
                exploration ? java.util.List.of("text", "exploration") : java.util.List.of("text"), item("ars_nouveau", "ritual_brazier"));
        if (exploration) {
            page(DocumentationRegistry.SOURCE, "everburn_feeders", item("ars_nouveau", "volcanic_sourcelink"), java.util.List.of("text"),
                    item("ars_nouveau", "volcanic_sourcelink"), item("thaumaturgicexploration", "everburn_urn"));
        }
        if (OptionalCompat.active(OptionalCompat.TINKERER)) {
            page(DocumentationRegistry.SOURCE, "tinkerer", item("ars_nouveau", "agronomic_sourcelink"), java.util.List.of("text", "souls"),
                    item("ars_nouveau", "mob_jar"));
        }
    }

    public static void onAddDocumentation(ReloadDocumentationEvent.AddEntries event) {
        DocumentationRegistry.registerEntry(
                DocumentationRegistry.GETTING_STARTED,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.GETTING_STARTED, "overview", ArsThaumaturgia.id("doc_overview"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.overview.title"))
                        .withIcon(focusIcon(ATRegistry.SOURCE_FOCUS_ARCHMAGE))
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.overview.text"))
                        .build()
        );

        if (com.arsthaumaturgia.config.ATFeatures.MACHINES.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.SOURCE,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.SOURCE, "thaumic_sourcelinks", ArsThaumaturgia.id("doc_sourcelinks"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.sourcelinks.title"))
                        .withIcon(ATRegistry.AURELIAN_SOURCELINK_ITEM.get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.sourcelinks.text"))
                        .addConnectedSearch(ATRegistry.AURELIAN_SOURCELINK_ITEM.get())
                        .addConnectedSearch(ATRegistry.ESSENTIA_SOURCELINK_ITEM.get())
                        .build()
        );

        DocEntryBuilder infusion = new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.SOURCE, "infusion_source", ArsThaumaturgia.id("doc_infusion_source"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.infusion_source.title"))
                        .withIcon(BlockRegistry.SOURCE_JAR.get().asItem())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.infusion_source.text",
                                cost("budding_aer_crystal"), cost("wand_rod_sourcewood"), cost("spell_whip"), cost("sourcewood_lance"),
                                cost("void_chakram"), cost("hex_prism_upgrade"), cost("source_focus_archmage"), cost("staff_rod_sourcewood"),
                                cost("node_focus_sourcebloom"), cost("revolver_frame_sigil"),
                                cost("revolver_frame_glyph"), cost("revolver_frame_overcharge")));
        if (ATFeatures.WAND_PARTS.on()) infusion.addConnectedSearch(ATRegistry.WAND_ROD_SOURCEWOOD.get());
        DocumentationRegistry.registerEntry(DocumentationRegistry.SOURCE, infusion.build());

        if (com.arsthaumaturgia.config.ATFeatures.MACHINES.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.SOURCE,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.SOURCE, "vis_condenser", ArsThaumaturgia.id("doc_condenser"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.condenser.title"))
                        .withIcon(ATRegistry.PRISMATIC_VIS_CONDENSER_ITEM.get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.condenser.text"))
                        .addConnectedSearch(ATRegistry.HEX_PRISMATIC_VIS_CONDENSER_ITEM.get())
                        .addConnectedSearch(ATRegistry.HEX_PRISM_UPGRADE.get())
                        .build()
        );

        if (com.arsthaumaturgia.config.ATFeatures.MACHINES.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.ENCHANTING,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.ENCHANTING, "stabilizer_and_prism", ArsThaumaturgia.id("doc_stabilizer"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.stabilizer.title"))
                        .withIcon(ATRegistry.SOURCE_STABILIZER_PYLON_ITEM.get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.stabilizer.text"))
                        .addConnectedSearch(ATRegistry.SOURCE_SCRIBING_PRISM_ITEM.get())
                        .build()
        );

        boolean tainted = OptionalCompat.active(OptionalCompat.TAINTED);
        if (ATFeatures.FOCI.on()) {
            DocEntryBuilder foci = new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.SPELL_CASTING, "source_foci", ArsThaumaturgia.id("doc_source_foci"))
                            .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.source_foci.title"))
                            .withIcon(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get())
                            .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.source_foci.text"))
                            .withCraftingPages(ArsThaumaturgia.id("apparatus/source_focus_adept"), ATRegistry.SOURCE_FOCUS_ADEPT.get())
                            .addConnectedSearch(ATRegistry.SOURCE_FOCUS_NOVICE.get())
                            .addConnectedSearch(ATRegistry.SOURCE_FOCUS_ADEPT.get())
                            .addConnectedSearch(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
            if (ATFeatures.MACHINES.on()) foci.addConnectedSearch(ATRegistry.THAUMIC_SPELL_PRISM_ITEM.get());
            if (tainted) foci.withCraftingPages(ArsThaumaturgia.id("apparatus/shadowmetal_spell_katana"), item("shadowmetal_spell_katana"));
            DocumentationRegistry.registerEntry(DocumentationRegistry.SPELL_CASTING, foci.build());
        } else if (tainted) {
            // The katana's recipe sits on the Source Foci page, so it gets a page of its own without them.
            var katana = item("shadowmetal_spell_katana");
            DocumentationRegistry.registerEntry(DocumentationRegistry.SPELL_CASTING,
                    new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.SPELL_CASTING, "shadowmetal_spell_katana", ArsThaumaturgia.id("doc_shadowmetal_spell_katana"))
                            .withTitle(Component.translatable(katana.getDescriptionId()))
                            .withIcon(katana)
                            .withCraftingPages(ArsThaumaturgia.id("apparatus/shadowmetal_spell_katana"), katana)
                            .build());
        }

        boolean wandParts = ATFeatures.WAND_PARTS.on();
        DocEntryBuilder threads = new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.ARMOR, "thaumic_threads", ArsThaumaturgia.id("doc_threads"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.threads.title"))
                        .withIcon(wandParts ? ATRegistry.RING_DUAL_RESONANCE.get() : item("thread_revealing"))
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.threads.text"));
        if (wandParts) threads.withCraftingPages(ArsThaumaturgia.id("apparatus/ring_dual_resonance"), ATRegistry.RING_DUAL_RESONANCE.get());
        threads.withCraftingPages(ArsThaumaturgia.id("apparatus/thread_revealing"), item("thread_revealing"))
                        .withCraftingPages(ArsThaumaturgia.id("apparatus/thread_runic_warding"), item("thread_runic_warding"))
                        .withCraftingPages(ArsThaumaturgia.id("apparatus/thread_warp_warding"), item("thread_warp_warding"))
                        .withCraftingPages(ArsThaumaturgia.id("apparatus/thread_aura_siphoning"), item("thread_aura_siphoning"));
        if (wandParts) {
            threads.addConnectedSearch(ATRegistry.RING_DUAL_RESONANCE.get())
                    .addConnectedSearch(ATRegistry.WAND_ROD_SOURCEWOOD.get());
        }
        DocumentationRegistry.registerEntry(DocumentationRegistry.ARMOR, threads.build());
        if (com.arsthaumaturgia.config.ATFeatures.ROBES.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.ARMOR,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.ARMOR, "brass_mage_robes", ArsThaumaturgia.id("doc_brass_mage_robes"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.brass_mage_robes.title"))
                        .withIcon(ATRegistry.BRASS_MAGE_CIRCLET.get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.brass_mage_robes.text"))
                        .addConnectedSearch(ATRegistry.BRASS_MAGE_CIRCLET.get())
                        .addConnectedSearch(ATRegistry.BRASS_MAGE_ROBE.get())
                        .addConnectedSearch(ATRegistry.BRASS_MAGE_LEGGINGS.get())
                        .addConnectedSearch(ATRegistry.BRASS_MAGE_BOOTS.get())
                        .build()
        );
        if (ATFeatures.CRITTERS.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.ITEMS,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.ITEMS, "thaumic_critter_jars", ArsThaumaturgia.id("doc_critter_jars"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.critter_jars.title"))
                        .withIcon(com.hollingsworth.arsnouveau.setup.registry.BlockRegistry.MOB_JAR.get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.critter_jars.text"))
                        .build()
        );

        if (ATFeatures.CRITTERS.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.ITEMS,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.ITEMS, "budding_vis_crystals", ArsThaumaturgia.id("doc_budding_crystals"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.budding_crystals.title"))
                        .withIcon(ATCritters.BUDDING.get("praecantatio").get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.budding_crystals.text"))
                        .addConnectedSearch(ATCritters.AMBER_BEARING_SAND_ITEM.get())
                        .addConnectedSearch(ATCritters.ELDRITCH_GRAVEL_ITEM.get())
                        .addConnectedSearch(ATCritters.ANCIENT_DUST_ITEM.get())
                        .build()
        );

        if (ATFeatures.CRITTERS.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.ITEMS,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.ITEMS, "critter_helpers", ArsThaumaturgia.id("doc_critter_helpers"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.critter_helpers.title"))
                        .withIcon(ATCritters.WIXIE_CRUCIBLE_CAP_ITEM.get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.critter_helpers.text"))
                        .addConnectedSearch(ATCritters.WIXIE_CRUCIBLE_CAP_ITEM.get())
                        .build()
        );

        DocumentationRegistry.registerEntry(
                DocumentationRegistry.ITEMS,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.ITEMS, "sourcewood_golems", ArsThaumaturgia.id("doc_sourcewood_golems"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.golems.title"))
                        .withIcon(ATCritters.SEAL_SOURCE_FERRY.get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.golems.text"))
                        .addConnectedSearch(ATCritters.SEAL_SOURCE_FERRY.get())
                        .addConnectedSearch(ATCritters.SEAL_RITUAL.get())
                        .addConnectedSearch(ATCritters.GOLEM_MAGE_HAT.get())
                        .addConnectedSearch(ATCritters.GOLEM_DRYGMY_MASK.get())
                        .build()
        );

        if (ATFeatures.WAND_PARTS.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.ITEMS,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.ITEMS, "archwood_wands", ArsThaumaturgia.id("doc_archwood_wands"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.wands.title"))
                        .withIcon(ATRegistry.WAND_ROD_SOURCEWOOD.get())
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.wands.text"))
                        .withCraftingPages(ArsThaumaturgia.id("apparatus/wand_cap_source_gem"), ATRegistry.WAND_CAP_SOURCE_GEM.get())
                        .addConnectedSearch(ATRegistry.WAND_ROD_SOURCEWOOD.get())
                        .addConnectedSearch(ATRegistry.STAFF_ROD_SOURCEWOOD.get())
                        .addConnectedSearch(ATRegistry.WAND_CAP_SOURCE_GEM.get())
                        .build()
        );

        if (ATFeatures.FAMILIARS.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.FAMILIARS,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.FAMILIARS, "familiar_wisp", ArsThaumaturgia.id("doc_familiar_wisp"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.familiar_wisp.title"))
                        .withIcon(focusIcon(ATRegistry.SOURCE_FOCUS_NOVICE))
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.familiar_wisp.text"))
                        .build()
        );

        var pechScript = com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry.getFamiliarScriptMap().get(ArsThaumaturgia.id("familiar_pech"));
        if (ATFeatures.FAMILIARS.on()) DocumentationRegistry.registerEntry(
                DocumentationRegistry.FAMILIARS,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.FAMILIARS, "familiar_pech", ArsThaumaturgia.id("doc_familiar_pech"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.familiar_pech.title"))
                        .withIcon(pechScript != null ? pechScript : focusIcon(ATRegistry.SOURCE_FOCUS_NOVICE))
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.familiar_pech.text"))
                        .build()
        );

        var summonRitual = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ars_nouveau", "ritual_animal_summon"));
        DocumentationRegistry.registerEntry(
                DocumentationRegistry.RITUAL_INDEX,
                new DocEntryBuilder(ArsThaumaturgia.MODID, DocumentationRegistry.RITUAL_INDEX, "thaumic_summoning", ArsThaumaturgia.id("doc_thaumic_summoning"))
                        .withTitle(Component.translatable("ars_nouveau.page.ars_thaumaturgia.thaumic_summoning.title"))
                        .withIcon(summonRitual)
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.thaumic_summoning.text"))
                        .withTextPage(Component.translatable("ars_nouveau.page.ars_thaumaturgia.thaumic_summoning.addons"))
                        .addConnectedSearch(summonRitual)
                        .build()
        );

        addMechanicPages();
    }
}
