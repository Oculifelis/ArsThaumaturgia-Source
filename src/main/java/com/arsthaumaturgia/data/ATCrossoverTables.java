package com.arsthaumaturgia.data;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Numbers for the crossover content, one file per feature in {@code ars_thaumaturgia/crossover/<feature>.json}.
 * Every value has a built-in below, so a pack only lists what it changes. A {@code null} takes a built-in item, crystal or
 * trigger away.
 *
 * <p>Values are checked once per load: a number outside its limits is moved to the nearest limit, and a value of the
 * wrong kind is left out and logged, so the rest of the file still counts.
 */
public final class ATCrossoverTables {
    /** Checks one value of a file. Returns null when the value is unusable and the default should stand. */
    private interface Rule {
        JsonElement check(String where, JsonElement value);
    }

    private static final Map<String, Map<String, Rule>> RULES = new HashMap<>();

    static {
        rule("exploration", "thread_tiers", whole(1, 3));

        rule("revolver_frames", "source_reload_share", number(0, 1));
        rule("revolver_frames", "source_per_aversio", number(0, 100000));
        rule("revolver_frames", "source_reload_range", whole(0, 32));
        rule("revolver_frames", "overcharge_full_fraction", number(0, 1));
        rule("revolver_frames", "overcharge_mana_cost", number(0, 100000));
        rule("revolver_frames", "sigil_bonus", number(0, 100));
        rule("revolver_frames", "sigil_mark_ticks", whole(0, 72000));
        rule("revolver_frames", "glyph_every", whole(1, 1000));
        rule("revolver_frames", "glyph_ticks", whole(0, 72000));
        rule("revolver_frames", "glyph_knockback", number(0, 10));
        rule("revolver_frames", "glyph_harm", number(0, 1000));
        rule("revolver_frames", "glyphs", words());

        rule("ritual_candles", "radius", whole(0, 16));
        rule("ritual_candles", "max_candles", whole(0, 64));
        rule("ritual_candles", "discount_per_candle", number(0, 0.9));
        rule("ritual_candles", "range_per_candle", whole(0, 16));

        rule("soul_siphon", "interval", whole(20, 72000));
        rule("soul_siphon", "source_cost", whole(0, 100000));
        rule("soul_siphon", "range", whole(0, 16));
        rule("soul_siphon", "mobs", byId(words()));

        rule("sourcebloom", "radius", whole(1, 16));
        rule("sourcebloom", "multiplier", number(0, 100));

        rule("spellbound_gear", "triggers", byId(ATCrossoverTables::word));
        rule("spellbound_gear", "land_min_fall", number(0, 1000));
        rule("spellbound_gear", "ahead_reach", number(0, 16));
        rule("spellbound_gear", "mana_per_vis", number(1, 100000));
        rule("spellbound_gear", "cooldown", whole(0, 72000));

        rule("tainted", "katana_flux", number(0, 100));

        rule("thauminite", "jar_capacity", whole(1000, 100000000));
        rule("thauminite", "relay_range", whole(1, 256));
        rule("thauminite", "relay_transfer", whole(1, 1000000));
        rule("thauminite", "turret_shots", whole(1, 64));
        rule("thauminite", "turret_delay", whole(1, 1200));
        rule("thauminite", "turret_cost_divisor", whole(1, 1000));
        rule("thauminite", "mana_per_vis", whole(1, 100000));

        rule("tinkerer", "infused_crop_source", whole(0, 100000));
        rule("tinkerer", "sapling_growth_multiplier", number(0, 100));

        rule("umbral_sourcelink", "interval", whole(1, 72000));
        rule("umbral_sourcelink", "range", whole(0, 16));
        rule("umbral_sourcelink", "items", byId(whole(0, 100000)));
        rule("umbral_sourcelink", "crystals", byId(whole(0, 100000)));
        rule("umbral_sourcelink", "block_tags", tags());
        rule("umbral_sourcelink", "source_per_block", whole(0, 100000));
        rule("umbral_sourcelink", "block_tries", whole(0, 64));

        rule("volcanic_feeders", "radius", whole(0, 16));
        rule("volcanic_feeders", "max_feeders", whole(0, 64));
        rule("volcanic_feeders", "interval", whole(1, 72000));
        rule("volcanic_feeders", "source_per_feeder", whole(0, 100000));
        rule("volcanic_feeders", "lava_per_feeder", whole(1, 100000));
    }

    /** Candles may add at most this many blocks to a brazier's Source range, since Ars searches every block in it. */
    private static final int MAX_CANDLE_RANGE = 16;

    /** The checked files by feature, rebuilt on every load. */
    private static volatile Map<String, JsonObject> checked = Map.of();

