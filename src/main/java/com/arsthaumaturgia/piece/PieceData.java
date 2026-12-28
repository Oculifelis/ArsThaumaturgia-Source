package com.arsthaumaturgia.piece;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Config lines and notebook pages listed in {@code ars_thaumaturgia.pieces.json}. The file is folded together from
 * {@code tools/frag} by {@code tools/frag/fold.py}, so change the lines there.
 */
public final class PieceData {
    private static final JsonObject DATA = read();
    private static final Map<String, ModConfigSpec.ConfigValue<?>> VALUES = new HashMap<>();

    private PieceData() {}

    private static JsonObject read() {
        try (var in = PieceData.class.getResourceAsStream("/ars_thaumaturgia.pieces.json")) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            throw new IllegalStateException("ars_thaumaturgia.pieces.json is missing or broken", e);
        }
    }

    /** Adds every listed line to the server config. The part of a key before the dot is its section. */
    public static void config(ModConfigSpec.Builder builder) {
        for (JsonElement e : DATA.getAsJsonArray("config")) {
            JsonObject line = e.getAsJsonObject();
            String key = line.get("key").getAsString();
            JsonElement start = line.get("default");
            builder.comment(line.get("comment").getAsString());
            VALUES.put(key, switch (line.get("type").getAsString()) {
                case "bool" -> builder.define(key, start.getAsBoolean());
                case "int" -> builder.defineInRange(key, start.getAsInt(), line.get("min").getAsInt(), line.get("max").getAsInt());
                case "double" -> builder.defineInRange(key, start.getAsDouble(), line.get("min").getAsDouble(), line.get("max").getAsDouble());
                default -> throw new IllegalStateException("config line " + key + " has an unknown type");
            });
        }
    }

    public static boolean flag(String key) {
        return (Boolean) value(key);
    }

    public static int whole(String key) {
        return ((Number) value(key)).intValue();
    }

    public static double number(String key) {
        return ((Number) value(key)).doubleValue();
    }

    private static Object value(String key) {
        ModConfigSpec.ConfigValue<?> value = VALUES.get(key);
        if (value == null) throw new IllegalArgumentException("no config line " + key + " in tools/frag");
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    /** One notebook page. {@code parts} name its texts, the first of which sits under the heading. */
    public record Book(String name, String category, String icon, List<String> parts, List<String> chapters, List<String> recipes,
                       List<String> find, List<String> related) {}

    public static List<Book> books() {
        List<Book> out = new ArrayList<>();
        for (JsonElement e : DATA.getAsJsonArray("book")) {
            JsonObject row = e.getAsJsonObject();
            out.add(new Book(row.get("name").getAsString(), row.get("category").getAsString(), row.get("icon").getAsString(), strings(row, "parts"),
                    strings(row, "chapters"), strings(row, "recipes"), strings(row, "find"), strings(row, "related")));
        }
        return out;
    }

    private static List<String> strings(JsonObject row, String key) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : row.has(key) ? row.getAsJsonArray(key) : new JsonArray()) out.add(e.getAsString());
        return out;
    }
}
