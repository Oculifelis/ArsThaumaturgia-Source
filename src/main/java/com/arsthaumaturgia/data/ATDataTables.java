package com.arsthaumaturgia.data;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Data-driven crossover tables loaded through Fundamentum's synced DataTable registry.
 */
public final class ATDataTables {
    public record AspectSourceValue(ResourceLocation aspect, int source, float flux) {}

    public record VisCondenserConfig(int sourcePerVis, int maxCentivisPerSecond, int jarSearchRange, int workbenchRange) {
        public static final VisCondenserConfig DEFAULT = new VisCondenserConfig(100, 200, 6, 8);
    }

    public record ArsFocusPricing(double visPerMana, float minVisCost, int tier1MaxGlyphs, int tier2MaxGlyphs, int tier3MaxGlyphs, float wrappedCostMultiplier) {
        public static final ArsFocusPricing DEFAULT = new ArsFocusPricing(0.04, 1.0f, 6, 8, 10, 1.25f);

        public int maxGlyphsForTier(int tier) {
            return switch (tier) {
                case 1 -> tier1MaxGlyphs;
                case 2 -> tier2MaxGlyphs;
                default -> tier3MaxGlyphs;
            };
        }
    }

    /** Source an infusion recipe costs on top of its Essentia. Zero means no Source cost. */
    public record InfusionSourceCost(ResourceLocation recipe, int source) {}

    /** What Infuse Aspect gives for an aspect: a mob effect (or none) and optional seconds of fire. */
    public record InfuseAspectEffect(ResourceLocation aspect, ResourceLocation effect, int durationTicks, int amplifier, int igniteSeconds) {}

    /** Stats for one Brass Mage Robes piece: armour, toughness, Ars max mana and regen, and the spell cost discount. */
    public record MageRobeStats(ResourceLocation item, int armor, float toughness, int maxMana, int manaRegen, int discount) {}

    public record PrismAspectEffect(ResourceLocation aspect, String effect, int durationTicks, int amplifier, float bonusDamage) {}

    public static final DataTable<AspectSourceValue> ASPECT_SOURCE_VALUES = DataTables
            .register(ArsThaumaturgia.id("aspect_source_values"), "ars_thaumaturgia/aspect_source_values", ATDataTables::decodeAspectValue)
            .keyField("aspect")
            .synced()
            .builtins(ATDataTables::defaultAspectValues);

    public static final DataTable<VisCondenserConfig> VIS_CONDENSER = DataTables
            .register(ArsThaumaturgia.id("vis_condenser"), "ars_thaumaturgia/vis_condenser", ATDataTables::decodeCondenserConfig)
            .synced()
            .builtins(ATDataTables::defaultCondenserConfig);

    public static final DataTable<ArsFocusPricing> ARS_FOCUS_PRICING = DataTables
            .register(ArsThaumaturgia.id("ars_focus_pricing"), "ars_thaumaturgia/ars_focus_pricing", ATDataTables::decodeFocusPricing)
            .synced()
            .builtins(ATDataTables::defaultFocusPricing);

    public static final DataTable<PrismAspectEffect> PRISM_ASPECTS = DataTables
            .register(ArsThaumaturgia.id("prism_aspects"), "ars_thaumaturgia/prism_aspects", ATDataTables::decodePrismAspect)
            .keyField("aspect")
            .synced()
            .builtins(ATDataTables::defaultPrismAspects);

    public static final DataTable<InfuseAspectEffect> INFUSE_ASPECT = DataTables
            .register(ArsThaumaturgia.id("infuse_aspect"), "ars_thaumaturgia/infuse_aspect", ATDataTables::decodeInfuseAspect)
            .keyField("aspect")
            .synced()
            .builtins(ATDataTables::defaultInfuseAspect);

