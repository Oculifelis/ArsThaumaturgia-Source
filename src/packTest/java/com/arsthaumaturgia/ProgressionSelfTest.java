package com.arsthaumaturgia;

import com.arsthaumaturgia.compat.OptionalCompat;
import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.data.ATDataTables;
import com.arsthaumaturgia.registry.ATCritters;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.api.source.AbstractSourceMachine;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.SummonRitualRecipe;
import com.hollingsworth.arsnouveau.common.entity.goal.amethyst_golem.HarvestClusterGoal;
import com.hollingsworth.arsnouveau.setup.registry.ModEntities;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Can a player get there: every recipe can be made from things that exist in the installed mods, every item can be
 * made or found, every book page draws a recipe, and the blocks do what the book says with the items a player holds.
 */
final class ProgressionSelfTest {
    private static final String NS = ArsThaumaturgia.MODID;
    /** Items of other mods that come from code, not from a recipe or a loot table. */
    // Thaumaturge spawns void seeds directly in RiftCollapse, outside recipe and loot JSON.
    private static final Set<String> FROM_CODE = Set.of("thaumaturge:void_seed", "ars_nouveau:drygmy_shard", "ars_nouveau:wilden_tribute", "thaumaturgicbases:bloody_cloth");

    private final MinecraftServer server;
    private final ServerLevel level;
    private final List<String> failures;
    private final BlockPos base;
    private final Map<ResourceLocation, JsonObject> ours = new TreeMap<>();

    private ProgressionSelfTest(ServerLevel level, List<String> failures) {
        this.server = level.getServer();
        this.level = level;
        this.failures = failures;
        this.base = level.getSharedSpawnPos().offset(0, 0, 90).atY(230);
    }

    static void run(ServerLevel level, List<String> failures) {
        new ProgressionSelfTest(level, failures).runAll();
    }

    private interface Scene {
        void play() throws Exception;
    }

    private void runAll() {
        long time = level.getGameTime();
        read("recipe", (id, json) -> {
            if (NS.equals(id.getNamespace())) ours.put(id, json);
        });
        scene("recipes load", this::recipesLoad);
        scene("brass plates in recipes", this::plates);
        scene("recipes and items reachable", this::reachable);
        scene("book pages", this::bookPages);
        scene("book lists every item", this::bookCoverage);
        scene("infusion Source in the book", this::infusionCosts);
        scene("mining tags", this::miningTags);
        scene("cluster drops", this::clusters);
        scene("summon with a missing creature", this::summonMissing);
        scene("summon recipes name real creatures", this::summonIds);
        if (OptionalCompat.active(OptionalCompat.TAINTED)) scene("umbral sourcelink feeding", this::umbral);
        if (OptionalCompat.active(OptionalCompat.EXPLORATION)) {
            scene("exploration switch, urn", () -> switched(ATConfig.COMPAT_EXPLORATION, this::urn));
            scene("exploration switch, candle", () -> switched(ATConfig.COMPAT_EXPLORATION, this::candle));
        }
        if (OptionalCompat.active(OptionalCompat.TINKERER)) {
            scene("tinkerer switch, sapling", () -> switched(ATConfig.COMPAT_TINKERER, this::sapling));
        }
        clear();
        time(time);
    }

