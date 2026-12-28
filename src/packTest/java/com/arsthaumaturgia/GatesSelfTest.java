package com.arsthaumaturgia;

import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.critter.CritterEvents;
import com.arsthaumaturgia.data.ATProgression;
import com.arsthaumaturgia.item.SourceFocusItem;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.block.ScribesBlock;
import com.hollingsworth.arsnouveau.common.block.ThreePartBlock;
import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.block.tile.ScribesTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe;
import com.hollingsworth.arsnouveau.common.crafting.recipes.GlyphRecipe;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectIgnite;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ModEntities;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.ResearchParent;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanTarget;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.research.note.ResearchNoteData;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The chapters ask for progress in both mods: the book has no dead ends, every chapter waits for both halves, and every
 * gated thing is locked before its chapter and open after it.
 */
final class GatesSelfTest {
    private static final String NS = ArsThaumaturgia.MODID;
    private static final ResourceLocation UNLOCK = ArsThaumaturgia.id("unlock_ars_thaumaturgia");
    private static final ResourceLocation BOOK = ArsThaumaturgia.id("ars_thaumaturgia");
    private static final ResourceLocation MILESTONES = ArsThaumaturgia.id("milestones");

    private final MinecraftServer server;
    private final ServerLevel level;
    private final List<String> failures;
    private final BlockPos base;
    private final List<ServerPlayer> online = new ArrayList<>();
    private final List<Component> said = new ArrayList<>();
    private int checks;

    private GatesSelfTest(ServerLevel level, List<String> failures) {
        this.server = level.getServer();
        this.level = level;
        this.failures = failures;
        this.base = level.getSharedSpawnPos().offset(0, 0, 160).atY(230);
    }

    static void run(ServerLevel level, List<String> failures) {
        var test = new GatesSelfTest(level, failures);
        level.getChunkAt(test.base);
        test.scene("book", test::book);
        test.scene("fresh player", test::freshPlayer);
        test.scene("four states", test::fourStates);
        test.scene("apparatus", test::apparatus);
        test.scene("glyphs", test::glyphs);
        test.scene("foci", test::foci);
        test.scene("rituals", test::rituals);
        test.scene("familiar bindings", test::bindings);
        test.scene("summoning offerings", test::summoning);
        test.scene("crystal essences", test::imbuement);
        if (net.neoforged.fml.ModList.get().isLoaded("thaumaturgictinkerer") && com.arsthaumaturgia.config.ATFeatures.COMPAT_TINKERER.on()) test.scene("spell book enchantments", () -> Tinkerer.enchantments(test));
        test.scene("courier", test::courier);
        test.scene("old world", test::oldWorld);
        test.scene("reload", test::reload);
        ArsThaumaturgia.LOGGER.info("SELFTEST gates: {} checks", test.checks);
    }

    private interface Scene {
        void play() throws Exception;
    }

    private void scene(String name, Scene scene) {
        int before = failures.size();
        clear();
        try {
            scene.play();
        } catch (Throwable t) {
            failures.add("gates, " + name + ": " + t);
            ArsThaumaturgia.LOGGER.error("Gates scene {} threw", name, t);
        }
        for (ServerPlayer player : List.copyOf(online)) logout(player);
        clear();
        ArsThaumaturgia.LOGGER.info("SELFTEST gates {}: {}", name, failures.size() == before ? "ok" : "FAILED");
    }

    private void check(boolean ok, String message) {
        checks++;
        if (!ok) failures.add("gates, " + message);
    }

    // --- the book ---

