package com.arsthaumaturgia;

import com.arsthaumaturgia.boss.golem.GolemFight;
import com.arsthaumaturgia.data.ATCritterTables;
import com.arsthaumaturgia.data.ATCrossoverTables;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.data.ATGolemTables;
import com.arsthaumaturgia.data.ATProgression;
import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A pack's file replaces ours and is laid over the built-in values, so every built-in has to say what our file says.
 * Compares each shipped file with its built-in, then loads packs that change one number a file through the real loader.
 */
final class TablesSelfTest {
    private record Shipped(DataTable<?> table, ResourceLocation file, ResourceLocation key, JsonObject json) {}

    private final MinecraftServer server;
    private final List<String> failures;
    private final List<DataTable<?>> tables = new ArrayList<>();
    private final List<Shipped> shipped = new ArrayList<>();

    private TablesSelfTest(MinecraftServer server, List<String> failures) {
        this.server = server;
        this.failures = failures;
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            var test = new TablesSelfTest(server, failures);
            test.collect();
            test.builtins();
            test.fallbacks();
            test.packs();
        } catch (Throwable t) {
            ArsThaumaturgia.LOGGER.error("SELFTEST tables could not run", t);
            failures.add("tables could not run: " + t);
        }
    }

    private void collect() throws Exception {
        for (Class<?> owner : List.of(ATDataTables.class, ATCritterTables.class, ATGolemTables.class, ATCrossoverTables.class, ATProgression.class, GolemFight.class)) {
            for (Field field : owner.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && field.getType() == DataTable.class) {
                    field.setAccessible(true);
                    tables.add((DataTable<?>) field.get(null));
                }
            }
        }
        Set<ResourceLocation> known = new HashSet<>();
        for (DataTable<?> table : tables) {
            var lister = FileToIdConverter.json(table.path());
            String keyField = (String) read(table, "keyField");
            for (var entry : lister.listMatchingResources(server.getResourceManager()).entrySet()) {
                if (!entry.getKey().getNamespace().equals(ArsThaumaturgia.MODID)) continue;
                known.add(entry.getKey());
                try (var reader = entry.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    ResourceLocation file = lister.fileToId(entry.getKey());
                    shipped.add(new Shipped(table, entry.getKey(), keyField == null ? file : ResourceLocation.parse(json.get(keyField).getAsString()), json));
                }
            }
        }
        for (ResourceLocation file : server.getResourceManager().listResources("ars_thaumaturgia", id -> id.getPath().endsWith(".json")).keySet()) {
            if (file.getNamespace().equals(ArsThaumaturgia.MODID) && !known.contains(file)) failures.add("tables: no table reads " + file);
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST tables: {} files in {} tables", shipped.size(), tables.size());
        if (shipped.size() < 140) failures.add("tables: only " + shipped.size() + " shipped files were found");
    }

    private void builtins() throws Exception {
        for (DataTable<?> table : tables) {
            Map<ResourceLocation, JsonObject> builtin = builtins(table);
            Set<ResourceLocation> left = new HashSet<>(builtin.keySet());
            for (Shipped s : shipped) {
                if (s.table() != table) continue;
                left.remove(s.key());
                JsonObject own = builtin.get(s.key());
                if (own == null) failures.add("tables: " + s.file() + " has no built-in");
                else if (!decode(table, own).equals(decode(table, s.json()))) {
                    failures.add("tables: " + s.file() + " says " + decode(table, s.json()) + ", its built-in says " + decode(table, own));
                }
            }
            if (!left.isEmpty()) failures.add("tables: " + table.id() + " has built-ins without a file: " + left);
        }
    }

    /** What is used when a whole entry cannot be read. */
    private void fallbacks() throws Exception {
        same(ATDataTables.VIS_CONDENSER, ATDataTables.VisCondenserConfig.DEFAULT);
        same(ATDataTables.ARS_FOCUS_PRICING, ATDataTables.ArsFocusPricing.DEFAULT);
        same(ATCritterTables.COURIER, ATCritterTables.CourierConfig.DEFAULT);
        same(ATCritterTables.WIXIE_CAP, ATCritterTables.WixieCapConfig.DEFAULT);
        same(ATCritterTables.SOURCE_FED, ATCritterTables.SourceFedConfig.DEFAULT);
        same(ATCritterTables.SOURCE_FERRY, ATCritterTables.SourceFerryConfig.DEFAULT);
        same(ATCritterTables.RITUAL_SEAL, ATCritterTables.RitualSealConfig.DEFAULT);
        same(ATCritterTables.WISP_FAMILIAR, ATCritterTables.WispFamiliarConfig.DEFAULT);
        same(ATGolemTables.WORK, ATGolemTables.WorkConfig.DEFAULT);
        same(ATGolemTables.BULWARK, ATGolemTables.BulwarkConfig.DEFAULT);
        same(ATGolemTables.KILN, ATGolemTables.KilnConfig.DEFAULT);
        same(ATGolemTables.REAGENT, ATGolemTables.ReagentConfig.DEFAULT);
        var unknown = ResourceLocation.parse("another_mod:aspect");
        JsonObject flux = new JsonObject();
        flux.addProperty("aspect", unknown.toString());
        if (!decode(ATDataTables.ASPECT_SOURCE_VALUES, flux).equals(ATDataTables.aspectValue(unknown))) {
            failures.add("tables: an aspect file without a source pays " + decode(ATDataTables.ASPECT_SOURCE_VALUES, flux) + ", no file at all " + ATDataTables.aspectValue(unknown));
        }
        flux.addProperty("source", 5000);
        int most = ((ATDataTables.AspectSourceValue) decode(ATDataTables.ASPECT_SOURCE_VALUES, flux)).source();
        if (most != 1200) failures.add("tables: an aspect worth 5000 Source reads as " + most + ", an Essentia Sourcelink holds 1200");
    }

    private void same(DataTable<?> table, Object fallback) throws Exception {
        Object file = decode(table, builtins(table).get(ArsThaumaturgia.id("defaults")));
        if (!file.equals(fallback)) failures.add("tables: " + table.id() + " falls back to " + fallback + ", the file says " + file);
    }

    private void packs() throws Exception {
        var ours = load(server.getResourceManager());
        try {
            pack(false);
            pack(true);
        } finally {
            install(ours);
        }
        if (umbral("crystals", "thaumaturge:vitium") != 4 || ATCrossoverTables.i("umbral_sourcelink", "interval", 0) != 20) {
            failures.add("tables: our own values did not come back after the packs");
        }
    }

    /** A pack with every one of our files, each holding only its key and one number, one higher than ours. */
    private void pack(boolean last) throws Exception {
        String name = last ? "last" : "first";
        Path root = Files.createTempDirectory("ars_thaumaturgia_pack");
        List<Path> written = new ArrayList<>();
        List<JsonObject> wanted = new ArrayList<>();
        try {
            for (Shipped s : shipped) {
                String keyField = (String) read(s.table(), "keyField");
                String number = null;
                for (var e : s.json().entrySet()) {
                    if ((number == null || last) && e.getValue() instanceof JsonPrimitive p && p.isNumber()) number = e.getKey();
                }
                JsonObject patch = new JsonObject(), want = s.json().deepCopy();
                if (keyField != null) patch.add(keyField, s.json().get(keyField));
                if (number != null) {
                    JsonElement more = new JsonPrimitive(s.json().get(number).getAsDouble() + 1);
                    patch.add(number, more);
                    want.add(number, more);
                }
                wanted.add(want);
                Path file = root.resolve("data").resolve(s.file().getNamespace()).resolve(s.file().getPath());
                Files.createDirectories(file.getParent());
                Files.writeString(file, patch.toString());
                written.add(file);
            }
            List<PackResources> packs = new ArrayList<>(server.getResourceManager().listPacks().toList());
            packs.add(new PathPackResources(new PackLocationInfo("ars_thaumaturgia_test", Component.literal("test"), PackSource.DEFAULT, Optional.empty()), root));
            var loaded = load(new MultiPackResourceManager(PackType.SERVER_DATA, packs));
            for (int i = 0; i < shipped.size(); i++) {
                Shipped s = shipped.get(i);
                Object got = decode(s.table(), loaded.get(s.table()).get(s.key())), want = decode(s.table(), wanted.get(i));
                if (!got.equals(want)) failures.add("tables: with only its " + name + " number changed " + s.file() + " gives " + got + ", wanted " + want);
            }
            install(loaded);
            if (umbral("crystals", "thaumaturge:vitium") != 4 || umbral("crystals", "thaumaturge:alienis") != 28
                    || umbral("items", "taintedmagic:fluxed_shard") != 4 || umbral("items", "taintedmagic:warped_shard") != 28) {
                failures.add("tables: with only its " + name + " number changed the Umbral Sourcelink pays " + ATCrossoverTables.obj("umbral_sourcelink", "crystals")
                        + " and " + ATCrossoverTables.obj("umbral_sourcelink", "items"));
            }
            int pech = ATCritterTables.mobJar(ResourceLocation.parse("thaumaturge:pech")).barterSource();
            if (pech != (last ? 351 : 350)) failures.add("tables: with only its " + name + " number changed a Pech barter costs " + pech);
            int herba = ATDataTables.aspectValue(ResourceLocation.parse("thaumaturge:herba")).source();
            if (herba != (last ? 10 : 11)) failures.add("tables: with only its " + name + " number changed Herba pays " + herba);
        } finally {
            for (Path file : written) Files.deleteIfExists(file);
            try (var rest = Files.walk(root)) {
                for (Path dir : rest.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(dir);
            }
        }
    }

    private static int umbral(String list, String id) {
        JsonObject o = ATCrossoverTables.obj("umbral_sourcelink", list);
        return o.has(id) ? o.get(id).getAsInt() : -1;
    }

    // --- the library's own loader ---

    @SuppressWarnings("unchecked")
    private static Map<DataTable<?>, Map<ResourceLocation, JsonObject>> load(ResourceManager manager) throws Exception {
        Class<?> loader = Class.forName(DataTables.class.getName() + "$Loader");
        var made = loader.getDeclaredConstructor();
        made.setAccessible(true);
        Method prepare = loader.getDeclaredMethod("prepare", ResourceManager.class, ProfilerFiller.class);
        prepare.setAccessible(true);
        return (Map<DataTable<?>, Map<ResourceLocation, JsonObject>>) prepare.invoke(made.newInstance(), manager, InactiveProfiler.INSTANCE);
    }

    private void install(Map<DataTable<?>, Map<ResourceLocation, JsonObject>> loaded) throws Exception {
        Method install = DataTable.class.getDeclaredMethod("install", Map.class);
        install.setAccessible(true);
        for (DataTable<?> table : tables) install.invoke(table, loaded.get(table));
    }

    private static Object read(DataTable<?> table, String field) throws Exception {
        Field f = DataTable.class.getDeclaredField(field);
        f.setAccessible(true);
        return f.get(table);
    }

    @SuppressWarnings("unchecked")
    private static Map<ResourceLocation, JsonObject> builtins(DataTable<?> table) throws Exception {
        return ((Supplier<Map<ResourceLocation, JsonObject>>) read(table, "builtins")).get();
    }

    @SuppressWarnings("unchecked")
    private static Object decode(DataTable<?> table, JsonObject json) throws Exception {
        return ((Function<JsonObject, Object>) read(table, "decoder")).apply(json);
    }
}