    public static final DataTable<JsonObject> TABLE = DataTables
            .register(ArsThaumaturgia.id("crossover"), "ars_thaumaturgia/crossover", o -> o)
            .synced()
            .builtins(ATCrossoverTables::defaults)
            .onLoad(ATCrossoverTables::check);

    private ATCrossoverTables() {}

    public static void bootstrap() {}

    /** Built-in values, matching the JSON files shipped in data/ars_thaumaturgia/ars_thaumaturgia/crossover. */
    private static Map<ResourceLocation, JsonObject> defaults() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();
        put(map, "exploration", """
                        {"thread_tiers": 3}""");
        put(map, "revolver_frames", """
                        {"source_reload_share": 0.5, "source_per_aversio": 200, "source_reload_range": 6,
                         "overcharge_full_fraction": 0.5, "overcharge_mana_cost": 40,
                         "sigil_bonus": 0.5, "sigil_mark_ticks": 200, "glyph_every": 2, "glyph_ticks": 60,
                         "glyph_knockback": 1.2, "glyph_harm": 4.0,
                         "glyphs": ["ignite", "freeze", "snare", "knockback", "gravity", "harm"]}""");
        put(map, "ritual_candles", """
                        {"radius": 3, "max_candles": 8, "discount_per_candle": 0.05, "range_per_candle": 1}""");
        put(map, "soul_siphon", """
                        {"interval": 600, "source_cost": 200, "range": 6, "mobs": {}}""");
        put(map, "sourcebloom", """
                        {"radius": 8, "multiplier": 2.0}""");
        put(map, "spellbound_gear", """
                        {"triggers": {"thaumaturge:traveller_boots": "land",
                             "thaumaturgicexploration:meteor_boots": "smash_land",
                             "thaumaturgicexploration:comet_boots": "full_sprint",
                             "ars_thaumaturgia:shadowmetal_spell_katana": "hit",
                             "ars_thaumaturgia:wildroot_bow": "fourth_arrow", "ars_thaumaturgia:prism_flail": "hit",
                             "ars_thaumaturgia:threadbinder": "crack", "ars_thaumaturgia:weavers_shuttle": "hit",
                             "ars_thaumaturgia:golem_lance": "hit", "ars_thaumaturgia:source_maul": "slam",
                             "ars_thaumaturgia:fourfold_glaive": "fourth_swing", "ars_thaumaturgia:spellguard_blade": "circle", "ars_thaumaturgia:hierophants_quill": "line",
                             "ars_thaumaturgia:manuscript_fan": "fan_close", "ars_thaumaturgia:inkwell_blade": "exit_pool",
                             "ars_thaumaturgia:spell_whip": "crack", "ars_thaumaturgia:oathbound_spear": "hit",
                             "ars_thaumaturgia:chakram_a": "throw", "ars_thaumaturgia:lance_b": "thorns"},
                         "land_min_fall": 4.0, "ahead_reach": 4.0, "mana_per_vis": 25.0, "cooldown": 20}""");
        put(map, "tainted", """
                        {"katana_flux": 0.5}""");
        put(map, "thauminite", """
                        {"jar_capacity": 40000, "relay_range": 60, "relay_transfer": 3000, "turret_shots": 2,
                         "turret_delay": 11, "turret_cost_divisor": 2, "mana_per_vis": 25}""");
        put(map, "tinkerer", """
                        {"infused_crop_source": 30, "sapling_growth_multiplier": 3.0}""");
        put(map, "umbral_sourcelink", """
                        {"interval": 20, "range": 4,
                         "items": {"taintedmagic:fluxed_shard": 4, "taintedmagic:warped_shard": 28},
                         "crystals": {"thaumaturge:vitium": 4, "thaumaturge:alienis": 28},
                         "block_tags": ["thaumaturge:taint_blocks"], "source_per_block": 40, "block_tries": 8}""");
        put(map, "volcanic_feeders", """
                        {"radius": 2, "max_feeders": 4, "interval": 100, "source_per_feeder": 50, "lava_per_feeder": 40}""");
        return map;
    }

    private static void put(Map<ResourceLocation, JsonObject> map, String feature, String json) {
        map.put(ArsThaumaturgia.id(feature), JsonParser.parseString(json).getAsJsonObject());
    }

    private static void check(DataTable<JsonObject> table) {
        Map<String, JsonObject> out = new HashMap<>();
        table.entries().forEach((id, file) -> {
            Map<String, Rule> rules = id.getNamespace().equals(ArsThaumaturgia.MODID) ? RULES.get(id.getPath()) : null;
            if (rules == null) {
                ArsThaumaturgia.LOGGER.warn("crossover file {} matches no feature and is ignored. Use the same file path as the mod's own file", id);
                return;
            }
            JsonObject clean = new JsonObject();
            rules.forEach((key, rule) -> {
                if (!file.has(key)) return;
                JsonElement value = rule.check(id.getPath() + "." + key, file.get(key));
                if (value != null) clean.add(key, value);
            });
            out.put(id.getPath(), clean);
        });
        checked = Map.copyOf(out);
        int candles = i("ritual_candles", "max_candles", 8);
        int each = i("ritual_candles", "range_per_candle", 1);
        if ((long) candles * each > MAX_CANDLE_RANGE) {
            int most = MAX_CANDLE_RANGE / candles;
            ArsThaumaturgia.LOGGER.warn("crossover ritual_candles.range_per_candle: {} for {} candles is too far, using {}", each, candles, most);
            out.get("ritual_candles").addProperty("range_per_candle", most);
        }
    }

    // --- Rules ---

    private static void rule(String feature, String key, Rule rule) {
        RULES.computeIfAbsent(feature, f -> new HashMap<>()).put(key, rule);
    }

    private static Rule whole(int min, int max) {
        return (where, v) -> {
            Double n = clamped(where, v, min, max);
            return n == null ? null : new JsonPrimitive(n.intValue());
        };
    }

    private static Rule number(double min, double max) {
        return (where, v) -> {
            Double n = clamped(where, v, min, max);
            return n == null ? null : new JsonPrimitive(n);
        };
    }

    private static Double clamped(String where, JsonElement v, double min, double max) {
        double n;
        try {
            n = v.getAsDouble();
        } catch (RuntimeException e) {
            n = Double.NaN;
        }
        if (!Double.isFinite(n)) return skip(where, v, "is not a number");
        double in = Math.max(min, Math.min(max, n));
        if (in != n) ArsThaumaturgia.LOGGER.warn("crossover {}: {} is outside {} to {}, using {}", where, n, min, max, in);
        return in;
    }

    private static JsonElement word(String where, JsonElement v) {
        return v.isJsonPrimitive() ? new JsonPrimitive(v.getAsString()) : skip(where, v, "is not a name");
    }

    private static Rule words() {
        return list(ATCrossoverTables::word);
    }

    /** Block tag ids, with or without a leading #. */
    private static Rule tags() {
        return list((where, v) -> {
            ResourceLocation id = v.isJsonPrimitive() ? ResourceLocation.tryParse(v.getAsString().replaceFirst("^#", "")) : null;
            return id == null ? skip(where, v, "is not a tag id") : new JsonPrimitive(id.toString());
        });
    }

    /** A list without its bad entries. A list with nothing usable in it counts as not set, while an empty one stays empty. */
    private static Rule list(Rule each) {
        return (where, v) -> {
            if (!v.isJsonArray()) return skip(where, v, "is not a list");
            JsonArray out = new JsonArray();
            for (JsonElement e : v.getAsJsonArray()) {
                JsonElement ok = each.check(where, e);
                if (ok != null) out.add(ok);
            }
            return out.isEmpty() && !v.getAsJsonArray().isEmpty() ? null : out;
        };
    }

    private static Rule byId(Rule each) {
        return (where, v) -> {
            if (!v.isJsonObject()) return skip(where, v, "is not an object");
            JsonObject out = new JsonObject();
            for (var e : v.getAsJsonObject().entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(e.getKey());
                JsonElement ok = id == null ? skip(where, new JsonPrimitive(e.getKey()), "is not an id") : each.check(where + "." + id, e.getValue());
                if (ok != null) out.add(id.toString(), ok);
            }
            return out;
        };
    }

    private static <T> T skip(String where, JsonElement v, String why) {
        ArsThaumaturgia.LOGGER.warn("crossover {}: {} {}, left out", where, v, why);
        return null;
    }

    // --- Reading ---

    private static JsonObject get(String feature) {
        JsonObject o = checked.get(feature);
        return o != null ? o : new JsonObject();
    }

    public static int i(String feature, String key, int def) {
        JsonObject o = get(feature);
        return o.has(key) ? o.get(key).getAsInt() : def;
    }

    public static float f(String feature, String key, float def) {
        JsonObject o = get(feature);
        return o.has(key) ? o.get(key).getAsFloat() : def;
    }

    public static List<String> list(String feature, String key, List<String> def) {
        JsonObject o = get(feature);
        if (!o.has(key)) return def;
        List<String> out = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray(key)) out.add(e.getAsString());
        return out;
    }

    /** An object by id, such as item id to Source. */
    public static JsonObject obj(String feature, String key) {
        JsonObject o = get(feature);
        return o.has(key) ? o.getAsJsonObject(key) : new JsonObject();
    }

    public static ResourceLocation id(String path) {
        return ArsThaumaturgia.id(path);
    }
}
