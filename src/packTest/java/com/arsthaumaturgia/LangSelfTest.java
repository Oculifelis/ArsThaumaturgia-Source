package com.arsthaumaturgia;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hollingsworth.arsnouveau.api.familiar.AbstractFamiliarHolder;
import com.hollingsworth.arsnouveau.api.perk.IPerk;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.common.items.FamiliarScript;
import com.hollingsworth.arsnouveau.common.items.Glyph;
import com.hollingsworth.arsnouveau.common.items.PerkItem;
import com.hollingsworth.arsnouveau.common.items.RitualTablet;
import com.leclowndu93150.thaumaturge.api.golems.GolemTrait;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemAddon;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial;
import com.leclowndu93150.thaumaturge.api.golems.parts.GolemPart;
import com.leclowndu93150.thaumaturge.api.research.CategoryComponents;
import com.leclowndu93150.thaumaturge.api.research.IResearchCategory;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.IResearchStage;
import com.leclowndu93150.thaumaturge.api.research.ResearchAddendum;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * Fails when anything this mod registers asks the game for a lang key that no en_us file supplies.
 * Key formats follow the dependency code that builds them (Ars Nouveau perks, rituals, glyphs,
 * augments and familiars; Thaumaturge research, spell parts, golem parts and wand parts).
 */
public final class LangSelfTest {
    private static final String NS = ArsThaumaturgia.MODID;