    public static final DataTable<InfusionSourceCost> INFUSION_SOURCE = DataTables
            .register(ArsThaumaturgia.id("infusion_source"), "ars_thaumaturgia/infusion_source", ATDataTables::decodeInfusionSource)
            .keyField("recipe")
            .synced()
            .builtins(ATDataTables::defaultInfusionSource);

    public static final DataTable<MageRobeStats> MAGE_ROBES = DataTables
            .register(ArsThaumaturgia.id("mage_robes"), "ars_thaumaturgia/mage_robes", ATDataTables::decodeMageRobe)
            .keyField("item")
            .synced()
            .builtins(ATDataTables::defaultMageRobes);

    private static MageRobeStats decodeMageRobe(JsonObject obj) {
        ResourceLocation item = ResourceLocation.parse(obj.get("item").getAsString());
        int armor = obj.has("armor") ? Math.max(0, obj.get("armor").getAsInt()) : 0;
        float toughness = obj.has("toughness") ? Math.max(0.0f, obj.get("toughness").getAsFloat()) : 0.0f;
        int mana = obj.has("max_mana") ? Math.max(0, obj.get("max_mana").getAsInt()) : 0;
        int regen = obj.has("mana_regen") ? Math.max(0, obj.get("mana_regen").getAsInt()) : 0;
        int discount = obj.has("discount") ? Math.max(0, obj.get("discount").getAsInt()) : 0;
        return new MageRobeStats(item, armor, toughness, mana, regen, discount);
    }

