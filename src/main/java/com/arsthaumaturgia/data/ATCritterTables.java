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
 * Data tables for the Critters x Golems content (mob jars, budding crystals, couriers, golems, familiar).
 */
public final class ATCritterTables {
    public record CrystalOut(ResourceLocation aspect, int count) {}

    public record MobJarConfig(ResourceLocation entity, int interval, int crystalInterval, int sourceCost, List<CrystalOut> crystals,
                               float fluxScrub, float vitiumCap, int heat, int heatCap,
                               ResourceLocation barterLoot, List<ResourceLocation> currency, int barterSource,
                               int knowledge, ResourceLocation knowledgeItem, int knowledgeCooldown,
                               int repair, int repairSource, int warpRadius) {}

    public record BuddingConfig(ResourceLocation block, float chance, int maxSize) {}

    public record CourierConfig(int maxPerTrip, int linkRange, int tripCooldown) {
        public static final CourierConfig DEFAULT = new CourierConfig(16, 32, 40);
    }

    public record WixieCapConfig(int sourceCost, int wixieRange, int jarRange, int craftTicks) {
        public static final WixieCapConfig DEFAULT = new WixieCapConfig(100, 4, 6, 40);
    }

    public record SourceFedConfig(int range, int sourcePerPulse, float heal, int pulseTicks) {
        public static final SourceFedConfig DEFAULT = new SourceFedConfig(6, 50, 2.0f, 100);
    }

    public record SourceFerryConfig(int transferPerVisit, int scanTicks, int range) {
        public static final SourceFerryConfig DEFAULT = new SourceFerryConfig(5000, 100, 8);
    }

    public record RitualSealConfig(int scanTicks, int brazierRange, int storeRange) {
        public static final RitualSealConfig DEFAULT = new RitualSealConfig(10, 3, 6);
    }

    public record WispFamiliarConfig(float visDiscount, float manaRegenBonus, float visRefund, float visPerMana, int manaRefund, float manaPerVis) {
        public static final WispFamiliarConfig DEFAULT = new WispFamiliarConfig(0.10f, 0.15f, 0.5f, 0.001f, 10, 5.0f);
    }

    public static final DataTable<MobJarConfig> MOB_JAR = DataTables
            .register(ArsThaumaturgia.id("mob_jar"), "ars_thaumaturgia/mob_jar", ATCritterTables::decodeMobJar)
            .keyField("entity")
            .synced()
            .builtins(ATCritterTables::defaultMobJars);

    public static final DataTable<BuddingConfig> BUDDING = DataTables
            .register(ArsThaumaturgia.id("budding_crystal"), "ars_thaumaturgia/budding_crystal", ATCritterTables::decodeBudding)
            .keyField("block")
            .synced()
            .builtins(ATCritterTables::defaultBudding);

    public static final DataTable<CourierConfig> COURIER = DataTables
            .register(ArsThaumaturgia.id("essentia_courier"), "ars_thaumaturgia/essentia_courier", o -> new CourierConfig(
                    clampInt(o, "max_per_trip", 16, 1, 256), clampInt(o, "link_range", 32, 4, 64), clampInt(o, "trip_cooldown", 40, 0, 1200)))
            .synced()
            .builtins(() -> single(obj("max_per_trip", 16, "link_range", 32, "trip_cooldown", 40)));

    public static final DataTable<WixieCapConfig> WIXIE_CAP = DataTables
            .register(ArsThaumaturgia.id("wixie_crucible_cap"), "ars_thaumaturgia/wixie_crucible_cap", o -> new WixieCapConfig(
                    clampInt(o, "source_cost", 100, 0, 10000), clampInt(o, "wixie_range", 4, 1, 16),
                    clampInt(o, "jar_range", 6, 1, 12), clampInt(o, "craft_ticks", 40, 5, 1200)))
            .synced()
            .builtins(() -> single(obj("source_cost", 100, "wixie_range", 4, "jar_range", 6, "craft_ticks", 40)));

    public static final DataTable<SourceFedConfig> SOURCE_FED = DataTables
            .register(ArsThaumaturgia.id("source_fed"), "ars_thaumaturgia/source_fed", o -> new SourceFedConfig(
                    clampInt(o, "range", 6, 1, 16), clampInt(o, "source_per_pulse", 50, 0, 5000),
                    clampFloat(o, "heal", 2.0f, 0.0f, 100.0f), clampInt(o, "pulse_ticks", 100, 10, 2400)))
            .synced()
            .builtins(() -> single(obj("range", 6, "source_per_pulse", 50, "heal", 2.0, "pulse_ticks", 100)));