    private void scene(String name, Scene scene) {
        clear();
        int before = failures.size();
        try {
            scene.play();
        } catch (Throwable t) {
            failures.add("progression, " + name + ": " + t);
            ArsThaumaturgia.LOGGER.error("Progression scene {} threw", name, t);
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST progression {}: {}", name, failures.size() == before ? "ok" : "FAILED");
    }

    private void check(boolean ok, String message) {
        if (!ok) failures.add("progression, " + message);
    }

    // --- data ---

    private interface Visitor {
        void visit(ResourceLocation id, JsonObject json);
    }

    private void read(String folder, Visitor visitor) {
        server.getResourceManager().listResources(folder, id -> id.getPath().endsWith(".json")).forEach((file, resource) -> {
            String path = file.getPath().substring(folder.length() + 1, file.getPath().length() - 5);
            try (Reader reader = resource.openAsReader()) {
                visitor.visit(ResourceLocation.fromNamespaceAndPath(file.getNamespace(), path), JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception e) {
                if (NS.equals(file.getNamespace())) failures.add("progression, unreadable " + file + ": " + e);
            }
        });
    }

    private boolean loaded(ResourceLocation id) {
        return server.getRecipeManager().byKey(id).isPresent();
    }

    private void recipesLoad() {
        var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
        for (var e : ours.entrySet()) {
            boolean expected = true;
            if (e.getValue().has("neoforge:conditions")) {
                var conditions = ICondition.LIST_CODEC.parse(ops, e.getValue().get("neoforge:conditions")).getOrThrow();
                expected = conditions.stream().allMatch(c -> c.test(ICondition.IContext.TAGS_INVALID));
            }
            check(loaded(e.getKey()) == expected, "recipe " + e.getKey() + (expected ? " did not load" : " loaded against its conditions"));
        }
        check(ours.size() > 80, "only " + ours.size() + " recipes found");
    }

    /** Our recipes ask for brass as plates, and never for gold. */
    private void plates() {
        ours.forEach((id, json) -> {
            for (String metal : List.of("thaumaturge:ingot_brass", "c:ingots/brass", "minecraft:gold_ingot", "c:ingots/gold")) {
                check(!json.toString().contains('"' + metal + '"'), "recipe " + id + " still asks for " + metal);
            }
        });
        for (String name : List.of("infusion/revolver_frame_sigil", "infusion/spell_whip", "arcane_workbench/brass_mage_robe")) {
            check(ours.get(ArsThaumaturgia.id(name)).toString().contains("c:plates/brass"), name + " asks for no brass plate");
        }
    }

    private void reachable() {
        Set<String> foreign = new HashSet<>(FROM_CODE);
        read("recipe", (id, json) -> {
            if (NS.equals(id.getNamespace()) || !loaded(id)) return;
            for (String key : List.of("result", "results", "output", "outputs")) if (json.has(key)) strings(json.get(key), foreign);
        });
        Set<String> found = new HashSet<>();
        read("loot_table", (id, json) -> {
            if (!NS.equals(id.getNamespace())) strings(json, foreign);
            else if (!id.getPath().startsWith("blocks/")) strings(json, found);
        });
        Set<ResourceLocation> open = new TreeSet<>(ours.keySet());
        open.removeIf(id -> !loaded(id));
        boolean moved = true;
        while (moved) {
            moved = false;
            for (var it = open.iterator(); it.hasNext(); ) {
                JsonObject json = ours.get(it.next());
                if (!missing(json, foreign, found).isEmpty()) continue;
                for (String key : List.of("result", "output")) if (json.has(key)) strings(json.get(key), found);
                it.remove();
                moved = true;
            }
        }
        for (ResourceLocation id : open) failures.add("progression, " + id + " needs what no player can get: " + missing(ours.get(id), foreign, found));
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!NS.equals(id.getNamespace()) || found.contains(id.toString())) continue;
            if (item instanceof com.hollingsworth.arsnouveau.common.items.FamiliarScript) continue; // the Ritual of Binding makes it
            if (Set.of("hex_prismatic_vis_condenser", "praecantatio_crystal_cluster").contains(id.getPath())) continue; // an upgraded condenser, and a grown block that drops crystals
            if (PiecesSelfTest.NO_RECIPE_YET.contains(id.getPath())) continue;
            failures.add("progression, no way to get " + id);
        }
    }

    /** Ingredients of this recipe that nothing gives. Only a list under one ingredient key would be a choice, and ours has none. */
    private Set<String> missing(JsonObject recipe, Set<String> foreign, Set<String> found) {
        Set<String> out = new TreeSet<>();
        for (var e : recipe.entrySet()) {
            if (Set.of("result", "output", "neoforge:conditions", "research", "aspects", "crystals", "mobs", "table").contains(e.getKey())) continue;
            ingredients(e.getValue(), foreign, found, out);
        }
        return out;
    }

