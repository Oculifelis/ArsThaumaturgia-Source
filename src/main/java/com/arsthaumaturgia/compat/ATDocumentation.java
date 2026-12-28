package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.infusion.InfusionSource;
import com.arsthaumaturgia.piece.PieceData;
import com.hollingsworth.arsnouveau.api.documentation.DocCategory;
import com.hollingsworth.arsnouveau.api.documentation.ReloadDocumentationEvent;
import com.hollingsworth.arsnouveau.api.documentation.builder.DocEntryBuilder;
import com.hollingsworth.arsnouveau.api.documentation.entry.DocEntry;
import com.hollingsworth.arsnouveau.api.registry.DocumentationRegistry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Ars Thaumaturgia's entries in Ars Nouveau's Worn Notebook. Ars writes the pages for glyphs, rituals,
 * threads and familiars itself; items, blocks and the way things behave are added here.
 *
 * <p>An item is only linked to a page when it is ours. Linking an Ars item would take its docs key away
 * from Ars's own page, so those pages carry the item's name as a search word instead.
 */
public final class ATDocumentation {
    private static final String KEY = "ars_nouveau.page.ars_thaumaturgia.";

    /** Links between entries, added once every entry of both mods exists. */
    private static final Map<ResourceLocation, List<ResourceLocation>> RELATED = new LinkedHashMap<>();

    private ATDocumentation() {}