    public static void run(MinecraftServer server, List<String> failures) {
        Map<String, String> lang = loadAllEnUs();
        Map<String, String> need = new TreeMap<>();

        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!NS.equals(id.getNamespace())) continue;
            if (item instanceof PerkItem || item instanceof RitualTablet || item instanceof FamiliarScript) continue; // names built below
            if (!(item instanceof Glyph)) need.put(item.getDescriptionId(), "item " + id);
            walk(item.getName(new ItemStack(item)), "item " + id, need);
        }
        BuiltInRegistries.BLOCK.entrySet().forEach(e -> {
            if (NS.equals(e.getKey().location().getNamespace())) need.put(e.getValue().getDescriptionId(), "block " + e.getKey().location());
        });
        BuiltInRegistries.ENTITY_TYPE.entrySet().forEach(e -> {
            if (NS.equals(e.getKey().location().getNamespace())) need.put(e.getValue().getDescriptionId(), "entity " + e.getKey().location());
        });
        BuiltInRegistries.MOB_EFFECT.entrySet().forEach(e -> {
            if (NS.equals(e.getKey().location().getNamespace())) need.put(e.getValue().getDescriptionId(), "effect " + e.getKey().location());
        });
        BuiltInRegistries.CREATIVE_MODE_TAB.entrySet().forEach(e -> {
            if (NS.equals(e.getKey().location().getNamespace())) walk(e.getValue().getDisplayName(), "creative tab " + e.getKey().location(), need);
        });
        server.registryAccess().registry(Registries.ENCHANTMENT).ifPresent(reg -> reg.entrySet().forEach(e -> {
            if (NS.equals(e.getKey().location().getNamespace())) walk(e.getValue().description(), "enchantment " + e.getKey().location(), need);
        }));

        // Ars Nouveau: threads show "<ns>.thread_of" around item.<ns>.<path>; the item key holds the short name.
        for (Map.Entry<ResourceLocation, IPerk> e : PerkRegistry.getPerkMap().entrySet()) {
            ResourceLocation id = e.getKey();
            if (!NS.equals(id.getNamespace())) continue;
            String where = "thread " + id;
            need.put(id.getNamespace() + ".thread_of", where);
            need.put("item." + id.getNamespace() + "." + id.getPath(), where);
            need.put(e.getValue().getDescriptionKey(), where);
            sameAs(lang, "item." + id.getNamespace() + "." + id.getPath(), e.getValue().getLangName(), where, failures);
        }
        for (Map.Entry<ResourceLocation, AbstractRitual> e : RitualRegistry.getRitualMap().entrySet()) {
            ResourceLocation id = e.getKey();
            if (!NS.equals(id.getNamespace())) continue;
            String where = "ritual " + id;
            need.put("ars_nouveau.tablet_of", where);
            need.put("item." + id.getNamespace() + "." + id.getPath(), where);
            need.put(e.getValue().getDescriptionKey(), where);
            sameAs(lang, "item." + id.getNamespace() + "." + id.getPath(), e.getValue().getLangName(), where, failures);
        }
        for (Map.Entry<ResourceLocation, AbstractSpellPart> e : GlyphRegistry.getSpellpartMap().entrySet()) {
            if (!NS.equals(e.getKey().getNamespace())) continue;
            AbstractSpellPart part = e.getValue();
            String where = "glyph " + e.getKey();
            need.put(part.getLocalizationKey(), where);
            walk(part.getBookDescLang(), where, need);
            for (Component c : part.augmentDescriptions.values()) walk(c, where + " augment", need);
        }
        for (Map.Entry<ResourceLocation, AbstractFamiliarHolder> e : FamiliarRegistry.getFamiliarHolderMap().entrySet()) {
            if (!NS.equals(e.getKey().getNamespace())) continue;
            String where = "familiar " + e.getKey();
            need.put("ars_nouveau.bound_script", where);
            walk(e.getValue().getLangName(), where, need);
            walk(e.getValue().getLangDescription(), where, need);
        }

        // Thaumaturge
        server.registryAccess().registry(IResearchEntry.REGISTRY_KEY).ifPresent(reg -> reg.entrySet().forEach(e -> {
            if (!NS.equals(e.getKey().location().getNamespace())) return;
            String where = "research " + e.getKey().location();
            IResearchEntry entry = e.getValue();
            need.put(entry.nameKey(), where);
            for (IResearchStage s : entry.stages()) need.put(s.textKey(), where);
            for (ResearchAddendum a : entry.addenda()) need.put(a.textKey(), where);
        }));
        server.registryAccess().registry(IResearchCategory.REGISTRY_KEY).ifPresent(reg -> reg.registryKeySet().forEach(k -> {
            if (NS.equals(k.location().getNamespace())) need.put(CategoryComponents.translationKey(k), "research category " + k.location());
        }));
        server.registryAccess().registry(SpellPart.REGISTRY_KEY).ifPresent(reg -> reg.registryKeySet().forEach(k -> {
            if (!NS.equals(k.location().getNamespace())) return;
            need.put(SpellPart.nameKey(k), "spell part " + k.location());
            need.put(SpellPart.descriptionKey(k), "spell part " + k.location());
        }));
        forNs(server, GolemTrait.REGISTRY_KEY, id -> {
            need.put(GolemTrait.nameKey(id), "golem trait " + id);
            need.put(GolemTrait.descriptionKey(id), "golem trait " + id);
        });
        forNs(server, GolemMaterial.REGISTRY_KEY, id -> {
            need.put(GolemMaterial.nameKey(id), "golem material " + id);
            need.put(GolemMaterial.descriptionKey(id), "golem material " + id);
        });
        forNs(server, GolemAddon.REGISTRY_KEY, id -> {
            need.put(GolemPart.nameKey("addon", id), "golem addon " + id);
            need.put(GolemPart.descriptionKey("addon", id), "golem addon " + id);
        });
        TTWandParts.caps().keySet().forEach(id -> {
            if (NS.equals(id.getNamespace())) need.put("wand.thaumaturge.cap." + id.getPath(), "wand cap " + id);
        });
        TTWandParts.rods().keySet().forEach(id -> {
            if (NS.equals(id.getNamespace())) need.put("wand.thaumaturge.rod." + id.getPath().replaceFirst("_staff$", ""), "wand rod " + id);
        });

        Language live = Language.getInstance();
        int missing = 0;
        for (Map.Entry<String, String> e : need.entrySet()) {
            if (lang.containsKey(e.getKey()) || live.has(e.getKey())) continue;
            failures.add("Missing lang key " + e.getKey() + " (" + e.getValue() + ")");
            missing++;
        }
        ArsThaumaturgia.LOGGER.info("LangSelfTest: {} keys checked, {} missing, {} en_us entries loaded", need.size(), missing, lang.size());
        if (need.size() < 200) failures.add("LangSelfTest checked only " + need.size() + " keys; registries look empty");
    }

    private static <T> void forNs(MinecraftServer server, ResourceKey<Registry<T>> key, java.util.function.Consumer<ResourceLocation> action) {
        server.registryAccess().registry(key).ifPresent(reg -> reg.keySet().forEach(id -> {
            if (NS.equals(id.getNamespace())) action.accept(id);
        }));
    }

    /** Ars Nouveau wraps these keys in its own prefix, so the lang value must be the bare name the class declares. */
    private static void sameAs(Map<String, String> lang, String key, String declared, String where, List<String> failures) {
        String value = lang.get(key);
        if (value != null && declared != null && !declared.isEmpty() && !declared.equals(value)) {
            failures.add("Lang " + key + " is \"" + value + "\" but " + where + " is named \"" + declared + "\" (the prefix is added by Ars Nouveau)");
        }
    }

    private static void walk(Component c, String where, Map<String, String> need) {
        if (c == null) return;
        if (c.getContents() instanceof TranslatableContents t) {
            if (t.getFallback() == null) need.putIfAbsent(t.getKey(), where);
            for (Object a : t.getArgs()) {
                if (a instanceof Component ac) walk(ac, where, need);
            }
        }
        for (Component s : c.getSiblings()) walk(s, where, need);
    }

    private static Map<String, String> loadAllEnUs() {
        Map<String, String> out = new HashMap<>();
        ModList.get().getModFiles().forEach(info -> {
            try {
                Path assets = info.getFile().findResource("assets");
                if (!Files.isDirectory(assets)) return;
                try (Stream<Path> dirs = Files.list(assets)) {
                    dirs.forEach(d -> {
                        Path f = d.resolve("lang").resolve("en_us.json");
                        if (Files.isRegularFile(f)) {
                            try (InputStream in = Files.newInputStream(f)) {
                                read(in, out);
                            } catch (Exception ignored) {
                            }
                        }
                    });
                }
            } catch (Exception ignored) {
            }
        });
        try {
            Enumeration<URL> urls = LangSelfTest.class.getClassLoader().getResources("assets/minecraft/lang/en_us.json");
            while (urls.hasMoreElements()) {
                try (InputStream in = urls.nextElement().openStream()) {
                    read(in, out);
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void read(InputStream in, Map<String, String> out) {
        JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        o.entrySet().forEach(e -> {
            if (e.getValue().isJsonPrimitive()) out.put(e.getKey(), e.getValue().getAsString());
        });
    }
}