    /** Built-in stats, matching the JSON files shipped in data/ars_thaumaturgia/ars_thaumaturgia/mage_robes. */
    private static Map<ResourceLocation, JsonObject> defaultMageRobes() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();
        putMageRobe(map, "brass_mage_circlet", 2);
        putMageRobe(map, "brass_mage_robe", 5);
        putMageRobe(map, "brass_mage_leggings", 4);
        putMageRobe(map, "brass_mage_boots", 1);
        return map;
    }

    private static void putMageRobe(Map<ResourceLocation, JsonObject> map, String item, int armor) {
        ResourceLocation id = ArsThaumaturgia.id(item);
        JsonObject o = new JsonObject();
        o.addProperty("item", id.toString());
        o.addProperty("armor", armor);
        o.addProperty("toughness", 0);
        o.addProperty("max_mana", 30);
        o.addProperty("mana_regen", 1);
        o.addProperty("discount", 2);
        map.put(id, o);
    }

    public static MageRobeStats mageRobe(ResourceLocation itemId) {
        return MAGE_ROBES.get(itemId);
    }

    private static InfusionSourceCost decodeInfusionSource(JsonObject obj) {
        ResourceLocation recipe = ResourceLocation.parse(obj.get("recipe").getAsString());
        int source = obj.has("source") ? Math.max(0, obj.get("source").getAsInt()) : 0;
        return new InfusionSourceCost(recipe, source);
    }

    /** Built-in costs, matching the JSON files shipped in data/ars_thaumaturgia/ars_thaumaturgia/infusion_source. */
    private static Map<ResourceLocation, JsonObject> defaultInfusionSource() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();
        for (String aspect : new String[]{"aer", "aqua", "ignis", "ordo", "perditio", "praecantatio", "terra"}) {
            putInfusionSource(map, "budding_" + aspect + "_crystal", 1500);
        }
        putInfusionSource(map, "wand_rod_sourcewood", 2500);
        putInfusionSource(map, "hex_prism_upgrade", 5000);
        putInfusionSource(map, "source_focus_archmage", 10000);
        putInfusionSource(map, "spell_whip", 2500);
        putInfusionSource(map, "sourcewood_lance", 3000);
        putInfusionSource(map, "void_chakram", 4000);
        putInfusionSource(map, "staff_rod_sourcewood", 16000);
        return map;
    }

    private static void putInfusionSource(Map<ResourceLocation, JsonObject> map, String recipe, int source) {
        ResourceLocation id = ArsThaumaturgia.id("infusion/" + recipe);
        JsonObject o = new JsonObject();
        o.addProperty("recipe", id.toString());
        o.addProperty("source", source);
        map.put(id, o);
    }

    /** Base Source cost of an infusion recipe from the data table, before the config multiplier. */
    public static int infusionSourceCost(ResourceLocation recipeId) {
        InfusionSourceCost cost = INFUSION_SOURCE.get(recipeId);
        return cost != null ? cost.source() : 0;
    }

    private static AspectSourceValue decodeAspectValue(JsonObject obj) {
        ResourceLocation aspect = ResourceLocation.parse(obj.get("aspect").getAsString());
        int source = obj.has("source") ? Math.max(1, obj.get("source").getAsInt()) : 30;
        float flux = obj.has("flux") ? Math.max(0.0f, obj.get("flux").getAsFloat()) : 0.0f;
        return new AspectSourceValue(aspect, source, flux);
    }

    private static VisCondenserConfig decodeCondenserConfig(JsonObject obj) {
        int sourcePerVis = obj.has("source_per_vis") ? Math.max(10, obj.get("source_per_vis").getAsInt()) : 100;
        int maxCvis = obj.has("max_centivis_per_second") ? Math.max(10, obj.get("max_centivis_per_second").getAsInt()) : 200;
        int jarRange = obj.has("jar_search_range") ? Math.max(1, Math.min(16, obj.get("jar_search_range").getAsInt())) : 6;
        int wbRange = obj.has("workbench_range") ? Math.max(1, Math.min(16, obj.get("workbench_range").getAsInt())) : 8;
        return new VisCondenserConfig(sourcePerVis, maxCvis, jarRange, wbRange);
    }

    private static ArsFocusPricing decodeFocusPricing(JsonObject obj) {
        double visPerMana = obj.has("vis_per_mana") ? Math.max(0.005, obj.get("vis_per_mana").getAsDouble()) : 0.04;
        float minVis = obj.has("min_vis_cost") ? Math.max(0.1f, obj.get("min_vis_cost").getAsFloat()) : 1.0f;
        int t1 = obj.has("tier1_max_glyphs") ? Math.max(1, obj.get("tier1_max_glyphs").getAsInt()) : 6;
        int t2 = obj.has("tier2_max_glyphs") ? Math.max(t1, obj.get("tier2_max_glyphs").getAsInt()) : 8;
        int t3 = obj.has("tier3_max_glyphs") ? Math.max(t2, obj.get("tier3_max_glyphs").getAsInt()) : 10;
        float wrapMult = obj.has("wrapped_cost_multiplier") ? Math.max(1.0f, obj.get("wrapped_cost_multiplier").getAsFloat()) : 1.25f;
        return new ArsFocusPricing(visPerMana, minVis, t1, t2, t3, wrapMult);
    }

    private static InfuseAspectEffect decodeInfuseAspect(JsonObject obj) {
        ResourceLocation aspect = ResourceLocation.parse(obj.get("aspect").getAsString());
        ResourceLocation effect = obj.has("effect") ? ResourceLocation.parse(obj.get("effect").getAsString()) : null;
        int dur = obj.has("duration_ticks") ? Math.max(20, obj.get("duration_ticks").getAsInt()) : 200;
        int amp = obj.has("amplifier") ? Math.max(0, obj.get("amplifier").getAsInt()) : 0;
        int fire = obj.has("ignite_seconds") ? Math.max(0, obj.get("ignite_seconds").getAsInt()) : 0;
        return new InfuseAspectEffect(aspect, effect, dur, amp, fire);
    }

    /** Built-in Infuse Aspect table, matching the JSON files in data/ars_thaumaturgia/ars_thaumaturgia/infuse_aspect. */
    private static Map<ResourceLocation, JsonObject> defaultInfuseAspect() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();
        for (String[] row : INFUSE_ASPECT_DEFAULTS) {
            JsonObject o = new JsonObject();
            o.addProperty("aspect", "thaumaturge:" + row[0]);
            if (!row[1].isEmpty()) o.addProperty("effect", row[1]);
            o.addProperty("duration_ticks", Integer.parseInt(row[2]));
            o.addProperty("amplifier", Integer.parseInt(row[3]));
            if (!row[4].equals("0")) o.addProperty("ignite_seconds", Integer.parseInt(row[4]));
            map.put(ResourceLocation.parse("thaumaturge:" + row[0]), o);
        }
        return map;
    }

    /** aspect, mob effect, ticks, amplifier, seconds of fire. */
    public static final String[][] INFUSE_ASPECT_DEFAULTS = {
            {"aer", "minecraft:speed", "200", "0", "0"},
            {"ignis", "", "20", "0", "4"},
            {"aqua", "minecraft:water_breathing", "400", "0", "0"},
            {"terra", "minecraft:resistance", "200", "0", "0"},
            {"ordo", "minecraft:absorption", "300", "0", "0"},
            {"perditio", "minecraft:weakness", "160", "0", "0"},
            {"victus", "minecraft:regeneration", "120", "0", "0"},
            {"mortuus", "minecraft:wither", "100", "0", "0"},
            {"lux", "minecraft:glowing", "300", "0", "0"},
            {"tenebrae", "minecraft:blindness", "100", "0", "0"},
            {"motus", "minecraft:jump_boost", "200", "0", "0"},
            {"gelum", "minecraft:slowness", "120", "1", "0"},
            {"volatus", "minecraft:slow_falling", "200", "0", "0"},
            {"potentia", "minecraft:strength", "160", "0", "0"},
            {"sensus", "minecraft:night_vision", "400", "0", "0"},
            {"vacuos", "minecraft:hunger", "200", "0", "0"},
            {"alienis", "minecraft:levitation", "40", "0", "0"},
            {"vitium", "minecraft:nausea", "160", "0", "0"},
            {"spiritus", "minecraft:invisibility", "200", "0", "0"},
            {"metallum", "minecraft:haste", "200", "0", "0"},
            {"bestia", "minecraft:strength", "100", "0", "0"},
            {"herba", "minecraft:saturation", "20", "0", "0"},
    };

    public static InfuseAspectEffect infuseEffect(ResourceLocation aspectId) {
        return INFUSE_ASPECT.get(aspectId);
    }

    private static PrismAspectEffect decodePrismAspect(JsonObject obj) {
        ResourceLocation aspect = ResourceLocation.parse(obj.get("aspect").getAsString());
        String effect = obj.has("effect") ? obj.get("effect").getAsString() : "ignite";
        int dur = obj.has("duration_ticks") ? Math.max(20, obj.get("duration_ticks").getAsInt()) : 80;
        int amp = obj.has("amplifier") ? Math.max(0, obj.get("amplifier").getAsInt()) : 0;
        float dmg = obj.has("bonus_damage") ? Math.max(0.0f, obj.get("bonus_damage").getAsFloat()) : 0.0f;
        return new PrismAspectEffect(aspect, effect, dur, amp, dmg);
    }

    private static Map<ResourceLocation, JsonObject> defaultAspectValues() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();
        putAspect(map, "thaumaturge:aer", 30, 0.0f);
        putAspect(map, "thaumaturge:terra", 30, 0.0f);
        putAspect(map, "thaumaturge:ignis", 35, 0.0f);
        putAspect(map, "thaumaturge:aqua", 30, 0.0f);
        putAspect(map, "thaumaturge:ordo", 35, 0.0f);
        putAspect(map, "thaumaturge:perditio", 35, 0.05f);
        putAspect(map, "thaumaturge:praecantatio", 160, 0.0f);
        putAspect(map, "thaumaturge:potentia", 140, 0.0f);
        putAspect(map, "thaumaturge:auram", 180, 0.0f);
        putAspect(map, "thaumaturge:alkimia", 130, 0.0f);
        putAspect(map, "thaumaturge:vitium", 280, 0.35f);
        return map;
    }

    private static void putAspect(Map<ResourceLocation, JsonObject> map, String aspectId, int source, float flux) {
        JsonObject o = new JsonObject();
        o.addProperty("aspect", aspectId);
        o.addProperty("source", source);
        o.addProperty("flux", flux);
        map.put(ResourceLocation.parse(aspectId), o);
    }

    private static Map<ResourceLocation, JsonObject> defaultCondenserConfig() {
        JsonObject o = new JsonObject();
        o.addProperty("source_per_vis", 100);
        o.addProperty("max_centivis_per_second", 200);
        o.addProperty("jar_search_range", 6);
        o.addProperty("workbench_range", 8);
        return Map.of(ArsThaumaturgia.id("defaults"), o);
    }

    private static Map<ResourceLocation, JsonObject> defaultFocusPricing() {
        JsonObject o = new JsonObject();
        o.addProperty("vis_per_mana", 0.04);
        o.addProperty("min_vis_cost", 1.0);
        o.addProperty("tier1_max_glyphs", 6);
        o.addProperty("tier2_max_glyphs", 8);
        o.addProperty("tier3_max_glyphs", 10);
        o.addProperty("wrapped_cost_multiplier", 1.25);
        return Map.of(ArsThaumaturgia.id("defaults"), o);
    }

    private static Map<ResourceLocation, JsonObject> defaultPrismAspects() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();
        putPrism(map, "thaumaturge:ignis", "ignite", 100, 0, 2.0f);
        putPrism(map, "thaumaturge:gelum", "chill", 100, 1, 1.5f);
        putPrism(map, "thaumaturge:perditio", "shred", 100, 1, 2.0f);
        putPrism(map, "thaumaturge:victus", "heal", 80, 0, 0.0f);
        putPrism(map, "thaumaturge:motus", "accelerate", 60, 0, 0.0f);
        putPrism(map, "thaumaturge:vacuos", "pull", 60, 0, 0.0f);
        putPrism(map, "thaumaturge:vitium", "flux_phage", 120, 1, 3.0f);
        putPrism(map, "thaumaturge:lux", "glow", 200, 0, 0.0f);
        return map;
    }

    private static void putPrism(Map<ResourceLocation, JsonObject> map, String aspectId, String effect, int dur, int amp, float dmg) {
        JsonObject o = new JsonObject();
        o.addProperty("aspect", aspectId);
        o.addProperty("effect", effect);
        o.addProperty("duration_ticks", dur);
        o.addProperty("amplifier", amp);
        o.addProperty("bonus_damage", dmg);
        map.put(ResourceLocation.parse(aspectId), o);
    }

    public static AspectSourceValue aspectValue(ResourceLocation aspectId) {
        AspectSourceValue val = ASPECT_SOURCE_VALUES.get(aspectId);
        return val != null ? val : new AspectSourceValue(aspectId, 45, 0.0f);
    }

    public static VisCondenserConfig condenserConfig() {
        VisCondenserConfig cfg = VIS_CONDENSER.get(ArsThaumaturgia.id("defaults"));
        return cfg != null ? cfg : VisCondenserConfig.DEFAULT;
    }

    public static ArsFocusPricing focusPricing() {
        ArsFocusPricing cfg = ARS_FOCUS_PRICING.get(ArsThaumaturgia.id("defaults"));
        return cfg != null ? cfg : ArsFocusPricing.DEFAULT;
    }

    public static PrismAspectEffect prismEffect(ResourceLocation aspectId) {
        return PRISM_ASPECTS.get(aspectId);
    }

    public static void bootstrap() {
        // Triggers static DataTable registration during mod construction.
    }

    private ATDataTables() {}
}