    private void ingredients(JsonElement e, Set<String> foreign, Set<String> found, Set<String> out) {
        if (e.isJsonArray()) for (JsonElement c : e.getAsJsonArray()) ingredients(c, foreign, found, out);
        if (!e.isJsonObject()) return;
        JsonObject o = e.getAsJsonObject();
        if (o.has("components") && o.has("items")) {
            var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
            Ingredient ingredient = Ingredient.CODEC.parse(ops, o).getOrThrow();
            String aspect = o.getAsJsonObject("components").has("thaumaturge:crystal_aspect")
                    ? o.getAsJsonObject("components").getAsJsonObject("thaumaturge:crystal_aspect").get("aspect").getAsString() : "";
            if (!aspect.isEmpty() && !ingredient.test(crystal(aspect, 1))) out.add("a real " + aspect + " crystal");
        }
        if (o.has("tag") || o.has("item") || o.has("items")) {
            if (o.has("tag")) {
                var tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(o.get("tag").getAsString()));
                boolean any = BuiltInRegistries.ITEM.getTag(tag).stream().flatMap(t -> t.stream())
                        .anyMatch(h -> gettable(BuiltInRegistries.ITEM.getKey(h.value()).toString(), foreign, found));
                if (!any) out.add("#" + tag.location());
            } else {
                String id = (o.has("item") ? o.get("item") : o.get("items")).getAsString();
                if (!gettable(id, foreign, found)) out.add(id);
            }
            return;
        }
        for (var c : o.entrySet()) ingredients(c.getValue(), foreign, found, out);
    }

    private static boolean gettable(String id, Set<String> foreign, Set<String> found) {
        if (!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id))) return false;
        return id.startsWith("minecraft:") || foreign.contains(id) || found.contains(id);
    }

    private static void strings(JsonElement e, Set<String> out) {
        if (e.isJsonArray()) for (JsonElement c : e.getAsJsonArray()) strings(c, out);
        else if (e.isJsonObject()) for (var c : e.getAsJsonObject().entrySet()) strings(c.getValue(), out);
        else if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) out.add(e.getAsString());
    }

    // --- books ---

    private Map<ResourceLocation, IResearchEntry> entries() {
        Map<ResourceLocation, IResearchEntry> out = new TreeMap<>();
        level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).entrySet().forEach(e -> {
            if (NS.equals(e.getKey().location().getNamespace())) out.put(e.getKey().location(), e.getValue());
        });
        return out;
    }

    /** The recipe kinds Thaumaturge's recipe page draws. Anything else is an empty grid. */
    private static boolean drawable(Recipe<?> recipe) {
        return recipe instanceof com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneShapedCraftingRecipe
                || recipe instanceof com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneShapelessCraftingRecipe
                || recipe instanceof com.leclowndu93150.thaumaturge.content.recipe.SalisMundusRecipe
                || recipe instanceof com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe
                || recipe instanceof com.leclowndu93150.thaumaturge.api.recipe.IInfusionRecipe
                || recipe instanceof net.minecraft.world.item.crafting.SmithingTransformRecipe
                || recipe instanceof ShapedRecipe || recipe instanceof ShapelessRecipe;
    }

    private void bookPages() {
        entries().forEach((entry, research) -> research.stages().forEach(stage -> stage.recipes().forEach(id -> {
            var holder = server.getRecipeManager().byKey(id);
            if (holder.isPresent()) check(drawable(holder.get().value()), "book page " + entry + " shows an empty grid for " + id);
            else check(ours.containsKey(id), "book page " + entry + " names a recipe that does not exist: " + id);
        })));
    }

    /** What a chapter unlocks is on one of its pages, or on a page of the notebook when the book cannot draw it. */
    private void bookCoverage() throws Exception {
        Set<ResourceLocation> shown = new HashSet<>();
        entries().values().forEach(r -> r.stages().forEach(s -> shown.addAll(s.recipes())));
        String notebook;
        try (InputStream in = ArsThaumaturgia.class.getResourceAsStream("/com/arsthaumaturgia/compat/ATDocumentation.class")) {
            notebook = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
        }
        for (ResourceLocation id : ours.keySet()) {
            var holder = server.getRecipeManager().byKey(id);
            if (holder.isEmpty()) continue;
            if (id.getPath().startsWith("apparatus/")) check(notebook.contains(id.getPath()), "no notebook page shows " + id);
            else if (drawable(holder.get().value()) && ours.get(id).has("research")
                    && ours.get(id).getAsJsonObject("research").get("entry").getAsString().startsWith(NS)) {
                check(shown.contains(id), "no book page shows " + id);
            }
        }
    }

    private void infusionCosts() {
        Map<ResourceLocation, IResearchEntry> entries = entries();
        for (var cost : ATDataTables.INFUSION_SOURCE.entries().values()) {
            String number = String.format(java.util.Locale.US, "%,d", ATDataTables.infusionSourceCost(cost.recipe()));
            JsonObject json = ours.get(cost.recipe());
            if (json == null || !json.has("research")) continue;
            var research = entries.get(ResourceLocation.parse(json.getAsJsonObject("research").get("entry").getAsString()));
            if (research == null) continue;
            check(research.stages().stream().anyMatch(s -> Language.getInstance().getOrDefault(s.textKey()).contains(number + " Source")),
                    "the book never says that " + cost.recipe() + " costs " + number + " Source");
        }
    }

    // --- blocks ---

    private void miningTags() {
        BuiltInRegistries.BLOCK.entrySet().forEach(e -> {
            if (!NS.equals(e.getKey().location().getNamespace())) return;
            BlockState state = e.getValue().defaultBlockState();
            if (state.getDestroySpeed(level, base) <= 0) return;
            check(state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_AXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                    || state.is(BlockTags.MINEABLE_WITH_HOE), "no tool mines " + e.getKey().location());
        });
    }

    private void clusters() {
        Block cluster = BuiltInRegistries.BLOCK.get(ArsThaumaturgia.id("praecantatio_crystal_cluster"));
        var size = (IntegerProperty) cluster.getStateDefinition().getProperty("size");
        for (int i : size.getPossibleValues()) {
            clear();
            level.setBlockAndUpdate(base, ATCritters.BUDDING.get("praecantatio").get().defaultBlockState());
            level.setBlock(base.above(), cluster.defaultBlockState().setValue(size, i), Block.UPDATE_CLIENTS);
            var golem = ModEntities.AMETHYST_GOLEM.get().create(level);
            golem.setPos(Vec3.atBottomCenterOf(base.above()));
            golem.buddingBlocks = new ArrayList<>(List.of(base));
            var goal = new HarvestClusterGoal(golem, () -> true);
            check(goal.canUse(), "Amethyst Golem ignores the budding block");
            goal.start();
            for (int t = 0; t < 130 && goal.canContinueToUse(); t++) goal.tick();
            goal.stop();
            ItemStack wanted = crystal("thaumaturge:praecantatio", 1);
            int got = items().stream().filter(s -> ItemStack.isSameItemSameComponents(s, wanted)).mapToInt(ItemStack::getCount).sum();
            check(level.getBlockState(base.above()).isAir(), "Amethyst Golem left the cluster");
            check(got == i + 1, "Amethyst Golem got " + got + " crystals from a cluster of size " + i + ", not " + (i + 1));
        }
    }

    private void umbral() {
        place("ars_thaumaturgia:umbral_sourcelink", base);
        var link = (AbstractSourceMachine) level.getBlockEntity(base);
        ItemEntity ignis = drop(crystal("thaumaturge:ignis", 3));
        ItemEntity vitium = drop(crystal("thaumaturge:vitium", 2));
        ItemEntity alienis = drop(crystal("thaumaturge:alienis", 1));
        tick(base, 200, () -> !vitium.isAlive() && !alienis.isAlive());
        check(!vitium.isAlive() && !alienis.isAlive(), "umbral sourcelink left Vitium and Alienis crystals on the ground");
        check(link.getSource() == 36, "two Vitium and one Alienis crystal made " + link.getSource() + " Source, not 36");
        tick(base, 40, () -> false);
        check(ignis.isAlive() && ignis.getItem().getCount() == 3, "umbral sourcelink ate Ignis crystals");
    }

    // --- summoning ---

    private void summonIds() {
        for (var holder : server.getRecipeManager().getRecipes()) {
            if (!NS.equals(holder.id().getNamespace()) || !(holder.value() instanceof SummonRitualRecipe recipe)) continue;
            check(recipe.mobs.unwrap().stream().anyMatch(m -> BuiltInRegistries.ENTITY_TYPE.containsKey(m.mob())), holder.id() + " can summon nothing");
        }
        JsonObject cloth = ours.get(ArsThaumaturgia.id("summon_ritual/crimson_gunners"));
        Set<String> named = new HashSet<>();
        strings(cloth.get("mobs"), named);
        check(named.equals(Set.of("thaumaturgicconcilium:crimson_duelist", "thaumaturgicconcilium:crimson_seer", "thaumaturgicconcilium:crimson_bloodletter")),
                "Bloody Cloth calls " + named + ", not the Duelists, Seers and Bloodletters of the notebook");
        if (!ModList.get().isLoaded("thaumaturgicconcilium")) {
            check(!loaded(ArsThaumaturgia.id("summon_ritual/crimson_gunners")), "Bloody Cloth is taken with none of its cultists installed");
        }
    }

    /** One creature of the list is not installed: every summon still brings something. */
    private void summonMissing() {
        var recipes = server.getRecipeManager();
        List<RecipeHolder<?>> kept = new ArrayList<>(recipes.getRecipes());
        List<RecipeHolder<?>> with = new ArrayList<>(kept);
        with.add(new RecipeHolder<>(ArsThaumaturgia.id("selftest/summon"), new SummonRitualRecipe(Ingredient.of(Items.BRICK),
                SummonRitualRecipe.MobSource.MOB_LIST, 4, WeightedRandomList.create(
                new SummonRitualRecipe.WeightedMobType(ResourceLocation.parse("notinstalled:cultist"), 50),
                new SummonRitualRecipe.WeightedMobType(ResourceLocation.parse("minecraft:pig"), 1)))));
        try {
            recipes.replaceRecipes(with);
            place("ars_nouveau:ritual_brazier", base);
            var brazier = (RitualBrazierTile) level.getBlockEntity(base);
            ServerPlayer player = player();
            click(player, "ars_nouveau:ritual_animal_summon", base);
            click(player, new ItemStack(Items.BRICK), base);
            click(player, ItemStack.EMPTY, base);
            AbstractRitual ritual = brazier.ritual;
            check(ritual != null && ritual.isRunning(), "summoning ritual did not start");
            tick(base, 60 * 12, () -> brazier.ritual == null);
            int pigs = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Pig.class, new AABB(base).inflate(12)).size();
            check(brazier.ritual == null, "summoning ritual never ended");
            check(pigs == 4, "a ritual for 4 creatures with one missing from the list brought " + pigs);
        } finally {
            recipes.replaceRecipes(kept);
        }
    }

    // --- switches ---

    private interface Hook {
        /** Fails unless the feature works exactly when the switch is on. */
        void check(boolean on);
    }

    private void switched(ModConfigSpec.BooleanValue value, Hook hook) {
        hook.check(true);
        clear();
        value.set(false);
        try {
            hook.check(false);
        } finally {
            value.set(true);
        }
    }

    private void urn(boolean on) {
        place("ars_nouveau:volcanic_sourcelink", base);
        place("thaumaturgicexploration:everburn_urn", base.east());
        ((FluidTank) level.getCapability(Capabilities.FluidHandler.BLOCK, base.east(), Direction.UP)).setFluid(new FluidStack(Fluids.LAVA, 1000));
        var link = (AbstractSourceMachine) level.getBlockEntity(base);
        tick(base, 210, () -> link.getSource() > 0);
        check(link.getSource() > 0 == on, "Everburn Urn fed " + link.getSource() + " Source with Exploration " + (on ? "on" : "off"));
    }

    private void candle(boolean on) {
        place("ars_nouveau:ritual_brazier", base);
        place("thaumaturgicexploration:floating_candle_white", base.east());
        place("ars_nouveau:source_jar", base.south(8));
        var brazier = (RitualBrazierTile) level.getBlockEntity(base);
        ServerPlayer player = player();
        var jar = (AbstractSourceMachine) level.getBlockEntity(base.south(8));
        jar.setSource(9000);
        // This is about candles. A fake player has no research, and BrazierResearch has scenes of its own.
        boolean gating = ATConfig.REQUIRE_RESEARCH_GATING.get();
        ATConfig.REQUIRE_RESEARCH_GATING.set(false);
        try {
            click(player, "ars_thaumaturgia:ritual_flux_cleansing", base);
            click(player, ItemStack.EMPTY, base);
            check(brazier.ritual != null && brazier.ritual.isRunning(), "flux cleansing did not start");
        } finally {
            ATConfig.REQUIRE_RESEARCH_GATING.set(gating);
        }
        // eight blocks off is out of the brazier's six, so only candles let it reach the jar
        for (int i = 1; i < 3; i++) place("thaumaturgicexploration:floating_candle_white", base.east().north(i));
        tick(base, 200, () -> jar.getSource() < 9000);
        check(jar.getSource() < 9000 == on, "Exploration candles " + (on ? "do not widen" : "still widen") + " a ritual with Exploration " + (on ? "on" : "off"));
    }

    private void sapling(boolean on) {
        BlockPos plant = base.above();
        level.setBlockAndUpdate(base, Blocks.DIRT.defaultBlockState());
        place("thaumaturgictinkerer:infused_farmland", base.east());
        level.setBlockAndUpdate(plant.west(), Blocks.GLOWSTONE.defaultBlockState());
        level.setBlockAndUpdate(plant.above().west(), Blocks.GLOWSTONE.defaultBlockState());
        // Light spreads on its own thread, and a sapling needs 9 above it. Ticks here take no time, so wait by the clock.
        long until = System.nanoTime() + 30_000_000_000L;
        while (level.getMaxLocalRawBrightness(plant.above()) < 9 && System.nanoTime() < until) {
            server.tickServer(() -> true);
            // A server behind its clock skips the chunk tasks, and light is only sent on from there.
            while (level.getChunkSource().pollTask()) { }
            java.util.concurrent.locks.LockSupport.parkNanos(5_000_000L);
        }
        check(level.getMaxLocalRawBrightness(plant.above()) >= 9, "no light reached the sapling");
        BlockState young = Blocks.OAK_SAPLING.defaultBlockState();
        int grown = 0;
        for (int i = 0; i < 1400; i++) {
            level.setBlock(plant, young, Block.UPDATE_CLIENTS);
            young.randomTick(level, plant, level.random);
            BlockState now = level.getBlockState(plant);
            if (!now.is(Blocks.OAK_SAPLING) || now.getValue(SaplingBlock.STAGE) > 0) grown++;
        }
        // vanilla grows 1 in 7, the boost makes it about 3 in 7
        check(on ? grown > 400 : grown < 300 && grown > 100, grown + " of 1400 saplings grew beside Infused Farmland with Tinkerer " + (on ? "on" : "off"));
    }

    // --- stage ---

    private void clear() {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-10, -2, -10), base.offset(10, 12, 10))) {
            if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (Entity e : level.getEntities((Entity) null, new AABB(base).inflate(16), e -> true)) e.discard();
    }

    private void place(String id, BlockPos pos) {
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState());
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private ItemStack crystal(String aspect, int count) {
        var holder = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY)
                .getHolderOrThrow(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse(aspect)));
        return EssentiaCrystalAccess.create(holder, count);
    }

    private ItemEntity drop(ItemStack stack) {
        var entity = new ItemEntity(level, base.getX() + 0.5, base.getY() + 1.2, base.getZ() + 1.5, stack);
        level.addFreshEntity(entity);
        return entity;
    }

    private List<ItemStack> items() {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(6)).stream().map(ItemEntity::getItem).toList();
    }

    private ServerPlayer player() {
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "ATProgress"));
        player.setPos(base.getX() + 0.5, base.getY() + 1, base.getZ() + 2.5);
        level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).keySet()
                .forEach(id -> com.leclowndu93150.thaumaturge.content.research.ResearchManager.complete(player, id));
        return player;
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
    }

    private void click(ServerPlayer player, String item, BlockPos pos) {
        click(player, stack(item), pos);
    }

    private void click(ServerPlayer player, ItemStack held, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND, hit(pos));
    }

    private void time(long time) {
        ((ServerLevelData) level.getLevelData()).setGameTime(time);
    }

    /** Runs the block's own ticker while the clock moves on. */
    @SuppressWarnings("unchecked")
    private void tick(BlockPos pos, int ticks, BooleanSupplier done) {
        for (int i = 0; i < ticks && !done.getAsBoolean(); i++) {
            time(level.getGameTime() + 1);
            BlockEntity be = level.getBlockEntity(pos);
            BlockState state = level.getBlockState(pos);
            var ticker = (BlockEntityTicker<BlockEntity>) state.getTicker(level, (BlockEntityType<BlockEntity>) be.getType());
            ticker.tick(level, pos, state, be);
        }
    }
}
