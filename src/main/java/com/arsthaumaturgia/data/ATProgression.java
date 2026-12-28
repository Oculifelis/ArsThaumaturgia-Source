package com.arsthaumaturgia.data;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a player has to reach in both mods.
 *
 * <p>{@code ars_thaumaturgia/milestones/<name>.json} ties a hidden research entry to Ars Nouveau advancements. Any one of
 * the listed advancements is enough.
 *
 * <p>{@code ars_thaumaturgia/research_gates/<kind>.json} maps an item, glyph, ritual tablet, enchantment or recipe to
 * the chapter it waits for. {@code summoning} and {@code imbuement} take recipe ids. A pack only lists what it changes, and {@code null} takes a gate away.
 */
public final class ATProgression {
    public record Milestone(ResourceLocation research, List<ResourceLocation> advancements) {}

    public static final String APPARATUS = "apparatus";
    /** Enchantments put on by the Osmotic Enchanter. */
    public static final String ENCHANTMENTS = "enchantments";
    public static final String FOCI = "foci";
    public static final String GLYPHS = "glyphs";
    /** Imbuement Chamber recipes. */
    public static final String IMBUEMENT = "imbuement";
    public static final String RITUALS = "rituals";
    /** Recipes of the Ritual of Summon Animals. */
    public static final String SUMMONING = "summoning";

    public static final DataTable<Milestone> MILESTONES = DataTables
            .register(ArsThaumaturgia.id("milestones"), "ars_thaumaturgia/milestones", ATProgression::milestone)
            .synced().builtins(ATProgression::defaultMilestones);

    public static final DataTable<Map<ResourceLocation, ResourceLocation>> GATES = DataTables
            .register(ArsThaumaturgia.id("research_gates"), "ars_thaumaturgia/research_gates", ATProgression::gates)
            .synced().builtins(ATProgression::defaultGates);

    private ATProgression() {}

    public static void bootstrap() {}

    /** The chapter this thing waits for, if it waits for one. A file of the same name in another namespace adds to ours. */
    public static Optional<ResourceLocation> chapterFor(String kind, ResourceLocation thing) {
        for (var file : GATES.entries().entrySet()) {
            if (!file.getKey().getPath().equals(kind)) continue;
            ResourceLocation chapter = file.getValue().get(thing);
            if (chapter != null) return Optional.of(chapter);
        }
        return Optional.empty();
    }

    private static Milestone milestone(JsonObject json) {
        ResourceLocation research = ResourceLocation.parse(json.get("research").getAsString());
        List<ResourceLocation> advancements = new ArrayList<>();
        if (json.has("advancements")) {
            for (JsonElement id : json.getAsJsonArray("advancements")) advancements.add(ResourceLocation.parse(id.getAsString()));
        }
        return new Milestone(research, List.copyOf(advancements));
    }

    private static Map<ResourceLocation, ResourceLocation> gates(JsonObject json) {
        Map<ResourceLocation, ResourceLocation> gates = new HashMap<>();
        for (var entry : json.entrySet()) {
            if (entry.getValue().isJsonNull()) continue;
            ResourceLocation thing = ResourceLocation.tryParse(entry.getKey());
            ResourceLocation chapter = entry.getValue() instanceof JsonPrimitive text ? ResourceLocation.tryParse(text.getAsString()) : null;
            if (thing == null || chapter == null) {
                ArsThaumaturgia.LOGGER.warn("Research gate {} -> {} is not a pair of ids and was left out", entry.getKey(), entry.getValue());
                continue;
            }
            gates.put(thing, chapter);
        }
        return Map.copyOf(gates);
    }

