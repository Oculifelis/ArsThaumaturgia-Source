package com.arsthaumaturgia.data;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Numbers for the crossover content, one file per feature in {@code ars_thaumaturgia/crossover/<feature>.json}.
 * Every value has a default in code, so a pack only lists what it changes.
 */
public final class ATCrossoverTables {
    public static final DataTable<JsonObject> TABLE = DataTables
            .register(ArsThaumaturgia.id("crossover"), "ars_thaumaturgia/crossover", o -> o)
            .synced();

    private ATCrossoverTables() {}

    public static void bootstrap() {}

    private static JsonObject get(String feature) {
        JsonObject o = TABLE.get(ArsThaumaturgia.id(feature));
        return o != null ? o : new JsonObject();
    }

    public static int i(String feature, String key, int def) {
        JsonObject o = get(feature);
        try {
            return o.has(key) ? o.get(key).getAsInt() : def;
        } catch (RuntimeException e) {
            return def;
        }
    }

    public static float f(String feature, String key, float def) {
        JsonObject o = get(feature);
        try {
            return o.has(key) ? o.get(key).getAsFloat() : def;
        } catch (RuntimeException e) {
            return def;
        }
    }

    public static List<String> list(String feature, String key, List<String> def) {
        JsonObject o = get(feature);
        if (!o.has(key) || !o.get(key).isJsonArray()) return def;
        List<String> out = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray(key)) out.add(e.getAsString());
        return out;
    }

    /** An object of id to number, such as item id to Source. */
    public static JsonObject obj(String feature, String key) {
        JsonObject o = get(feature);
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : new JsonObject();
    }

    public static ResourceLocation id(String path) {
        return ArsThaumaturgia.id(path);
    }
}