    private static Item item(String modid, String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(modid, path));
    }

    private static Item item(String path) {
        return item(ArsThaumaturgia.MODID, path);
    }

    /** One entry in the making. Nothing is registered when its icon item does not exist. */
    private static final class Page {
        private final DocCategory category;
        private final String name;
        private final ResourceLocation id;
        private final ItemStack icon;
        private final DocEntryBuilder builder;
        private final List<ResourceLocation> related = new ArrayList<>();
        private final List<Component> words = new ArrayList<>();
        private boolean headed;

        private Page(DocCategory category, String name, ItemStack icon) {
            this.category = category;
            this.name = name;
            this.id = ArsThaumaturgia.id("doc_" + name);
            this.icon = icon;
            this.builder = new DocEntryBuilder(ArsThaumaturgia.MODID, category, name, id)
                    .withTitle(Component.translatable(KEY + name + ".title"))
                    .withIcon(icon);
        }

        /** Text from the lang file. The first one sits under the heading and names the chapters that unlock the things here. */
        Page text(String part, String... chapters) {
            StringBuilder text = new StringBuilder(Component.translatable(KEY + name + "." + part).getString());
            if (chapters.length > 0) {
                List<String> titles = new ArrayList<>();
                for (String chapter : chapters) titles.add(Component.translatable("research.ars_thaumaturgia." + chapter).getString());
                text.append("\n\n").append(Component.translatable("ars_thaumaturgia.notebook.chapter." + (titles.size() > 1 ? "many" : "one"),
                        String.join(", ", titles)).getString());
            }
            return raw(Component.literal(text.toString()));
        }

        Page text(boolean shown, String part) {
            return shown ? text(part) : this;
        }

        Page raw(Component text) {
            if (headed) builder.withTextPage(text);
            else builder.withIntroPageNoIncrement(text, Component.translatable(KEY + name + ".title"), icon);
            headed = true;
            return this;
        }

        Page recipes(String... ids) {
            for (String recipe : ids) builder.withPage(ThaumRecipePage.pages(ArsThaumaturgia.id(recipe)));
            return this;
        }

        /** Items of ours whose docs key opens this page. */
        Page find(String... paths) {
            for (String path : paths) {
                Item found = item(path);
                if (found != Items.AIR && !icon.is(found)) builder.addConnectedSearch(found);
            }
            return this;
        }

        /** Words the search finds this page by, taken from the names of other mods' items. */
        Page words(Item... items) {
            for (Item it : items) if (it != Items.AIR) words.add(it.getDescription());
            return this;
        }

        Page words(String... keys) {
            for (String key : keys) words.add(Component.translatable(key));
            return this;
        }

        /** Entries to link to: a page of ours, or {@code mod:path} for one Ars made. Missing ones are left out. */
        Page related(String... ids) {
            for (String other : ids) {
                related.add(other.indexOf(':') < 0 ? ArsThaumaturgia.id(other) : ResourceLocation.parse(other));
            }
            return this;
        }

        void add() {
            if (icon.isEmpty()) return;
            DocEntry entry = builder.build();
            for (Component word : words) entry.withSearchTag(word);
            DocumentationRegistry.registerEntry(category, entry);
            RELATED.put(id, related);
        }
    }

    private static Page page(DocCategory category, String name, Item icon) {
        return new Page(category, name, icon.getDefaultInstance());
    }

    public static void onAddDocumentation(ReloadDocumentationEvent.AddEntries event) {
        RELATED.clear();
        boolean exploration = OptionalCompat.active(OptionalCompat.EXPLORATION);
        boolean tainted = OptionalCompat.active(OptionalCompat.TAINTED);
        boolean bases = OptionalCompat.active(OptionalCompat.BASES);
        boolean tinkerer = OptionalCompat.active(OptionalCompat.TINKERER);

        page(DocumentationRegistry.GETTING_STARTED, "overview", item("thaumaturge", "thaumometer"))
                .text("text").text("crafting").text(ATFeatures.GLYPHS.on(), "glyphs")
                .related("doc_sourcelinks", "doc_source_foci", "doc_archwood_wands", "doc_threads", "doc_sourcewood_golems", "doc_infusion_source")
                .add();

        source(exploration, tinkerer);
        if (ATFeatures.MACHINES.on()) machines();
        spells(exploration, tainted);
        if (ATFeatures.FOCI.on()) foci();
        if (ATFeatures.WEAPONS.on()) weapons();
        if (tainted) tainted();
        if (bases) bases();
        gear();
        if (ATFeatures.CRITTERS.on()) critters();
        golems();
        rituals(exploration);
        bosses();
        bossWeapons();
        summons();
        pieces();
    }

    /** Pages listed as data. A page whose icon is not registered (its switch is off) is left out. */
    private static void pieces() {
        for (PieceData.Book row : PieceData.books()) {
            DocCategory category = switch (row.category()) {
                case "getting_started" -> DocumentationRegistry.GETTING_STARTED;
                case "source" -> DocumentationRegistry.SOURCE;
                case "crafting" -> DocumentationRegistry.CRAFTING;
                case "enchanting" -> DocumentationRegistry.ENCHANTING;
                case "items" -> DocumentationRegistry.ITEMS;
                case "spell_casting" -> DocumentationRegistry.SPELL_CASTING;
                case "armor" -> DocumentationRegistry.ARMOR;
                case "ritual_index" -> DocumentationRegistry.RITUAL_INDEX;
                default -> throw new IllegalStateException("notebook page " + row.name() + " has an unknown category");
            };
            Page page = page(category, row.name(), item(row.icon()));
            for (int i = 0; i < row.parts().size(); i++) page.text(row.parts().get(i), i == 0 ? row.chapters().toArray(String[]::new) : new String[0]);
            page.recipes(row.recipes().toArray(String[]::new)).find(row.find().toArray(String[]::new)).related(row.related().toArray(String[]::new)).add();
        }
    }

    private static void source(boolean exploration, boolean tinkerer) {
        page(DocumentationRegistry.SOURCE, "aura_groves", item("thaumaturge", "jar_node"))
                .text("text").text(ATFeatures.MACHINES.on(), "effect")
                .words(item("ars_nouveau", "blue_archwood_sapling"), item("ars_nouveau", "red_archwood_sapling"),
                        item("ars_nouveau", "green_archwood_sapling"), item("ars_nouveau", "purple_archwood_sapling"))
                .related("doc_sourcelinks")
                .add();

        page(DocumentationRegistry.SOURCE, "infusion_source", item("thaumaturge", "infusion_matrix"))
                .text("text").raw(infusionCosts())
                .words(item("ars_nouveau", "source_jar"))
                .related("doc_stabilizer", "ars_nouveau:source_jar")
                .add();

        page(DocumentationRegistry.CRAFTING, "crystal_essences", item("thaumaturge", "essentia_crystal"))
                .text("text", "crystal_essences.title")
                .recipes("imbuement/air_essence_from_crystal", "imbuement/earth_essence_from_crystal",
                        "imbuement/fire_essence_from_crystal", "imbuement/water_essence_from_crystal")
                .words(item("ars_nouveau", "air_essence"), item("ars_nouveau", "earth_essence"),
                        item("ars_nouveau", "fire_essence"), item("ars_nouveau", "water_essence"))
                .related("ars_nouveau:imbuement_chamber", "doc_budding_crystals")
                .add();

        if (exploration) {
            page(DocumentationRegistry.SOURCE, "everburn_feeders", item("thaumaturgicexploration", "everburn_urn"))
                    .text("text")
                    .words(item("ars_nouveau", "volcanic_sourcelink"))
                    .related("ars_nouveau:volcanic_sourcelink")
                    .add();
        }
        if (tinkerer) {
            page(DocumentationRegistry.SOURCE, "tinkerer", item("thaumaturgictinkerer", "transvector_interface"))
                    .text("text").text("souls")
                    .words(item("ars_nouveau", "agronomic_sourcelink"), item("ars_nouveau", "mob_jar"))
                    .related("doc_tinkerer_enchantments", "doc_critter_jars", "ars_nouveau:agronomic_sourcelink")
                    .add();
            page(DocumentationRegistry.ENCHANTING, "tinkerer_enchantments", item("thaumaturgictinkerer", "enchanter"))
                    .text("text", "spell_book_enchantments.title")
                    .words("enchantment.ars_thaumaturgia.deep_reserve", "enchantment.ars_thaumaturgia.wellspring")
                    .related("doc_tinkerer")
                    .add();
        }
    }

    /** What each infusion that is loaded costs, read from the synced table so a datapack's number shows. */
    private static Component infusionCosts() {
        StringBuilder text = new StringBuilder(Component.translatable(KEY + "infusion_source.costs").getString());
        var level = Minecraft.getInstance().level;
        if (level == null) return Component.literal(text.toString());
        List<String> buds = Stream.of("aer", "aqua", "ignis", "ordo", "perditio", "praecantatio", "terra").map(aspect -> "budding_" + aspect + "_crystal")
                .filter(bud -> level.getRecipeManager().byKey(ArsThaumaturgia.id("infusion/" + bud)).isPresent()).toList();
        // One line for all of them, unless a datapack gave them prices of their own.
        boolean alike = buds.size() > 1 && buds.stream().mapToInt(bud -> InfusionSource.usualCost(ArsThaumaturgia.id("infusion/" + bud))).distinct().count() == 1;
        for (String infusion : Stream.concat(alike ? buds.stream().limit(1) : buds.stream(), Stream.of("hex_prism_upgrade", "wand_rod_sourcewood", "staff_rod_sourcewood",
                "source_focus_archmage", "spell_whip", "sourcewood_lance", "node_focus_sourcebloom",
                "revolver_frame_sigil", "revolver_frame_glyph", "revolver_frame_overcharge",
                "loom_frame", "empty_golem_body", "wildroot_bow", "lance_b", "oathbound_spear", "chakram_a", "prism_flail", "threadbinder",
                "weavers_shuttle", "golem_lance", "source_maul", "fourfold_glaive", "hierophants_quill",
                "manuscript_fan", "inkwell_blade", "familiar_archwood_stag", "infusion_rings", "glyph_summon_tortoise",
                "glyph_summon_scholar", "familiar_manuscript_moth")).toList()) {
            ResourceLocation id = ArsThaumaturgia.id("infusion/" + infusion);
            int cost = InfusionSource.usualCost(id);
            var recipe = level.getRecipeManager().byKey(id).orElse(null);
            if (cost <= 0 || recipe == null) continue;
            Component made = alike && infusion.startsWith("budding_")
                    ? Component.translatable(KEY + "infusion_source.budding")
                    : recipe.value().getResultItem(level.registryAccess()).getHoverName();
            text.append('\n').append(Component.translatable(KEY + "infusion_source.cost", made, String.format(Locale.ROOT, "%,d", cost)).getString());
        }
        return Component.literal(text.toString());
    }

    private static void machines() {
        page(DocumentationRegistry.SOURCE, "sourcelinks", item("aurelian_sourcelink"))
                .text("text", "source_bridges.title").text("essentia")
                .recipes("arcane_workbench/aurelian_sourcelink", "arcane_workbench/essentia_sourcelink")
                .find("essentia_sourcelink")
                .related("doc_aura_groves", "doc_condenser", "doc_umbral_sourcelink", "ars_nouveau:source_jar")
                .add();
        page(DocumentationRegistry.SOURCE, "condenser", item("prismatic_vis_condenser"))
                .text("text", "vis_condenser.title", "hex_prism.title")
                .recipes("arcane_workbench/prismatic_vis_condenser", "infusion/hex_prism_upgrade")
                .find("hex_prismatic_vis_condenser", "hex_prism_upgrade")
                .related("doc_sourcelinks", "doc_infusion_source")
                .add();
        page(DocumentationRegistry.CRAFTING, "stabilizer", item("source_stabilizer_pylon"))
                .text("text", "infusion_stabilization.title").text("scribing")
                .recipes("arcane_workbench/source_stabilizer_pylon", "arcane_workbench/source_scribing_prism")
                .find("source_scribing_prism")
                .related("doc_infusion_source")
                .add();
        page(DocumentationRegistry.SOURCE, "prism_aspects", item("thaumic_spell_prism"))
                .text("text", "thaumic_spell_prism.title").text("effects")
                .recipes("arcane_workbench/thaumic_spell_prism")
                .related("doc_source_foci", "ars_nouveau:spell_prism")
                .add();
    }

    private static void spells(boolean exploration, boolean tainted) {
        page(DocumentationRegistry.SPELL_CASTING, "spellbound_gear", item("thaumaturge", "traveller_boots"))
                .text("text").text("cost").text(ATFeatures.WEAPONS.on(), "weapons").text(ATFeatures.BOSSES.on() && ATFeatures.WEAPONS.on(), "boss_weapons")
                .text(exploration, "exploration").text(tainted, "tainted")
                .words(item("thaumaturgicexploration", "meteor_boots"), item("thaumaturgicexploration", "comet_boots"))
                .related("doc_shadowmetal_spell_katana", "doc_spell_whip", "doc_returning_arms")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "elements", item("thaumaturge", "bottle_taint"))
                .text(ATFeatures.GLYPHS.on() ? "text" : "text_no_glyphs").text("reactions")
                .related("ars_thaumaturgia:glyph_flux_lance")
                .add();
        if (ATFeatures.GLYPHS.on()) {
            page(DocumentationRegistry.SPELL_CASTING, "infuse_aspect", item("thaumaturge", "salis_mundus"))
                    .text("text").text("good").text("bad")
                    .words(item("glyph_infuse_aspect"))
                    .related("ars_thaumaturgia:glyph_infuse_aspect")
                    .add();
        }
    }

    private static void foci() {
        page(DocumentationRegistry.SPELL_CASTING, "source_foci", item("source_focus_novice"))
                .text("text", "source_foci.title", "adept_source_focus.title", "archmage_source_focus.title")
                .text("tiers").text(ATFeatures.MACHINES.on(), "prism")
                .recipes("arcane_workbench/source_focus_novice", "apparatus/source_focus_adept", "infusion/source_focus_archmage")
                .find("source_focus_adept", "source_focus_archmage")
                .related("doc_focus_parts", "doc_spell_whip", "doc_prism_aspects")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "focus_parts", item("thaumaturge", "focal_manipulator"))
                .text("text", "woven_focus_effects.title", "glyph_echo.title").text("parts")
                .words("spell.ars_thaumaturgia.prism_ray.name", "spell.ars_thaumaturgia.source_bloom.name", "spell.ars_thaumaturgia.fey_snare.name",
                        "spell.ars_thaumaturgia.mana_channel.name", "spell.ars_thaumaturgia.glyph_echo.name")
                .related("doc_source_foci", "doc_archwood_wands")
                .add();
    }

    private static void weapons() {
        page(DocumentationRegistry.SPELL_CASTING, "spell_whip", item("spell_whip"))
                .text("text", "source_armaments.title")
                .recipes("infusion/spell_whip")
                .related("doc_source_foci", "doc_sourcewood_lance", "doc_infusion_source")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "sourcewood_lance", item("sourcewood_lance"))
                .text("text", "source_armaments.title")
                .recipes("infusion/sourcewood_lance")
                .related("doc_spell_whip", "doc_focus_parts", "ars_nouveau:spell_prism", "doc_infusion_source")
                .add();
    }

    private static void tainted() {
        page(DocumentationRegistry.SOURCE, "umbral_sourcelink", item("umbral_sourcelink"))
                .text("text", "umbral_sourcelink.title")
                .recipes("arcane_workbench/umbral_sourcelink")
                .related("doc_sourcelinks")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "shadowmetal_spell_katana", item("shadowmetal_spell_katana"))
                .text("text", "shadowmetal_spell_katana.title")
                .recipes("apparatus/shadowmetal_spell_katana")
                .related("doc_spellbound_gear")
                .add();
    }

    private static void bases() {
        page(DocumentationRegistry.SOURCE, "thauminite_source", item("thauminite_source_jar"))
                .text("text", "thauminite_source.title")
                .recipes("arcane_workbench/thauminite_source_jar", "arcane_workbench/thauminite_relay")
                .find("thauminite_relay")
                .related("ars_nouveau:source_jar", "ars_nouveau:relay", "doc_thauminite_spell_turret")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "thauminite_spell_turret", item("thauminite_spell_turret"))
                .text("text", "thauminite_spell_turret.title")
                .recipes("arcane_workbench/thauminite_spell_turret")
                .related("ars_nouveau:basic_spell_turret", "doc_source_foci", "doc_thauminite_source")
                .add();
        // The bracelet is made from Source Gem caps, so its recipe and chapter leave with them.
        if (ATFeatures.WAND_PARTS.on()) {
            page(DocumentationRegistry.ITEMS, "source_gem_bracelet", item("source_gem_casting_bracelet"))
                    .text("text", "source_gem_bracelet.title")
                    .recipes("arcane_workbench/source_gem_casting_bracelet")
                    .related("doc_archwood_wands", "doc_source_foci")
                    .add();
        }
        page(DocumentationRegistry.SPELL_CASTING, "revolver_frames", item("revolver_frame_glyph"))
                .text("text", "glyph_frames.title", "overcharge_frame.title").text("frames").text("reload")
                .recipes("infusion/revolver_frame_sigil", "infusion/revolver_frame_glyph", "infusion/revolver_frame_overcharge")
                .find("revolver_frame_sigil", "revolver_frame_overcharge")
                .related("doc_infusion_source")
                .add();

        // The node focus is one of Bases's items with our type on it, so its icon comes from the recipe.
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        level.getRecipeManager().byKey(ArsThaumaturgia.id("infusion/node_focus_sourcebloom")).ifPresent(recipe ->
                new Page(DocumentationRegistry.SOURCE, "sourcebloom_node_focus", recipe.value().getResultItem(level.registryAccess()))
                        .text("text", "sourcebloom_node_focus.title")
                        .recipes("infusion/node_focus_sourcebloom")
                        .related("doc_sourcelinks", "doc_aura_groves", "doc_infusion_source")
                        .add());
    }

    private static void gear() {
        boolean ring = ATFeatures.WAND_PARTS.on();
        if (ATFeatures.THREADS.on()) {
            page(DocumentationRegistry.ARMOR, "threads", item("thread_revealing"))
                    .text("text", "thaumic_threads.title", "warding_threads.title").text(ring, "ring")
                    .recipes("apparatus/thread_revealing", "apparatus/thread_runic_warding", "apparatus/thread_warp_warding",
                            "apparatus/thread_aura_siphoning", "apparatus/ring_dual_resonance")
                    .find("ring_dual_resonance")
                    .related("ars_thaumaturgia:thread_revealing", "ars_thaumaturgia:thread_runic_warding",
                            "ars_thaumaturgia:thread_warp_warding", "ars_thaumaturgia:thread_aura_siphoning", "ars_nouveau:alteration_table")
                    .add();
        } else if (ring) {
            page(DocumentationRegistry.ARMOR, "ring_dual_resonance", item("ring_dual_resonance"))
                    .text("text", "thaumic_threads.title")
                    .recipes("apparatus/ring_dual_resonance")
                    .related("doc_archwood_wands")
                    .add();
        }
        if (ATFeatures.ROBES.on()) {
            page(DocumentationRegistry.ARMOR, "brass_mage_robes", item("brass_mage_circlet"))
                    .text("text", "brass_mage_robes.title")
                    .recipes("arcane_workbench/brass_mage_circlet", "arcane_workbench/brass_mage_robe",
                            "arcane_workbench/brass_mage_leggings", "arcane_workbench/brass_mage_boots")
                    .find("brass_mage_robe", "brass_mage_leggings", "brass_mage_boots")
                    .related("doc_threads", "ars_nouveau:alteration_table")
                    .add();
        }
        if (ATFeatures.WAND_PARTS.on()) {
            page(DocumentationRegistry.ITEMS, "archwood_wands", item("wand_rod_sourcewood"))
                    .text("text", "archwood_wands.title", "sourcewood_wand.title", "sourcewood_staff.title", "source_gem_cap.title").text("caps")
                    .recipes("arcane_workbench/wand_rod_blazing_archwood", "arcane_workbench/wand_rod_cascading_archwood",
                            "arcane_workbench/wand_rod_flourishing_archwood", "arcane_workbench/wand_rod_vexing_archwood",
                            "infusion/wand_rod_sourcewood", "infusion/staff_rod_sourcewood",
                            "arcane_workbench/wand_cap_source_gem_inert", "apparatus/wand_cap_source_gem")
                    .find("wand_rod_blazing_archwood", "wand_rod_cascading_archwood", "wand_rod_flourishing_archwood", "wand_rod_vexing_archwood",
                            "staff_rod_sourcewood", "wand_cap_source_gem_inert", "wand_cap_source_gem")
                    .related("doc_source_foci", "doc_focus_parts", "doc_infusion_source")
                    .add();
        }
    }

    private static void critters() {
        page(DocumentationRegistry.ITEMS, "critter_jars", item("thaumaturge", "brain"))
                .text("text", "critter_jars.title").text("jobs")
                .words(item("ars_nouveau", "mob_jar"))
                .related("ars_nouveau:mob_jar", "doc_critter_helpers")
                .add();
        String[] budding = {"budding_praecantatio_crystal", "budding_aer_crystal", "budding_aqua_crystal", "budding_ignis_crystal",
                "budding_terra_crystal", "budding_ordo_crystal", "budding_perditio_crystal"};
        Page crystals = page(DocumentationRegistry.ITEMS, "budding_crystals", item(budding[0]))
                .text("text", "budding_vis_crystals.title")
                .find(budding).find("praecantatio_crystal_cluster")
                .related("doc_infusion_source", "doc_crystal_essences");
        for (String crystal : budding) crystals.recipes("infusion/" + crystal);
        crystals.add();
        page(DocumentationRegistry.ITEMS, "critter_helpers", item("wixie_crucible_cap"))
                .text("text", "critter_helpers.title").text("wixie")
                .recipes("arcane_workbench/wixie_crucible_cap")
                .words(item("ars_nouveau", "starbuncle_charm"), item("ars_nouveau", "wixie_charm"))
                .related("ars_nouveau:starbuncle_charm", "ars_nouveau:wixie_charm", "doc_thaumic_sifting", "doc_critter_jars")
                .add();
        page(DocumentationRegistry.ITEMS, "thaumic_sifting", item("amber_bearing_sand"))
                .text("text", "thaumic_sifting.title")
                .recipes("arcane_workbench/amber_bearing_sand", "arcane_workbench/eldritch_gravel", "arcane_workbench/ancient_dust")
                .find("eldritch_gravel", "ancient_dust")
                .words(item("ars_nouveau", "alakarkinos_charm"))
                .related("ars_nouveau:alakarkinos_charm", "doc_critter_helpers")
                .add();
    }

    private static void golems() {
        boolean bodies = ATFeatures.GOLEMS.on();
        if (bodies) {
            page(DocumentationRegistry.ITEMS, "sourcewood_golems", item("golem_mage_hat"))
                    .text("text", "sourcewood_golems.title", "archwood_golems.title").text("archwood").text("sourcestone").text("parts")
                    .recipes("arcane_workbench/golem_mage_hat", "arcane_workbench/golem_drygmy_mask")
                    .find("golem_drygmy_mask")
                    .words("golem.addon.ars_thaumaturgia.reagent_core")
                    .related("doc_golem_seals", "doc_sourcestone_bulwark", "ars_nouveau:ritual_brazier")
                    .add();
        }
        if (ATFeatures.GOLEM_SEALS.on()) {
            page(DocumentationRegistry.ITEMS, "golem_seals", item("seal_source_ferry"))
                    .text("text", "source_golem_seals.title")
                    .recipes("crucible/seal_source_ferry", "crucible/seal_ritual")
                    .find("seal_ritual")
                    .related("doc_sourcewood_golems", "ars_nouveau:source_jar", "ars_nouveau:ritual_brazier")
                    .add();
        }
        if (ATFeatures.BULWARK.on()) {
            page(DocumentationRegistry.ITEMS, "sourcestone_bulwark", item("sourcestone_bulwark"))
                    .text("text", bodies ? "archwood_golems.title" : "archwood_golems.title_no_golems")
                    .recipes("arcane_workbench/sourcestone_bulwark")
                    .related("doc_sourcewood_golems", "ars_nouveau:source_jar")
                    .add();
        }
    }

    private static void bosses() {
        if (!ATFeatures.BOSSES.on()) return;
        page(DocumentationRegistry.ITEMS, "archwood_serpent", item("archwood_heart"))
                .text("text", "archwood_serpent.title").text("fight").text("loot")
                .related("doc_serpent_arms", "doc_summons")
                .add();
        page(DocumentationRegistry.ITEMS, "auric_loom_warden", item("loom_frame"))
                .text("text", "auric_loom_warden.title").text("fight").text("loot")
                .recipes("infusion/loom_frame")
                .find("loom_eye")
                .related("doc_loom_arms", "doc_summons", "doc_archwood_serpent")
                .add();
        page(DocumentationRegistry.ITEMS, "runebound_golem", item("empty_golem_body"))
                .text("text", "runebound_golem.title").text("fight").text("loot")
                .recipes("infusion/empty_golem_body")
                .find("golem_fist")
                .related("doc_golem_arms", "doc_summons", "doc_auric_loom_warden")
                .add();
        page(DocumentationRegistry.ITEMS, "unwritten_hierophant", item("blank_page"))
                .text("text", "unwritten_hierophant.title").text("fight").text("loot")
                .related("doc_giant_arms", "doc_summons", "doc_runebound_golem")
                .add();
    }

    private static void bossWeapons() {
        if (!ATFeatures.WEAPONS.on()) return;
        page(DocumentationRegistry.SPELL_CASTING, "spellguard_blade", item("spellguard_blade"))
                .text("text")
                .recipes("apparatus/spellguard_blade")
                .related("doc_spellbound_gear", "doc_golem_arms")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "returning_arms", item("oathbound_spear"))
                .text("text", "returning_arms.title").text("oathbound_spear").text("chakram_a")
                .recipes("infusion/oathbound_spear", "infusion/chakram_a")
                .find("chakram_a")
                .related("doc_serpent_arms", "doc_spellbound_gear", "doc_infusion_source")
                .add();
        if (!ATFeatures.BOSSES.on()) return;
        page(DocumentationRegistry.SPELL_CASTING, "serpent_arms", item("wildroot_bow"))
                .text("text", "serpent_arms.title").text("wildroot_bow").text("lance_b")
                .recipes("infusion/wildroot_bow", "infusion/lance_b")
                .find("lance_b")
                .related("doc_archwood_serpent", "doc_returning_arms", "doc_infusion_source")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "loom_arms", item("prism_flail"))
                .text("text", "loom_arms.title").text("prism_flail").text("threadbinder").text("weavers_shuttle")
                .recipes("infusion/prism_flail", "infusion/threadbinder", "infusion/weavers_shuttle")
                .find("threadbinder", "weavers_shuttle")
                .related("doc_auric_loom_warden", "doc_infusion_source")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "golem_arms", item("golem_lance"))
                .text("text", "golem_arms.title").text("golem_lance").text("source_maul").text("fourfold_glaive")
                .recipes("infusion/golem_lance", "infusion/source_maul", "infusion/fourfold_glaive")
                .find("source_maul", "fourfold_glaive")
                .related("doc_runebound_golem", "doc_infusion_source")
                .add();
        page(DocumentationRegistry.SPELL_CASTING, "giant_arms", item("hierophants_quill"))
                .text("text", "giant_arms.title").text("hierophants_quill").text("manuscript_fan").text("inkwell_blade")
                .recipes("infusion/hierophants_quill", "infusion/manuscript_fan", "infusion/inkwell_blade")
                .find("manuscript_fan", "inkwell_blade")
                .related("doc_unwritten_hierophant", "doc_infusion_source")
                .add();
    }

    // Ars Nouveau makes the glyph and familiar pages itself. This one page holds their infusions, so no creature gets a second page.
    private static void summons() {
        if (!ATFeatures.BOSSES.on() || !ATFeatures.SUMMONS.on()) return;
        // The Tortoise and the Page Scholar are glyphs, so they leave with the glyphs switch.
        boolean glyphs = ATFeatures.GLYPHS.on();
        page(DocumentationRegistry.ITEMS, "summons", item("thaumaturge", "pedestal_arcane"))
                .text("text", glyphs
                        ? new String[]{"stag_summon.title", "floating_rings.title", "tortoise_summon.title", "page_scholar.title", "manuscript_moth.title"}
                        : new String[]{"stag_summon.title", "floating_rings.title", "manuscript_moth.title"})
                .text(glyphs, "glyphs")
                .recipes("infusion/familiar_archwood_stag", "infusion/infusion_rings", "infusion/glyph_summon_tortoise", "infusion/glyph_summon_scholar", "infusion/familiar_manuscript_moth")
                .related("ars_thaumaturgia:familiar_archwood_stag", "ars_thaumaturgia:infusion_rings", "ars_thaumaturgia:glyph_summon_tortoise", "ars_thaumaturgia:glyph_summon_scholar", "ars_thaumaturgia:familiar_manuscript_moth")
                .add();
    }

    private static void rituals(boolean exploration) {
        page(DocumentationRegistry.RITUAL_INDEX, "ritual_candles", item("thaumaturge", "candle_white"))
                .text("text").text(exploration, "exploration")
                .words(item("ars_nouveau", "ritual_brazier"))
                .related("ars_nouveau:ritual_brazier")
                .add();
        page(DocumentationRegistry.RITUAL_INDEX, "thaumic_summoning", item("thaumaturge", "tainted_goo"))
                .text("text", "dark_summoning.title").text("addons")
                .words(item("ars_nouveau", "ritual_animal_summon"))
                .related("ars_nouveau:ritual_animal_summon", "doc_ritual_candles")
                .add();
    }

    /** Ars's own entries exist by now, so the threads get their recipes and the links between entries go in. */
    public static void onDocumentationDone(ReloadDocumentationEvent.Post event) {
        for (String thread : List.of("thread_revealing", "thread_runic_warding", "thread_warp_warding", "thread_aura_siphoning")) {
            DocEntry entry = DocumentationRegistry.getEntry(ArsThaumaturgia.id(thread));
            if (entry == null) continue;
            entry.addPages(ThaumRecipePage.pages(ArsThaumaturgia.id("apparatus/" + thread)));
            relate(entry, List.of(ArsThaumaturgia.id("doc_threads")));
        }
        DocEntry infuse = DocumentationRegistry.getEntry(ArsThaumaturgia.id("glyph_infuse_aspect"));
        if (infuse != null) relate(infuse, List.of(ArsThaumaturgia.id("doc_infuse_aspect")));
        RELATED.forEach((id, others) -> {
            DocEntry entry = DocumentationRegistry.getEntry(id);
            if (entry != null) relate(entry, others);
        });
    }

    private static void relate(DocEntry entry, List<ResourceLocation> others) {
        List<ResourceLocation> known = others.stream().filter(id -> DocumentationRegistry.getEntry(id) != null).toList();
        if (!known.isEmpty()) entry.withRelations(known);
    }
}