    private static Map<ResourceLocation, JsonObject> defaultMilestones() {
        Map<ResourceLocation, JsonObject> out = new LinkedHashMap<>();
        milestone(out, "archmage_spell_book", "archmage_spell_book");
        milestone(out, "basic_spell_turret", "basic_spell_turret");
        milestone(out, "containment_jar", "mob_jar");
        milestone(out, "drygmy_charm", "drygmy_charm");
        milestone(out, "enchanting_apparatus", "enchanting_apparatus");
        milestone(out, "familiar", "familiar");
        milestone(out, "mage_spell_book", "apprentice_spell_book");
        milestone(out, "magebloom", "magebloom_crop");
        milestone(out, "novice_spell_book", "novice_spell_book");
        milestone(out, "ritual_brazier", "ritual_brazier");
        milestone(out, "source_jar", "source_jar");
        milestone(out, "spell_prism", "spell_prism");
        milestone(out, "starbuncle_charm", "starby_charm");
        milestone(out, "wilden_tribute", "wilden_tribute");
        milestone(out, "wixie_charm", "wixie_charm");
        for (String boss : new String[] {"archwood_serpent", "auric_loom_warden", "runebound_golem", "unwritten_hierophant"}) milestone(out, boss, ArsThaumaturgia.id(boss));
        return out;
    }

    private static void milestone(Map<ResourceLocation, JsonObject> out, String name, String advancement) {
        milestone(out, name, ResourceLocation.fromNamespaceAndPath("ars_nouveau", advancement));
    }

    private static void milestone(Map<ResourceLocation, JsonObject> out, String name, ResourceLocation advancement) {
        JsonObject json = new JsonObject();
        json.addProperty("research", ArsThaumaturgia.id("milestone_" + name).toString());
        JsonArray list = new JsonArray();
        list.add(advancement.toString());
        json.add("advancements", list);
        out.put(ArsThaumaturgia.id(name), json);
    }

    private static Map<ResourceLocation, JsonObject> defaultGates() {
        Map<ResourceLocation, JsonObject> out = new LinkedHashMap<>();
        gate(out, APPARATUS, "adept_source_focus", "source_focus_adept");
        gate(out, APPARATUS, "source_gem_cap", "wand_cap_source_gem");
        gate(out, APPARATUS, "thaumic_threads", "ring_dual_resonance", "thread_aura_siphoning", "thread_revealing");
        gate(out, APPARATUS, "warding_threads", "thread_runic_warding", "thread_warp_warding");
        gate(out, APPARATUS, "shadowmetal_spell_katana", "shadowmetal_spell_katana");
        gate(out, FOCI, "source_foci", "source_focus_novice");
        gate(out, FOCI, "adept_source_focus", "source_focus_adept");
        gate(out, FOCI, "archmage_source_focus", "source_focus_archmage");
        gate(out, GLYPHS, "crossover_glyphs", "glyph_aspectize", "glyph_seal_command");
        gate(out, GLYPHS, "crossover_glyphs_2", "glyph_essentia_siphon", "glyph_flux_lance", "glyph_infuse_aspect", "glyph_purify_aura", "glyph_runic_ward", "glyph_summon_wisp", "glyph_vis_tapped");
        gate(out, GLYPHS, "crossover_glyphs_3", "glyph_warped");
        gate(out, GLYPHS, "tortoise_summon", "glyph_summon_tortoise");
        gate(out, GLYPHS, "page_scholar", "glyph_summon_scholar");
        gate(out, RITUALS, "thaumic_rituals", "ritual_eldritch_scrying", "ritual_warp_soothing");
        gate(out, RITUALS, "flux_cleansing", "ritual_flux_cleansing");
        gate(out, RITUALS, "archwood_serpent", "archwood_serpent");
        gate(out, RITUALS, "runebound_golem", "runebound_golem");
        gate(out, SUMMONING, "dark_summoning", "summon_ritual/taint", "summon_ritual/crimson_cult", "summon_ritual/crimson_concilium", "summon_ritual/crimson_gunners");
        gate(out, IMBUEMENT, "crystal_essences", "imbuement/air_essence_from_crystal", "imbuement/earth_essence_from_crystal",
                "imbuement/fire_essence_from_crystal", "imbuement/water_essence_from_crystal");
        gate(out, ENCHANTMENTS, "spell_book_enchantments", "deep_reserve", "wellspring");
        return out;
    }

    private static void gate(Map<ResourceLocation, JsonObject> out, String kind, String chapter, String... things) {
        JsonObject json = out.computeIfAbsent(ArsThaumaturgia.id(kind), k -> new JsonObject());
        for (String thing : things) json.addProperty(ArsThaumaturgia.id(thing).toString(), ArsThaumaturgia.id(chapter).toString());
    }
}