    public static final DataTable<SourceFerryConfig> SOURCE_FERRY = DataTables
            .register(ArsThaumaturgia.id("source_ferry"), "ars_thaumaturgia/source_ferry", o -> new SourceFerryConfig(
                    clampInt(o, "transfer_per_visit", 5000, 10, 100000), clampInt(o, "scan_ticks", 100, 20, 2400),
                    clampInt(o, "range", 8, 1, 16)))
            .synced()
            .builtins(() -> single(obj("transfer_per_visit", 5000, "scan_ticks", 100, "range", 8)));

    public static final DataTable<RitualSealConfig> RITUAL_SEAL = DataTables
            .register(ArsThaumaturgia.id("ritual_seal"), "ars_thaumaturgia/ritual_seal", o -> new RitualSealConfig(
                    clampInt(o, "scan_ticks", 10, 1, 1200), clampInt(o, "brazier_range", 3, 0, 8), clampInt(o, "store_range", 6, 1, 16)))
            .synced()
            .builtins(() -> single(obj("scan_ticks", 10, "brazier_range", 3, "store_range", 6)));

    public static final DataTable<WispFamiliarConfig> WISP_FAMILIAR = DataTables
            .register(ArsThaumaturgia.id("wisp_familiar"), "ars_thaumaturgia/wisp_familiar", o -> new WispFamiliarConfig(
                    clampFloat(o, "vis_discount", 0.10f, 0.0f, 0.9f), clampFloat(o, "mana_regen_bonus", 0.15f, 0.0f, 5.0f),
                    clampFloat(o, "vis_refund", 0.5f, 0.0f, 50.0f), clampFloat(o, "vis_per_mana", 0.001f, 0.0f, 1.0f),
                    clampInt(o, "mana_refund", 10, 0, 1000), clampFloat(o, "mana_per_vis", 5.0f, 0.0f, 1000.0f)))
            .synced()
            .builtins(() -> single(obj("vis_discount", 0.10, "mana_regen_bonus", 0.15, "vis_refund", 0.5, "vis_per_mana", 0.001, "mana_refund", 10, "mana_per_vis", 5.0)));

    // --- Decoders ---

    private static MobJarConfig decodeMobJar(JsonObject o) {
        ResourceLocation entity = ResourceLocation.parse(o.get("entity").getAsString());
        List<CrystalOut> crystals = new ArrayList<>();
        if (o.has("crystals")) {
            for (JsonElement e : o.getAsJsonArray("crystals")) {
                JsonObject c = e.getAsJsonObject();
                crystals.add(new CrystalOut(ResourceLocation.parse(c.get("aspect").getAsString()), clampInt(c, "count", 1, 1, 64)));
            }
        }
        List<ResourceLocation> currency = new ArrayList<>();
        if (o.has("currency")) {
            for (JsonElement e : o.getAsJsonArray("currency")) currency.add(ResourceLocation.parse(e.getAsString()));
        }
        return new MobJarConfig(entity,
                clampInt(o, "interval", 20, 1, 24000),
                clampInt(o, "crystal_interval", 600, 20, 72000),
                clampInt(o, "source_cost", 0, 0, 100000),
                List.copyOf(crystals),
                clampFloat(o, "flux_scrub", 0.0f, 0.0f, 100.0f),
                clampFloat(o, "vitium_cap", 0.0f, 0.0f, 10000.0f),
                clampInt(o, "heat", 0, 0, 200),
                clampInt(o, "heat_cap", 200, 0, 200),
                o.has("barter_loot") ? ResourceLocation.parse(o.get("barter_loot").getAsString()) : null,
                List.copyOf(currency),
                clampInt(o, "barter_source", 0, 0, 100000),
                clampInt(o, "knowledge", 0, 0, 1000),
                o.has("knowledge_item") ? ResourceLocation.parse(o.get("knowledge_item").getAsString()) : null,
                clampInt(o, "knowledge_cooldown", 1200, 0, 720000),
                clampInt(o, "repair", 0, 0, 10000),
                clampInt(o, "repair_source", 0, 0, 100000),
                clampInt(o, "warp_radius", 0, 0, 32));
    }

    private static BuddingConfig decodeBudding(JsonObject o) {
        return new BuddingConfig(ResourceLocation.parse(o.get("block").getAsString()),
                clampFloat(o, "chance", 0.2f, 0.0f, 1.0f), clampInt(o, "max_size", 3, 0, 3));
    }

    // --- Builtins ---

    private static Map<ResourceLocation, JsonObject> defaultMobJars() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();

