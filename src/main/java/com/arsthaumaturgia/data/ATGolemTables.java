package com.arsthaumaturgia.data;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data tables for the Archwood and Sourcestone golem materials.
 * <p>
 * {@code ars_thaumaturgia/golem_element/*.json} sets the element and passive per material.
 * {@code ars_thaumaturgia/golem_work/defaults.json} sets the work trait radii, pulses and Source costs.
 * {@code ars_thaumaturgia/golem_bulwark/defaults.json} sets the Bulwark ward.
 * {@code ars_thaumaturgia/golem_kiln/defaults.json} sets the Kiln Keeper radius, fuels and target blocks.
 */
public final class ATGolemTables {
    /** Passive kinds: burn (seconds on fire), slow (slowness amplifier), heal (hp to allies), knockback (strength). */
    public record ElementConfig(ResourceLocation material, String element, float auraStrength, int auraTicks,
                                String passive, float passiveStrength, int passiveTicks, int healRadius) {}

    public record WorkConfig(int pulseTicks, int selfRadius, int sealRange,
                             int bonemealSource, int bonemealPerPulse,
                             float pickupRadius, float guardKnockback, float waterLift) {
        public static final WorkConfig DEFAULT = new WorkConfig(40, 4, 16, 200, 2, 4.0f, 0.8f, 0.12f);
    }

    public record BulwarkConfig(int wardRadius, int jarRange, int sourcePerPulse, int pulseTicks, int tauntRadius) {
        public static final BulwarkConfig DEFAULT = new BulwarkConfig(24, 8, 100, 100, 16);
    }

    private static final List<String> KILN_FUELS = List.of("minecraft:coal", "minecraft:charcoal", "minecraft:coal_block", "minecraft:blaze_rod",
            "ars_nouveau:red_archwood_log");

    /** Fuels are item ids or {@code #tag} ids; an empty list allows any item the target can burn. */
    public record KilnConfig(int pulseTicks, int radius, int sealRange, int keepStocked, int itemsPerPulse,
                             List<String> fuels, ResourceLocation targets) {
        public static final KilnConfig DEFAULT = new KilnConfig(40, 6, 16, 8, 8, KILN_FUELS, ArsThaumaturgia.id("golem_kiln_targets"));
    }

    public static final DataTable<KilnConfig> KILN = DataTables
            .register(ArsThaumaturgia.id("golem_kiln"), "ars_thaumaturgia/golem_kiln", ATGolemTables::decodeKiln)
            .builtins(() -> {
                JsonObject o = obj("pulse_ticks", 40, "radius", 6, "seal_range", 16, "keep_stocked", 8, "items_per_pulse", 8);
                JsonArray fuels = new JsonArray();
                KILN_FUELS.forEach(fuels::add);
                o.add("fuels", fuels);
                o.addProperty("targets", ArsThaumaturgia.id("golem_kiln_targets").toString());
                return single(o);
            });

    public static final DataTable<ElementConfig> ELEMENTS = DataTables
            .register(ArsThaumaturgia.id("golem_element"), "ars_thaumaturgia/golem_element", ATGolemTables::decodeElement)
            .keyField("material")
            .builtins(ATGolemTables::defaultElements);

    public static final DataTable<WorkConfig> WORK = DataTables
            .register(ArsThaumaturgia.id("golem_work"), "ars_thaumaturgia/golem_work", o -> new WorkConfig(
                    clampInt(o, "pulse_ticks", 40, 5, 1200), clampInt(o, "self_radius", 4, 0, 16),
                    clampInt(o, "seal_range", 16, 1, 64), clampInt(o, "bonemeal_source", 200, 0, 10000),
                    clampInt(o, "bonemeal_per_pulse", 2, 0, 64), clampFloat(o, "pickup_radius", 4.0f, 0.0f, 16.0f),
                    clampFloat(o, "guard_knockback", 0.8f, 0.0f, 5.0f), clampFloat(o, "water_lift", 0.12f, 0.0f, 1.0f)))
            .builtins(() -> single(obj("pulse_ticks", 40, "self_radius", 4, "seal_range", 16, "bonemeal_source", 200,
                    "bonemeal_per_pulse", 2, "pickup_radius", 4.0, "guard_knockback", 0.8, "water_lift", 0.12)));

    public static final DataTable<BulwarkConfig> BULWARK = DataTables
            .register(ArsThaumaturgia.id("golem_bulwark"), "ars_thaumaturgia/golem_bulwark", o -> new BulwarkConfig(
                    clampInt(o, "ward_radius", 24, 0, 64), clampInt(o, "jar_range", 8, 1, 16),
                    clampInt(o, "source_per_pulse", 100, 0, 10000), clampInt(o, "pulse_ticks", 100, 10, 2400),
                    clampInt(o, "taunt_radius", 16, 0, 48)))
            .builtins(() -> single(obj("ward_radius", 24, "jar_range", 8, "source_per_pulse", 100, "pulse_ticks", 100, "taunt_radius", 16)));

    /** Reagent Core addon: offers items from nearby chests to Ars Ritual Braziers whose ritual will take them. */
    public record ReagentConfig(int pulseTicks, int brazierRange, int storeRange, int maxPerRitual, ResourceLocation items) {
        public static final ReagentConfig DEFAULT = new ReagentConfig(40, 8, 6, 8, ArsThaumaturgia.id("reagent_core_items"));
    }

    public static final DataTable<ReagentConfig> REAGENT = DataTables
            .register(ArsThaumaturgia.id("golem_reagent"), "ars_thaumaturgia/golem_reagent", o -> {
                ResourceLocation items = o.has("items") ? ResourceLocation.tryParse(o.get("items").getAsString().replace("#", "")) : null;
                return new ReagentConfig(clampInt(o, "pulse_ticks", 40, 5, 1200), clampInt(o, "brazier_range", 8, 1, 32),
                        clampInt(o, "store_range", 6, 1, 16), clampInt(o, "max_per_ritual", 8, 1, 64),
                        items != null ? items : ArsThaumaturgia.id("reagent_core_items"));
            })
            .builtins(() -> single(obj("pulse_ticks", 40, "brazier_range", 8, "store_range", 6, "max_per_ritual", 8)));

    public static ReagentConfig reagent() {
        ReagentConfig c = REAGENT.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : ReagentConfig.DEFAULT;
    }

    private ATGolemTables() {}

    public static void bootstrap() {}

    private static ElementConfig decodeElement(JsonObject o) {
        return new ElementConfig(ResourceLocation.parse(o.get("material").getAsString()),
                o.has("element") ? o.get("element").getAsString() : "",
                clampFloat(o, "aura_strength", 1.0f, 0.0f, 10.0f), clampInt(o, "aura_ticks", 140, 0, 2400),
                o.has("passive") ? o.get("passive").getAsString() : "none",
                clampFloat(o, "passive_strength", 1.0f, 0.0f, 20.0f), clampInt(o, "passive_ticks", 60, 0, 2400),
                clampInt(o, "heal_radius", 6, 0, 24));
    }

    private static Map<ResourceLocation, JsonObject> defaultElements() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();
        element(map, "blazing_archwood", "#fundamentum:element/fire", "burn", 3.0f, 60);
        element(map, "cascading_archwood", "#fundamentum:element/water", "slow", 1.0f, 60);
        element(map, "flourishing_archwood", "#fundamentum:element/earth", "heal", 1.0f, 80);
        element(map, "vexing_archwood", "#fundamentum:element/air", "knockback", 0.8f, 0);
        return map;
    }

    private static void element(Map<ResourceLocation, JsonObject> map, String material, String element, String passive, float strength, int ticks) {
        JsonObject o = obj("aura_strength", 1.0, "aura_ticks", 140, "passive_strength", strength, "passive_ticks", ticks, "heal_radius", 6);
        o.addProperty("material", ArsThaumaturgia.id(material).toString());
        o.addProperty("element", element);
        o.addProperty("passive", passive);
        map.put(ArsThaumaturgia.id(material), o);
    }

    public static ElementConfig element(ResourceLocation material) {
        return material == null ? null : ELEMENTS.get(material);
    }

    public static WorkConfig work() {
        WorkConfig c = WORK.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : WorkConfig.DEFAULT;
    }

    public static KilnConfig kiln() {
        KilnConfig c = KILN.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : KilnConfig.DEFAULT;
    }

    private static KilnConfig decodeKiln(JsonObject o) {
        List<String> fuels = new ArrayList<>();
        if (o.has("fuels") && o.get("fuels").isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray("fuels")) fuels.add(e.getAsString());
        }
        ResourceLocation targets = o.has("targets") ? ResourceLocation.tryParse(o.get("targets").getAsString().replace("#", "")) : null;
        return new KilnConfig(clampInt(o, "pulse_ticks", 40, 5, 1200), clampInt(o, "radius", 6, 0, 16),
                clampInt(o, "seal_range", 16, 1, 64), clampInt(o, "keep_stocked", 8, 1, 64),
                clampInt(o, "items_per_pulse", 8, 1, 64), List.copyOf(fuels),
                targets != null ? targets : ArsThaumaturgia.id("golem_kiln_targets"));
    }

    public static BulwarkConfig bulwark() {
        BulwarkConfig c = BULWARK.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : BulwarkConfig.DEFAULT;
    }

    private static JsonObject obj(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) o.addProperty((String) kv[i], (Number) kv[i + 1]);
        return o;
    }

    private static Map<ResourceLocation, JsonObject> single(JsonObject o) {
        return Map.of(ArsThaumaturgia.id("defaults"), o);
    }

    private static int clampInt(JsonObject o, String key, int def, int min, int max) {
        if (!o.has(key)) return def;
        return Math.max(min, Math.min(max, o.get(key).getAsInt()));
    }

    private static float clampFloat(JsonObject o, String key, float def, float min, float max) {
        if (!o.has(key)) return def;
        return Math.max(min, Math.min(max, o.get(key).getAsFloat()));
    }
}