    private Map<ResourceLocation, IResearchEntry> all() {
        Map<ResourceLocation, IResearchEntry> out = new TreeMap<>();
        level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).entrySet().forEach(e -> out.put(e.getKey().location(), e.getValue()));
        return out;
    }

    private static boolean in(IResearchEntry entry, ResourceLocation category) {
        return entry.category().unwrapKey().map(key -> key.location().equals(category)).orElse(false);
    }

    /** Every chapter of ours but the first. */
    private Map<ResourceLocation, IResearchEntry> chapters() {
        Map<ResourceLocation, IResearchEntry> out = all();
        out.entrySet().removeIf(e -> !in(e.getValue(), BOOK) || e.getKey().equals(UNLOCK));
        return out;
    }

    private Set<ResourceLocation> milestonesOf(IResearchEntry entry) {
        Set<ResourceLocation> out = new LinkedHashSet<>();
        for (var stage : entry.stages()) for (var id : stage.requiredResearch()) if (id.getPath().startsWith("milestone_")) out.add(id);
        return out;
    }

    private static Set<ResourceLocation> needs(IResearchEntry entry) {
        Set<ResourceLocation> out = new LinkedHashSet<>();
        entry.parents().stream().map(ResearchParent::id).forEach(out::add);
        entry.stages().forEach(stage -> out.addAll(stage.requiredResearch()));
        return out;
    }

    private Set<ResourceLocation> ancestors(ResourceLocation id, Map<ResourceLocation, IResearchEntry> all) {
        Set<ResourceLocation> seen = new LinkedHashSet<>();
        List<ResourceLocation> open = new ArrayList<>(List.of(id));
        while (!open.isEmpty()) {
            IResearchEntry entry = all.get(open.removeLast());
            if (entry == null) continue;
            for (var parent : entry.parents()) if (seen.add(parent.id())) open.add(parent.id());
        }
        return seen;
    }

    /** One file of a chapter or recipe, and what has to hold for the game to load it. */
    private record Version(JsonObject json, List<JsonObject> conditions) {}

    /** Every file of ours under {@code folder}, the plain one first and then the ones other switches put in its place. */
    private static Map<ResourceLocation, List<Version>> versions(String folder) throws Exception {
        var file = net.neoforged.fml.ModList.get().getModFileById(NS).getFile();
        Map<String, List<JsonObject>> packs = new java.util.LinkedHashMap<>();
        packs.put("", List.of());
        try (var reader = java.nio.file.Files.newBufferedReader(file.findResource("pack.mcmeta"))) {
            var overlays = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("neoforge:overlays");
            for (var entry : overlays.getAsJsonArray("entries")) {
                packs.put(entry.getAsJsonObject().get("directory").getAsString() + "/", conditions(entry.getAsJsonObject()));
            }
        }
        Map<ResourceLocation, List<Version>> out = new TreeMap<>();
        for (var pack : packs.entrySet()) {
            var root = file.findResource(pack.getKey() + "data/" + NS + "/" + folder);
            if (!java.nio.file.Files.isDirectory(root)) continue;
            List<java.nio.file.Path> paths;
            try (var walk = java.nio.file.Files.walk(root)) {
                paths = walk.filter(p -> p.toString().endsWith(".json")).toList();
            }
            for (var path : paths) {
                String name = root.relativize(path).toString().replace('\\', '/');
                try (var reader = java.nio.file.Files.newBufferedReader(path)) {
                    out.computeIfAbsent(ArsThaumaturgia.id(name.substring(0, name.length() - 5)), k -> new ArrayList<>())
                            .add(new Version(JsonParser.parseReader(reader).getAsJsonObject(), pack.getValue()));
                }
            }
        }
        return out;
    }

    private static List<JsonObject> conditions(JsonObject json) {
        List<JsonObject> out = new ArrayList<>();
        if (json.has("neoforge:conditions")) json.getAsJsonArray("neoforge:conditions").forEach(c -> out.add(c.getAsJsonObject()));
        return out;
    }

    /** The one thing a condition asks about: a config group, or a mod that is there or not. */
    private static String asks(JsonObject condition) {
        return switch (condition.get("type").getAsString()) {
            case "ars_thaumaturgia:feature" -> "group " + condition.get("feature").getAsString();
            case "neoforge:mod_loaded" -> "mod " + condition.get("modid").getAsString();
            case "neoforge:item_exists" -> "mod " + ResourceLocation.parse(condition.get("item").getAsString()).getNamespace();
            default -> null;
        };
    }

    private static void collect(JsonObject condition, Set<String> into) {
        String asks = asks(condition);
        if (asks != null) into.add(asks);
        if (condition.has("value")) collect(condition.getAsJsonObject("value"), into);
        if (condition.has("values")) condition.getAsJsonArray("values").forEach(c -> collect(c.getAsJsonObject(), into));
    }

    private static boolean holds(JsonObject condition, Set<String> on) {
        String asks = asks(condition);
        if (asks != null) return on.contains(asks);
        return switch (condition.get("type").getAsString()) {
            case "neoforge:not" -> !holds(condition.getAsJsonObject("value"), on);
            case "neoforge:or" -> condition.getAsJsonArray("values").asList().stream().anyMatch(c -> holds(c.getAsJsonObject(), on));
            case "neoforge:and" -> condition.getAsJsonArray("values").asList().stream().allMatch(c -> holds(c.getAsJsonObject(), on));
            default -> throw new IllegalStateException("The test cannot judge " + condition);
        };
    }

    private static boolean all(List<JsonObject> conditions, Set<String> on) {
        return conditions.stream().allMatch(c -> holds(c, on));
    }

    /** What the game loads for this file with these groups and mods, or null for nothing. */
    @org.jetbrains.annotations.Nullable
    private static JsonObject loaded(List<Version> versions, Set<String> on) {
        JsonObject out = null;
        for (var version : versions) if (all(version.conditions(), on)) out = version.json();
        return out != null && all(conditions(out), on) ? out : null;
    }

    private static List<ResourceLocation> parentsIn(JsonObject chapter) {
        List<ResourceLocation> out = new ArrayList<>();
        chapter.getAsJsonArray("parents").forEach(p -> out.add(ResourceLocation.parse(p.getAsString().replace("~", "").replaceAll("@.*", ""))));
        return out;
    }

    private static List<ResourceLocation> inStages(JsonObject chapter, String key) {
        List<ResourceLocation> out = new ArrayList<>();
        for (var stage : chapter.getAsJsonArray("stages")) {
            if (stage.getAsJsonObject().has(key)) stage.getAsJsonObject().getAsJsonArray(key).forEach(r -> out.add(ResourceLocation.parse(r.getAsString())));
        }
        return out;
    }

    /** With any mix of config groups and mods, a chapter that shows has its parents, its milestones and its recipes. */
    private void switches() throws Exception {
        var chapters = versions("thaumaturge/research_entry");
        var recipes = versions("recipe");
        check(chapters.size() > 40 && recipes.size() > 60, "only " + chapters.size() + " chapter and " + recipes.size() + " recipe files were found");
        int pairs = 0;
        for (var e : chapters.entrySet()) {
            Set<ResourceLocation> ups = new LinkedHashSet<>(), crafts = new LinkedHashSet<>();
            for (var version : e.getValue()) {
                ups.addAll(parentsIn(version.json()));
                ups.addAll(inStages(version.json(), "required_research"));
                crafts.addAll(inStages(version.json(), "recipes"));
            }
            for (var up : ups) if (up.getNamespace().equals(NS)) {
                pairs++;
                pair(e.getKey(), e.getValue(), up, chapters.getOrDefault(up, List.of()), false);
            }
            for (var craft : crafts) if (craft.getNamespace().equals(NS)) {
                pairs++;
                pair(e.getKey(), e.getValue(), craft, recipes.getOrDefault(craft, List.of()), true);
            }
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST gates: {} links between {} chapters and {} recipes hold with any groups off", pairs, chapters.size(), recipes.size());
    }

    private void pair(ResourceLocation id, List<Version> chapter, ResourceLocation other, List<Version> needed, boolean recipe) {
        Set<String> found = new java.util.TreeSet<>();
        for (var list : List.of(chapter, needed)) for (var version : list) {
            version.conditions().forEach(c -> collect(c, found));
            conditions(version.json()).forEach(c -> collect(c, found));
        }
        List<String> asked = List.copyOf(found);
        for (int mix = 0; mix < 1 << asked.size(); mix++) {
            Set<String> on = new LinkedHashSet<>();
            for (int i = 0; i < asked.size(); i++) if ((mix >> i & 1) == 1) on.add(asked.get(i));
            JsonObject shown = loaded(chapter, on);
            if (shown == null) continue;
            boolean wants = recipe ? inStages(shown, "recipes").contains(other)
                    : parentsIn(shown).contains(other) || inStages(shown, "required_research").contains(other);
            if (!wants || loaded(needed, on) != null) continue;
            check(false, id + " shows without " + other + " when only " + on + " of " + asked + " are there");
            return;
        }
        checks++;
    }

    private void book() throws Exception {
        var all = all();
        var chapters = chapters();
        check(chapters.size() >= (net.neoforged.fml.ModList.get().isLoaded("thaumaturgicbases") ? 37 : 35), "the book has only " + chapters.size() + " chapters");
        Map<String, ResourceLocation> places = new HashMap<>();
        for (var e : chapters.entrySet()) {
            ResourceLocation id = e.getKey();
            for (var need : needs(e.getValue())) check(all.containsKey(need), id + " waits for " + need + ", which is not there");
            check(!milestonesOf(e.getValue()).isEmpty(), id + " asks for nothing from Ars Nouveau");
            check(e.getValue().parents().stream().anyMatch(p -> !p.id().equals(UNLOCK)), id + " asks for nothing from Thaumaturge");
            check(ancestors(id, all).stream().anyMatch(p -> !p.getNamespace().equals(NS)), id + " has no Thaumaturge chapter behind it");
            check(theories(e.getValue()) > 0, id + " costs no theory");
            for (var stage : e.getValue().stages()) for (var recipe : stage.recipes()) {
                check(level.getRecipeManager().byKey(recipe).isPresent(), id + " shows the recipe " + recipe + ", which is not loaded");
            }
            var other = places.put(e.getValue().column() + "," + e.getValue().row(), id);
            check(other == null, id + " lies on top of " + other);
        }
        check(places.get(all.get(UNLOCK).column() + "," + all.get(UNLOCK).row()) == null, "a chapter lies on top of the first one");
        cycles(all);

        switches();

        Map<ResourceLocation, JsonObject> files = new HashMap<>();
        var lister = FileToIdConverter.json("thaumaturge/research_entry");
        for (var e : lister.listMatchingResources(server.getResourceManager()).entrySet()) {
            if (!e.getKey().getNamespace().equals(NS)) continue;
            try (var reader = e.getValue().openAsReader()) {
                files.put(lister.fileToId(e.getKey()), JsonParser.parseReader(reader).getAsJsonObject());
            }
        }

        // Every milestone hangs on a real advancement and is used.
        Set<ResourceLocation> used = new HashSet<>();
        files.values().forEach(json -> json.getAsJsonArray("stages").forEach(stage -> {
            if (stage.getAsJsonObject().has("required_research")) {
                stage.getAsJsonObject().getAsJsonArray("required_research").forEach(r -> used.add(ResourceLocation.parse(r.getAsString())));
            }
        }));
        for (var e : ATProgression.MILESTONES.entries().entrySet()) {
            var entry = all.get(e.getValue().research());
            check(entry != null && in(entry, MILESTONES), "milestone " + e.getKey() + " grants " + e.getValue().research() + ", which is not a milestone entry");
            check(used.contains(e.getValue().research()), "no chapter asks for milestone " + e.getKey());
            for (var advancement : e.getValue().advancements()) {
                check(server.getAdvancements().get(advancement) != null, "milestone " + e.getKey() + " waits for " + advancement + ", which is not there");
            }
        }

        // Every gate names a real thing, and a chapter that exists whenever the thing can be made.
        var recipes = versions("recipe");
        var enchantments = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        for (var file : ATProgression.GATES.entries().entrySet()) for (var gate : file.getValue().entrySet()) {
            check(files.containsKey(gate.getValue()), "a gate names the chapter " + gate.getValue() + ", which has no file");
            if (BuiltInRegistries.ITEM.containsKey(gate.getKey()) || recipes.containsKey(gate.getKey()) || enchantments.containsKey(gate.getKey()) || files.getOrDefault(gate.getValue(), new JsonObject()).has("neoforge:conditions")) continue;
            check(false, "the " + file.getKey().getPath() + " gate for " + gate.getKey() + " names nothing");
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST gates: {} chapters, {} milestones", chapters.size(), ATProgression.MILESTONES.entries().size());
    }

    private void cycles(Map<ResourceLocation, IResearchEntry> all) {
        Set<ResourceLocation> done = new HashSet<>();
        for (var id : all.keySet()) if (id.getNamespace().equals(NS)) cycle(id, all, new ArrayList<>(), done);
    }

    private void cycle(ResourceLocation id, Map<ResourceLocation, IResearchEntry> all, List<ResourceLocation> path, Set<ResourceLocation> done) {
        if (path.contains(id)) {
            check(false, "chapters wait for each other: " + path + " then " + id);
            return;
        }
        if (!done.add(id) || !all.containsKey(id)) return;
        path.add(id);
        for (var need : needs(all.get(id))) cycle(need, all, path, done);
        path.removeLast();
    }

    // --- playing through ---

    private static int theories(IResearchEntry entry) {
        int count = 0;
        for (var stage : entry.stages()) for (var need : stage.requiredKnowledge()) if (need.type() == KnowledgeType.THEORY) count++;
        return count;
    }

    /** The finished research notes a chapter asks for. */
    private void study(ServerPlayer player, ResourceLocation id, IResearchEntry entry) {
        for (int i = 0; i < theories(entry); i++) PlayerResearchAccess.of(player).learn(ResearchNoteData.learnKey(id, i));
    }

    /** What the book does when a chapter is opened and its button is pressed. */
    private boolean read(ServerPlayer player, ResourceLocation id, IResearchEntry entry) {
        // A chapter opened earlier and stuck on a milestone stays open, so it is only asked for once.
        if (!PlayerResearchAccess.of(player).knows(id) && !ResearchManager.unlockRequested(player, id)) return false;
        for (int i = 0; i < entry.stages().size(); i++) {
            if (PlayerResearchAccess.of(player).hasCompleted(id)) break;
            if (!ResearchManager.advanceStage(player, id)) break;
        }
        return PlayerResearchAccess.of(player).hasCompleted(id);
    }

    /** Finishes everything that is open right now. Thaumaturge's own chapters only have to be reachable. */
    private Set<ResourceLocation> readAll(ServerPlayer player) {
        var research = PlayerResearchAccess.of(player);
        Set<ResourceLocation> ours = new TreeSet<>();
        boolean moved = true;
        while (moved) {
            moved = false;
            for (var e : all().entrySet()) {
                ResourceLocation id = e.getKey();
                if (research.hasCompleted(id) || in(e.getValue(), MILESTONES)) continue;
                var gate = e.getValue().category().value().requiredResearch();
                if (gate.isPresent() && !gate.get().equals(id) && !research.hasCompleted(gate.get())) continue;
                if (!e.getValue().parents().stream().allMatch(p -> p.isSatisfiedBy(research))) continue;
                if (id.equals(UNLOCK)) continue;
                if (id.getNamespace().equals(NS)) {
                    study(player, id, e.getValue());
                    if (!read(player, id, e.getValue())) continue;
                    ours.add(id);
                } else ResearchManager.complete(player, id);
                moved = true;
            }
        }
        return ours;
    }

    private void award(ServerPlayer player, ResourceLocation id) {
        AdvancementHolder holder = server.getAdvancements().get(id);
        if (holder == null) {
            check(false, "there is no advancement " + id);
            return;
        }
        for (String criterion : holder.value().criteria().keySet()) player.getAdvancements().award(holder, criterion);
    }

    /** Parents of other mods' chapters that are no chapters themselves: things scanned or met in the world. Ours may never lean on one. */
    private void learnFinds(ServerPlayer player) {
        var chapters = all();
        for (var e : chapters.entrySet()) for (var parent : e.getValue().parents()) {
            if (chapters.containsKey(parent.id())) continue;
            if (e.getKey().getNamespace().equals(NS)) check(false, e.getKey() + " waits for " + parent.id() + ", which is no chapter");
            else ResearchManager.complete(player, parent.id());
        }
    }

    private void freshPlayer() {
        var player = login("ATFresh", UUID.randomUUID());
        var research = PlayerResearchAccess.of(player);
        check(!research.hasCompleted(UNLOCK), "a fresh player already had the chapter list");
        // Thaumaturge gives these for the first dream and for making the Thaumonomicon.
        ResearchManager.complete(player, ResourceLocation.parse("thaumaturge:gotdream"));
        ResearchManager.complete(player, ResourceLocation.parse("thaumaturge:gotthaumonomicon"));
        learnFinds(player);
        check(readAll(player).isEmpty(), "a fresh player finished chapters before scanning anything");
        ScanningManager.scan(player, ScanTarget.stack(new ItemStack(ItemsRegistry.SOURCE_GEM.get())));
        check(research.hasCompleted(UNLOCK), "scanning a Source Gem did not open the chapter list");
        check(readAll(player).isEmpty(), "chapters were finished with no progress in Ars Nouveau");
        Set<ResourceLocation> left = new TreeSet<>(chapters().keySet());
        int steps = 0;
        for (var milestone : ATProgression.MILESTONES.entries().values()) {
            check(!research.hasCompleted(milestone.research()), milestone.research() + " was met before its advancement");
            award(player, milestone.advancements().getFirst());
            check(research.hasCompleted(milestone.research()), "earning " + milestone.advancements().getFirst() + " did not count for " + milestone.research());
            var read = readAll(player);
            left.removeAll(read);
            steps++;
            ArsThaumaturgia.LOGGER.info("SELFTEST gates: after {} a fresh player read {}", milestone.research().getPath(), read);
        }
        check(left.isEmpty(), "a fresh player never reached " + left);
        check(steps == 19, "there were " + steps + " milestones, not 19");
    }

    private void fourStates() {
        var player = login("ATStates", UUID.randomUUID());
        var research = PlayerResearchAccess.of(player);
        var all = all();
        for (var e : chapters().entrySet()) {
            ResourceLocation id = e.getKey();
            var entry = e.getValue();
            for (int state = 0; state < 4; state++) {
                boolean thaumaturge = (state & 1) != 0, ars = (state & 2) != 0;
                research.wipe();
                ResearchManager.complete(player, UNLOCK);
                if (thaumaturge) {
                    for (var parent : ancestors(id, all)) ResearchManager.complete(player, parent);
                    study(player, id, entry);
                }
                if (ars) milestonesOf(entry).forEach(m -> ResearchManager.complete(player, m));
                boolean done = read(player, id, entry);
                check(done == (thaumaturge && ars), id + (done ? " opened" : " stayed shut") + " with Thaumaturge progress " + thaumaturge + " and Ars progress " + ars);
            }
            // Each single milestone counts.
            for (var missing : milestonesOf(entry)) {
                research.wipe();
                ResearchManager.complete(player, UNLOCK);
                ancestors(id, all).forEach(p -> ResearchManager.complete(player, p));
                study(player, id, entry);
                milestonesOf(entry).stream().filter(m -> !m.equals(missing)).forEach(m -> ResearchManager.complete(player, m));
                check(!read(player, id, entry), id + " opened without " + missing);
            }
            // So does the theory.
            research.wipe();
            ResearchManager.complete(player, UNLOCK);
            ancestors(id, all).forEach(p -> ResearchManager.complete(player, p));
            milestonesOf(entry).forEach(m -> ResearchManager.complete(player, m));
            check(!read(player, id, entry), id + " opened without its theory");
        }
    }

    // --- the gates ---

    private interface Try {
        boolean works() throws Exception;
    }

    /** Shut with everything but the chapter, open with only the chapter, and open with the lock switched off. */
    private void gate(ServerPlayer player, String what, ResourceLocation chapter, Try attempt) throws Exception {
        if (!all().containsKey(chapter)) {
            check(true, "");
            return;
        }
        var research = PlayerResearchAccess.of(player);
        research.wipe();
        all().keySet().stream().filter(id -> !id.equals(chapter)).forEach(id -> ResearchManager.complete(player, id));
        research.forget(chapter);
        said.clear();
        check(!attempt.works(), what + " worked without " + chapter);
        check(said.stream().anyMatch(line -> names(line, chapter)), what + " did not say that " + chapter + " is missing, only " + said);
        boolean gating = ATConfig.REQUIRE_RESEARCH_GATING.get();
        try {
            ATConfig.REQUIRE_RESEARCH_GATING.set(false);
            check(attempt.works(), what + " stayed locked with research locks switched off");
        } finally {
            ATConfig.REQUIRE_RESEARCH_GATING.set(gating);
        }
        research.wipe();
        ResearchManager.complete(player, chapter);
        check(attempt.works(), what + " did not work after " + chapter);
    }

    private static boolean names(Component line, ResourceLocation chapter) {
        return line.getContents() instanceof TranslatableContents text && text.getKey().equals("message.ars_thaumaturgia.research_chapter_required")
                && text.getArgs().length == 1 && text.getArgs()[0] instanceof Component title
                && title.getContents() instanceof TranslatableContents name && name.getKey().equals("research." + NS + "." + chapter.getPath() + ".title");
    }

    private Map<ResourceLocation, ResourceLocation> gates(String kind) {
        Map<ResourceLocation, ResourceLocation> out = new TreeMap<>();
        ATProgression.GATES.entries().forEach((id, file) -> {
            if (id.getPath().equals(kind)) out.putAll(file);
        });
        check(!out.isEmpty(), "there are no " + kind + " gates");
        return out;
    }

    private void apparatus() throws Exception {
        var player = login("ATApparatus", UUID.randomUUID());
        for (var gate : gates(ATProgression.APPARATUS).entrySet()) {
            var recipes = level.getRecipeManager().getRecipes().stream().map(RecipeHolder::value)
                    .filter(r -> r instanceof EnchantingApparatusRecipe a && BuiltInRegistries.ITEM.getKey(a.result().getItem()).equals(gate.getKey()))
                    .map(EnchantingApparatusRecipe.class::cast).toList();
            if (recipes.isEmpty()) {
                check(!all().containsKey(gate.getValue()), "no apparatus recipe makes " + gate.getKey());
                continue;
            }
            for (var recipe : recipes) gate(player, "the apparatus recipe for " + gate.getKey(), gate.getValue(), () -> craft(player, recipe));
        }
    }

    /** Lays the recipe out on a real apparatus and clicks it with the reagent. */
    private boolean craft(ServerPlayer player, EnchantingApparatusRecipe recipe) {
        clear();
        put(base, BlockRegistry.ARCANE_CORE_BLOCK.get().defaultBlockState());
        BlockPos top = base.above();
        put(top, BlockRegistry.ENCHANTING_APP_BLOCK.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        put(base.offset(4, 0, 0), BlockRegistry.CREATIVE_SOURCE_JAR.get().defaultBlockState());
        List<BlockPos> spots = List.of(top.offset(2, 0, 0), top.offset(-2, 0, 0), top.offset(0, 0, 2), top.offset(0, 0, -2),
                top.offset(2, 0, 2), top.offset(-2, 0, -2), top.offset(2, 0, -2), top.offset(-2, 0, 2));
        for (int i = 0; i < recipe.pedestalItems().size(); i++) {
            put(spots.get(i), BlockRegistry.ARCANE_PEDESTAL.get().defaultBlockState());
            ((ArcanePedestalTile) level.getBlockEntity(spots.get(i))).setStack(recipe.pedestalItems().get(i).getItems()[0].copyWithCount(1));
        }
        RealPathSelfTest.stand(player, base.offset(1, 0, 3));
        ItemStack held = recipe.reagent().getItems()[0].copyWithCount(1);
        click(player, held, top);
        boolean crafting = ((EnchantingApparatusTile) level.getBlockEntity(top)).isCrafting;
        check(crafting == player.getMainHandItem().isEmpty(), "the apparatus " + (crafting ? "left" : "took") + " the reagent for " + recipe.result());
        return crafting;
    }

    private void glyphs() throws Exception {
        var player = login("ATGlyphs", UUID.randomUUID());
        for (var gate : gates(ATProgression.GLYPHS).entrySet()) {
            var holder = level.getRecipeManager().byKey(gate.getKey()).orElse(null);
            // The summon glyphs are infusions, and the altar itself waits for their chapter.
            var infusion = level.getRecipeManager().byKey(gate.getKey().withPrefix("infusion/")).orElse(null);
            if (holder == null && infusion != null && infusion.value() instanceof InfusionRecipe altar) {
                check(altar.researchGate().filter(g -> !g.negate() && g.entry().equals(gate.getValue())).isPresent(),
                        "infusing " + gate.getKey() + " does not wait for " + gate.getValue());
                continue;
            }
            if (holder == null || !(holder.value() instanceof GlyphRecipe value)) {
                check(false, "no scribing recipe makes " + gate.getKey());
                continue;
            }
            var recipe = new RecipeHolder<>(holder.id(), value);
            gate(player, "scribing " + gate.getKey(), gate.getValue(), () -> {
                var table = new ScribesTile(BlockPos.ZERO, BlockRegistry.SCRIBES_BLOCK.get().defaultBlockState().setValue(ScribesBlock.PART, ThreePartBlock.HEAD));
                player.giveExperiencePoints(value.getExp() + 20);
                int before = ScribesTile.getTotalPlayerExperience(player);
                table.setRecipe(recipe, player);
                if (table.recipe == null) check(ScribesTile.getTotalPlayerExperience(player) == before, "a locked " + gate.getKey() + " cost experience");
                return table.recipe == recipe;
            });
        }
    }

    private void foci() throws Exception {
        var player = login("ATFoci", UUID.randomUUID());
        for (var gate : gates(ATProgression.FOCI).entrySet()) {
            var item = (SourceFocusItem) BuiltInRegistries.ITEM.get(gate.getKey());
            gate(player, "binding " + gate.getKey(), gate.getValue(), () -> {
                var paper = new ItemStack(ItemsRegistry.SPELL_PARCHMENT.get());
                paper.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(MethodSelf.INSTANCE, EffectIgnite.INSTANCE)));
                player.setItemInHand(InteractionHand.OFF_HAND, paper);
                player.setShiftKeyDown(true);
                RealPathSelfTest.use(player, new ItemStack(item));
                player.setShiftKeyDown(false);
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                return player.getMainHandItem().has(ATRegistry.BOUND_ARS_SPELL.get());
            });
            // A focus that was bound by someone else waits for the same chapter.
            var bound = new ItemStack(item);
            item.bindSpell(bound, new Spell(MethodSelf.INSTANCE, EffectIgnite.INSTANCE), null);
            var research = PlayerResearchAccess.of(player);
            all().keySet().stream().filter(id -> !id.equals(gate.getValue())).forEach(id -> ResearchManager.complete(player, id));
            research.forget(gate.getValue());
            check(SourceFocusItem.missingChapter(player, bound).filter(gate.getValue()::equals).isPresent(), gate.getKey() + " casts without its chapter");
            ResearchManager.complete(player, gate.getValue());
            check(SourceFocusItem.missingChapter(player, bound).isEmpty(), gate.getKey() + " does not cast after its chapter");
        }
    }

    private void rituals() throws Exception {
        var player = login("ATRituals", UUID.randomUUID());
        // Eldritch Scrying marks a node, and none has to be near for the lock to be looked at.
        for (var gate : gates(ATProgression.RITUALS).entrySet()) {
            if (!RitualRegistry.getRitualMap().containsKey(gate.getKey())) {
                // A boss that is called without a tablet of its own. Its block or its call asks for the chapter.
                var known = PlayerResearchAccess.of(player);
                known.forget(gate.getValue());
                check(ATResearchGate.missingChapter(player, ATProgression.RITUALS, gate.getKey()).filter(gate.getValue()::equals).isPresent(),
                        gate.getKey() + " comes without its chapter");
                ResearchManager.complete(player, gate.getValue());
                check(ATResearchGate.missingChapter(player, ATProgression.RITUALS, gate.getKey()).isEmpty(), gate.getKey() + " does not come after its chapter");
                continue;
            }
            gate(player, "starting " + gate.getKey(), gate.getValue(), () -> {
                var tile = brazier(gate.getKey());
                RealPathSelfTest.stand(player, base.offset(0, 0, 2));
                click(player, ItemStack.EMPTY, base);
                return tile.ritual != null && tile.ritual.isRunning();
            });
            var research = PlayerResearchAccess.of(player);
            research.forget(gate.getValue());
            var tile = brazier(gate.getKey());
            click(player, ItemStack.EMPTY, base);
            check(tile.ritual != null && !tile.ritual.isRunning() && gate.getKey().equals(tile.ritual.getRegistryName()), "a locked " + gate.getKey() + " used up its tablet");
            // Redstone and a golem with a Ritual Seal go by the player who used the brazier last.
            tile.startRitual(null);
            check(tile.ritual != null && !tile.ritual.isRunning(), gate.getKey() + " starts by redstone without its chapter");
            ResearchManager.complete(player, gate.getValue());
            tile.startRitual(null);
            check(tile.ritual != null && tile.ritual.isRunning(), gate.getKey() + " does not start by redstone after its chapter");
        }
        var tile = brazier(ResourceLocation.parse("ars_nouveau:ritual_moonfall"));
        PlayerResearchAccess.of(player).wipe();
        click(player, ItemStack.EMPTY, base);
        check(tile.ritual != null && tile.ritual.isRunning(), "a ritual of Ars Nouveau was locked");
    }

    private RitualBrazierTile brazier(ResourceLocation ritual) {
        clear();
        put(base, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        var tile = (RitualBrazierTile) level.getBlockEntity(base);
        tile.setRitual(ritual);
        // Warp Soothing also asks for an offering, which has nothing to do with its lock.
        ItemStack salts = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:bath_salts")));
        if (tile.ritual.canConsumeItem(salts)) tile.ritual.onItemConsumed(salts);
        return tile;
    }

    /** A Ritual of Binding starts for a Wisp or a Pech only after its chapter, and keeps its tablet until then. */
    private void bindings() throws Exception {
        var player = login("ATBindings", UUID.randomUUID());
        for (var e : Map.of(com.arsthaumaturgia.critter.FamiliarBinding.WISP, com.leclowndu93150.thaumaturge.registry.TTEntities.WISP.get(),
                com.arsthaumaturgia.critter.FamiliarBinding.PECH, com.leclowndu93150.thaumaturge.registry.TTEntities.PECH.get()).entrySet()) {
            var mob = (net.minecraft.world.entity.Mob) e.getValue().create(level);
            mob.setNoAi(true);
            mob.setNoGravity(true);
            mob.setPersistenceRequired();
            mob.moveTo(base.getX() + 2.5, base.getY(), base.getZ() + 0.5);
            level.addFreshEntity(mob);
            try {
                gate(player, "binding with " + e.getKey(), e.getKey(), () -> {
                    var tile = brazier(com.arsthaumaturgia.critter.FamiliarBinding.RITUAL);
                    RealPathSelfTest.stand(player, base.offset(0, 0, 2));
                    click(player, ItemStack.EMPTY, base);
                    return tile.ritual != null && tile.ritual.isRunning();
                });
            } finally {
                mob.discard();
            }
        }
    }

    /** The offering decides what the Ritual of Summon Animals calls. Without the chapter the ritual waits and keeps the offering. */
    private void summoning() throws Exception {
        var player = login("ATSummoning", UUID.randomUUID());
        var ritual = ResourceLocation.parse("ars_nouveau:ritual_animal_summon");
        int tried = 0;
        for (var gate : gates(ATProgression.SUMMONING).entrySet()) {
            var holder = level.getRecipeManager().byKey(gate.getKey());
            if (holder.isEmpty()) continue;
            var recipe = (com.hollingsworth.arsnouveau.common.crafting.recipes.SummonRitualRecipe) holder.get().value();
            tried++;
            gate(player, "summoning " + gate.getKey(), gate.getValue(), () -> {
                var tile = brazier(ritual);
                tile.ritual.onItemConsumed(recipe.augment.getItems()[0].copy());
                RealPathSelfTest.stand(player, base.offset(0, 0, 2));
                click(player, ItemStack.EMPTY, base);
                boolean byHand = tile.ritual != null && tile.ritual.isRunning();
                tile.startRitual(null);
                check(byHand == (tile.ritual != null && tile.ritual.isRunning()), "redstone called " + gate.getKey() + " without its chapter");
                check(tile.ritual != null && (tile.ritual.isRunning() || tile.ritual.getConsumedItems().size() == 1), "the brazier lost the offering for " + gate.getKey());
                return tile.ritual != null && tile.ritual.isRunning();
            });
        }
        check(tried >= 2, "only " + tried + " summoning recipes were loaded");
        PlayerResearchAccess.of(player).wipe();
        var plain = brazier(ritual);
        click(player, ItemStack.EMPTY, base);
        check(plain.ritual != null && plain.ritual.isRunning(), "summoning plain animals was locked");
    }

    /** A Source Gem only goes into the chamber for an essence after the chapter. A hopper has no research and is let through. */
    private void imbuement() throws Exception {
        var player = login("ATImbuement", UUID.randomUUID());
        var other = login("ATImbuementOther", UUID.randomUUID());
        var gem = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:source_gem")));
        for (var gate : gates(ATProgression.IMBUEMENT).entrySet()) {
            gate(player, "imbuing " + gate.getKey(), gate.getValue(), () -> {
                var chamber = chamber(gate.getKey());
                RealPathSelfTest.stand(player, base.offset(0, 0, 3));
                click(player, gem.copy(), base);
                return chamber.stack.is(gem.getItem()) && chamber.getRecipeNow() != null && chamber.getRecipeNow().id().equals(gate.getKey());
            });
            PlayerResearchAccess.of(player).wipe();
            // Another recipe first, and the pedestals are filled afterwards.
            var chamber = chamber(gate.getKey());
            click(player, new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD), base);
            chamber.stack = gem.copy();
            check(chamber.getRecipeNow() == null, "filling the pedestals late made " + gate.getKey() + " without the chapter");
            chamber.stack = ItemStack.EMPTY;
            chamber.tick();
            chamber.stack = gem.copy();
            check(chamber.getRecipeNow() != null, "a hopper can no longer make " + gate.getKey());

            // Someone who may not use the chamber changes nothing about the item a player set down.
            chamber = chamber(gate.getKey());
            click(player, new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD), base);
            chamber.stack = gem.copy();
            check(chamber.getRecipeNow() == null, "the shard did not lock " + gate.getKey());
            RealPathSelfTest.stand(other, base.offset(0, 0, 3));
            other.setGameMode(GameType.SPECTATOR);
            click(other, ItemStack.EMPTY, base);
            check(chamber.getRecipeNow() == null, "a spectator's click unlocked " + gate.getKey());
            other.setGameMode(GameType.SURVIVAL);
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock> claim = e -> {
                if (e.getEntity() == other) e.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class, claim);
            try {
                click(other, ItemStack.EMPTY, base);
            } finally {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claim);
            }
            check(chamber.getRecipeNow() == null, "a click that a claim refused unlocked " + gate.getKey());
        }
    }

    private com.hollingsworth.arsnouveau.common.block.tile.ImbuementTile chamber(ResourceLocation id) {
        clear();
        var recipe = (com.hollingsworth.arsnouveau.common.crafting.recipes.ImbuementRecipe) level.getRecipeManager().byKey(id).orElseThrow().value();
        put(base, BlockRegistry.IMBUEMENT_BLOCK.get().defaultBlockState());
        List<BlockPos> spots = List.of(base.east(), base.west(), base.north());
        for (int i = 0; i < recipe.pedestalItems.size(); i++) {
            put(spots.get(i), BlockRegistry.ARCANE_PEDESTAL.get().defaultBlockState());
            ((com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile) level.getBlockEntity(spots.get(i))).setStack(recipe.pedestalItems.get(i).getItems()[0].copy());
        }
        return (com.hollingsworth.arsnouveau.common.block.tile.ImbuementTile) level.getBlockEntity(base);
    }

    /** Thaumaturgic Tinkerer classes stay in here. */
    private static final class Tinkerer {
        /** Vis and pillars are not there, so a run that gets past the lock is told by the message that is missing. */
        static void enchantments(GatesSelfTest test) throws Exception {
            var player = test.login("ATEnchants", UUID.randomUUID());
            var registry = test.level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            for (var gate : test.gates(ATProgression.ENCHANTMENTS).entrySet()) {
                test.gate(player, "enchanting " + gate.getKey(), gate.getValue(), () -> {
                    test.clear();
                    test.put(test.base, com.thaumaturgictinkerer.TTKRegistry.ENCHANTER.get().defaultBlockState());
                    var enchanter = (com.thaumaturgictinkerer.enchant.EnchanterBlockEntity) test.level.getBlockEntity(test.base);
                    com.arsthaumaturgia.compat.tinkerer.TinkererCompat.placeOnEnchanter(enchanter,
                            new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:apprentice_spell_book"))), false);
                    // The menu's own call, which the package keeps to itself.
                    var select = enchanter.getClass().getDeclaredMethod("select", net.minecraft.resources.ResourceKey.class);
                    select.setAccessible(true);
                    test.check((boolean) select.invoke(enchanter, registry.getHolder(gate.getKey()).orElseThrow().key()), "the enchanter does not offer " + gate.getKey());
                    int before = test.said.size();
                    enchanter.start(player, new ItemStack(com.leclowndu93150.thaumaturge.registry.TTItems.WAND.get()));
                    return test.said.stream().skip(before).noneMatch(line -> names(line, gate.getValue()));
                });
            }
        }
    }

    /** A Phial only turns a Starbuncle into a courier after its chapter. */
    private void courier() throws Exception {
        var player = login("ATCourier", UUID.randomUUID());
        gate(player, "giving a Starbuncle a Phial", ArsThaumaturgia.id("critter_helpers"),
                () -> CritterEvents.toggleCourier(ModEntities.STARBUNCLE_TYPE.get().create(level), player));
    }

    // --- worlds that are already there ---

    private void oldWorld() {
        var id = UUID.randomUUID();
        var player = login("ATOldWorld", id);
        var foci = ArsThaumaturgia.id("source_foci");
        ResearchManager.complete(player, foci);
        award(player, ResourceLocation.parse("ars_nouveau:novice_spell_book"));
        award(player, ResourceLocation.parse("ars_nouveau:enchanting_apparatus"));
        // What a save from before the milestones looks like.
        for (var milestone : ATProgression.MILESTONES.entries().values()) PlayerResearchAccess.of(player).forget(milestone.research());
        logout(player);
        player = login("ATOldWorld", id);
        var research = PlayerResearchAccess.of(player);
        check(research.hasCompleted(foci), "a finished chapter was lost by logging in again");
        for (var e : ATProgression.MILESTONES.entries().entrySet()) {
            boolean earned = Set.of("novice_spell_book", "enchanting_apparatus").contains(e.getKey().getPath());
            check(research.hasCompleted(e.getValue().research()) == earned, "after logging in to an old world milestone " + e.getKey() + " was " + (earned ? "not met" : "met"));
        }
    }

    private void reload() throws Exception {
        var player = login("ATReload", UUID.randomUUID());
        var research = PlayerResearchAccess.of(player);
        var novice = ArsThaumaturgia.id("milestone_novice_spell_book");
        var tribute = ArsThaumaturgia.id("milestone_wilden_tribute");
        award(player, ResourceLocation.parse("ars_nouveau:novice_spell_book"));
        research.forget(novice);
        var tier = ResourceLocation.parse("ars_thaumaturgia:source_focus_adept");
        var ours = gates(ATProgression.FOCI);
        var before = List.copyOf(server.getPackRepository().getSelectedIds());
        Path pack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("at_gates_test");
        try {
            write(pack.resolve("pack.mcmeta"), """
                    {"pack": {"pack_format": 48, "description": "test"},
                     "filter": {"block": [{"namespace": "ars_nouveau", "path": "advancement/wilden_tribute.json"}]}}""");
            write(pack.resolve("data/ars_thaumaturgia/ars_thaumaturgia/research_gates/foci.json"), """
                    {"ars_thaumaturgia:source_focus_adept": null, "ars_thaumaturgia:source_focus_novice": "ars_thaumaturgia:no_such_chapter"}""");
            write(pack.resolve("data/another_pack/ars_thaumaturgia/research_gates/apparatus.json"), """
                    {"minecraft:stone": "ars_thaumaturgia:source_foci"}""");
            server.getPackRepository().reload();
            List<String> packs = new ArrayList<>(before);
            packs.add("file/at_gates_test");
            check(server.getPackRepository().getAvailableIds().contains("file/at_gates_test"), "the test pack was not found");
            reloadWith(packs);
            check(server.getAdvancements().get(ResourceLocation.parse("ars_nouveau:wilden_tribute")) == null, "the test pack did not remove the advancement");
            check(research.hasCompleted(novice), "a reload did not hand out an earned milestone");
            check(research.hasCompleted(tribute), "a milestone without an advancement is a dead end");
            check(!research.hasCompleted(ArsThaumaturgia.id("milestone_mage_spell_book")), "a reload handed out a milestone nobody earned");
            check(ATProgression.chapterFor(ATProgression.FOCI, tier).isEmpty(), "a pack could not take a gate away");
            check(ATResearchGate.missingChapter(player, ATProgression.FOCI, ResourceLocation.parse("ars_thaumaturgia:source_focus_novice")).isEmpty(), "a gate with a chapter that does not exist stayed shut");
            check(ATProgression.chapterFor(ATProgression.FOCI, ResourceLocation.parse("ars_thaumaturgia:source_focus_archmage")).isPresent(), "a pack lost the gates it did not list");
            check(ATResearchGate.missingChapter(player, ATProgression.APPARATUS, ResourceLocation.parse("minecraft:stone")).isPresent(), "a pack could not add a gate");
            var late = login("ATReloadLate", UUID.randomUUID());
            check(PlayerResearchAccess.of(late).hasCompleted(tribute), "a player who joins later is stuck on a removed advancement");
        } finally {
            reloadWith(before);
            if (Files.exists(pack)) try (var files = Files.walk(pack)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
            }
            server.getPackRepository().reload();
        }
        check(gates(ATProgression.FOCI).equals(ours), "our gates did not come back after the pack was gone");
        check(server.getAdvancements().get(ResourceLocation.parse("ars_nouveau:wilden_tribute")) != null, "the advancement did not come back");
        check(research.hasCompleted(tribute), "a milestone was taken back");
    }

    private void reloadWith(Collection<String> packs) {
        var done = server.reloadResources(packs);
        server.managedBlock(done::isDone);
        done.join();
    }

    private static void write(Path file, String text) throws Exception {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    // --- stage ---

    private void put(BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state);
    }

    private void clear() {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-5, -1, -5), base.offset(5, 4, 5))) {
            level.removeBlockEntity(pos);
            level.setBlock(pos, (pos.getY() < base.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        }
    }

    private void click(ServerPlayer player, ItemStack held, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private ServerPlayer login(String name, UUID id) {
        var profile = new GameProfile(id, name);
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(server, level, profile, cookie.clientInformation()) {
            @Override
            public void displayClientMessage(Component text, boolean bar) {
                said.add(text);
                super.displayClientMessage(text, bar);
            }
        };
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        online.add(player);
        RealPathSelfTest.stand(player, base);
        return player;
    }

    private void logout(ServerPlayer player) {
        online.remove(player);
        server.getPlayerList().remove(player);
    }
}