        JsonObject pech = base("thaumaturge:pech", 100, 1200, 0);
        pech.addProperty("barter_loot", "ars_thaumaturgia:gameplay/pech_jar_barter");
        JsonArray cur = new JsonArray();
        cur.add("minecraft:gold_nugget");
        cur.add("thaumaturge:nugget_quicksilver");
        pech.add("currency", cur);
        pech.addProperty("barter_source", 350);
        put(map, pech);

        JsonObject slime = base("thaumaturge:thaumic_slime", 100, 1200, 0);
        slime.addProperty("flux_scrub", 0.5);
        slime.addProperty("vitium_cap", 64);
        put(map, slime);

        JsonObject bat = base("thaumaturge:firebat", 10, 600, 200);
        bat.addProperty("heat", 20);
        bat.addProperty("heat_cap", 200);
        bat.add("crystals", crystals("thaumaturge:ignis", 1, "thaumaturge:potentia", 1));
        put(map, bat);

        JsonObject brain = base("thaumaturge:brainy_zombie", 100, 1200, 300);
        brain.add("crystals", crystals("thaumaturge:cognitio", 1));
        brain.addProperty("knowledge", 2);
        brain.addProperty("knowledge_item", "minecraft:paper");
        brain.addProperty("knowledge_cooldown", 1200);
        put(map, brain);

        JsonObject cleric = base("thaumaturge:cultist_cleric", 100, 1200, 300);
        cleric.add("crystals", crystals("thaumaturge:alienis", 1));
        cleric.addProperty("repair", 1);
        cleric.addProperty("repair_source", 10);
        cleric.addProperty("warp_radius", 8);
        put(map, cleric);
        return map;
    }

    private static Map<ResourceLocation, JsonObject> defaultBudding() {
        Map<ResourceLocation, JsonObject> map = new HashMap<>();
        for (String a : List.of("aer", "ignis", "aqua", "terra", "ordo", "perditio", "praecantatio")) {
            String id = ArsThaumaturgia.MODID + ":budding_" + a + "_crystal";
            JsonObject o = new JsonObject();
            o.addProperty("block", id);
            o.addProperty("chance", 0.2);
            o.addProperty("max_size", 3);
            map.put(ResourceLocation.parse(id), o);
        }
        return map;
    }

    private static JsonObject base(String entity, int interval, int crystalInterval, int sourceCost) {
        JsonObject o = new JsonObject();
        o.addProperty("entity", entity);
        o.addProperty("interval", interval);
        o.addProperty("crystal_interval", crystalInterval);
        o.addProperty("source_cost", sourceCost);
        return o;
    }

    private static JsonArray crystals(Object... pairs) {
        JsonArray arr = new JsonArray();
        for (int i = 0; i < pairs.length; i += 2) {
            JsonObject c = new JsonObject();
            c.addProperty("aspect", (String) pairs[i]);
            c.addProperty("count", (Integer) pairs[i + 1]);
            arr.add(c);
        }
        return arr;
    }

    private static void put(Map<ResourceLocation, JsonObject> map, JsonObject o) {
        map.put(ResourceLocation.parse(o.get("entity").getAsString()), o);
    }

    private static JsonObject obj(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            o.addProperty((String) kv[i], (Number) kv[i + 1]);
        }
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

    // --- Accessors ---

    public static MobJarConfig mobJar(ResourceLocation entityId) {
        return MOB_JAR.get(entityId);
    }

    public static BuddingConfig budding(ResourceLocation blockId) {
        BuddingConfig c = BUDDING.get(blockId);
        return c != null ? c : new BuddingConfig(blockId, 0.2f, 3);
    }

    public static CourierConfig courier() {
        CourierConfig c = COURIER.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : CourierConfig.DEFAULT;
    }

    public static WixieCapConfig wixieCap() {
        WixieCapConfig c = WIXIE_CAP.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : WixieCapConfig.DEFAULT;
    }

    public static SourceFedConfig sourceFed() {
        SourceFedConfig c = SOURCE_FED.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : SourceFedConfig.DEFAULT;
    }

    public static SourceFerryConfig sourceFerry() {
        SourceFerryConfig c = SOURCE_FERRY.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : SourceFerryConfig.DEFAULT;
    }

    public static RitualSealConfig ritualSeal() {
        RitualSealConfig c = RITUAL_SEAL.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : RitualSealConfig.DEFAULT;
    }

    public static WispFamiliarConfig wispFamiliar() {
        WispFamiliarConfig c = WISP_FAMILIAR.get(ArsThaumaturgia.id("defaults"));
        return c != null ? c : WispFamiliarConfig.DEFAULT;
    }

    public static void bootstrap() {
        // Triggers static DataTable registration during mod construction.
    }

    private ATCritterTables() {}
}
