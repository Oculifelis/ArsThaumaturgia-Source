package com.arsthaumaturgia;

import com.arsthaumaturgia.compat.OptionalCompat;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.registry.PerkRegistry;
import com.hollingsworth.arsnouveau.api.source.ISourceTile;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHeal;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGated;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.ResearchIcon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegistryManager;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Checks a server started with another setup, one start per setup. {@code -Dars_thaumaturgia.configTest=broken} wants a
 * world whose datapack holds bad crossover files, {@code partial} one whose pack changes a single number per file, and
 * {@code groups} any switches in ars_thaumaturgia-common.toml. The result goes to configtest.txt in the game folder.
 */
@EventBusSubscriber(modid = ArsThaumaturgia.MODID)
public final class ConfigSelfTest {
    private static final String MODE = System.getProperty("ars_thaumaturgia.configTest", "");
    private static final int RUN_TICKS = 200;

    private static final List<String> failures = new ArrayList<>();
    private static final List<String> notes = new ArrayList<>();
    private static int started = -1;
    private static long tickStart;
    private static long worst;
    private static int linkBefore;
    private static boolean done;

    @SubscribeEvent
    public static void onTickStart(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (MODE.isEmpty() || done) return;
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        BlockPos base = level.getSharedSpawnPos().atY(210);
        try {
            if (started < 0) {
                if (server.getTickCount() < 20) return;
                if (MODE.equals("groups")) groups(server);
                else setUp(level, base);
                started = server.getTickCount();
                return;
            }
            if (server.getTickCount() > started + 1) worst = Math.max(worst, System.nanoTime() - tickStart);
            if (server.getTickCount() < started + RUN_TICKS) return;
            if (MODE.equals("broken")) broken(level, base);
            if (MODE.equals("partial")) partial(level, base);
            notes.add("longest tick " + worst / 1000000 + " ms");
            if (worst > 2000000000L) failures.add("a tick took " + worst / 1000000 + " ms");
        } catch (Throwable t) {
            failures.add("exception " + t);
            ArsThaumaturgia.LOGGER.error("Config test failed", t);
        }
        done = true;
        try {
            Files.writeString(server.getServerDirectory().resolve("configtest.txt"), (failures.isEmpty() ? "PASS" : "FAIL") + "\n"
                    + String.join("\n", failures) + "\n" + String.join("\n", notes) + "\n");
        } catch (Exception e) {
            ArsThaumaturgia.LOGGER.error("Could not write the config test result", e);
        }
        server.halt(false);
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static ItemStack item(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
    }

    private static void put(ServerLevel level, BlockPos pos, String id) {
        level.setBlock(pos, block(id).defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockState(pos).isAir()) failures.add("could not place " + id);
    }

    private static int source(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ISourceTile tile ? tile.getSource() : -1;
    }

    /** Places every block that reads a crossover file, or finds them again after a restart, and leaves them to tick. */
    private static void setUp(ServerLevel level, BlockPos base) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
        boolean again = level.getBlockState(base).is(block("ars_thaumaturgia:umbral_sourcelink"));
        notes.add(again ? "world opened again" : "new scene");
        if (!again) {
            put(level, base, "ars_thaumaturgia:umbral_sourcelink");
            put(level, base.offset(6, 0, 0), "ars_nouveau:mob_jar");
            ((MobJarTile) level.getBlockEntity(base.offset(6, 0, 0))).setEntityData(new Cow(EntityType.COW, level));
            put(level, base.offset(8, 0, 0), "ars_nouveau:source_jar");
            put(level, base.offset(0, 0, 8), "ars_nouveau:ritual_brazier");
            for (int i = 0; i < 4; i++) put(level, base.offset(i - 2, 0, 10), "minecraft:candle");
            put(level, base.offset(2, 0, 8), "ars_nouveau:source_jar");
            put(level, base.offset(-8, 0, 0), "ars_nouveau:volcanic_sourcelink");
            put(level, base.offset(-7, 0, 0), "thaumaturgicexploration:everburn_urn");
            put(level, base.offset(-8, 0, 8), "ars_thaumaturgia:aurelian_sourcelink");
            put(level, base.offset(0, 0, -8), "ars_thaumaturgia:thauminite_source_jar");
            put(level, base.offset(2, 0, -8), "ars_thaumaturgia:thauminite_relay");
        }
        ((SourceJarTile) level.getBlockEntity(base.offset(8, 0, 0))).setSource(10000);
        ((SourceJarTile) level.getBlockEntity(base.offset(2, 0, 8))).setSource(10000);
        RitualBrazierTile brazier = (RitualBrazierTile) level.getBlockEntity(base.offset(0, 0, 8));
        brazier.setRitual(ResourceLocation.parse("ars_nouveau:ritual_overgrowth"));
        brazier.startRitual(null);
        // Overgrowth asks for Source after a successful random growth attempt every 200 ticks.
        // Start with a pending payment so both the new world and restart exercise the candle hooks.
        put(level, base.offset(-2, -1, 8), "minecraft:farmland");
        put(level, base.offset(-2, 0, 8), "minecraft:wheat");
        brazier.ritual.setNeedsSource(true);
        linkBefore = source(level, base);
        // The shards lie against the link, so a range of 0 still reaches them.
        ItemEntity shards = new ItemEntity(level, base.getX() + 0.5, base.getY() + 0.9, base.getZ() + 0.5, item("taintedmagic:fluxed_shard", 2), 0, 0, 0);
        shards.setNoGravity(true);
        level.addFreshEntity(shards);
    }

    private static void broken(ServerLevel level, BlockPos base) {
        int ate = source(level, base) - linkBefore;
        if (ate != 8) failures.add("the link made " + ate + " Source from two Fluxed Shards, expected 8");
        int siphon = 10000 - source(level, base.offset(8, 0, 0));
        if (siphon <= 0 || siphon % 200 != 0) failures.add("the Soul Siphon took " + siphon + " Source, not a multiple of 200");
        int ritual = 10000 - source(level, base.offset(2, 0, 8));
        if (ritual <= 0) failures.add("the ritual took no Source");
        int jar = ((ISourceTile) level.getBlockEntity(base.offset(0, 0, -8))).getMaxSource();
        if (jar != 1000) failures.add("a Thauminite Source Jar set to -5 holds " + jar + ", not 1000");
        if (PerkRegistry.getPerkProvider(item("thaumaturgicexploration:meteor_boots", 1).getItem()) == null) failures.add("Meteor Boots have no thread slots");
        notes.add("link +" + ate + ", siphon -" + siphon + ", ritual -" + ritual + ", thauminite jar " + jar);
    }

    /** A pack that names one number keeps the shards, crystals and triggers the mod ships. */
    private static void partial(ServerLevel level, BlockPos base) {
        int ate = source(level, base) - linkBefore;
        if (ate != 8) failures.add("the link made " + ate + " Source from two Fluxed Shards, expected 8");
        var player = FakePlayerFactory.getMinecraft(level);
        player.setPos(base.getX() + 0.5, base.getY() + 20, base.getZ() + 0.5);
        player.getAbilities().instabuild = true;
        ItemStack boots = item("thaumaturge:traveller_boots", 1);
        boots.set(ATRegistry.BOUND_ARS_SPELL.get(), new Spell(MethodSelf.INSTANCE, EffectHeal.INSTANCE));
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.causeFallDamage(6.0F, 1.0F, level.damageSources().fall());
        boolean cast = player.getCooldowns().isOnCooldown(boots.getItem());
        if (!cast) failures.add("Boots of the Traveller cast nothing after a 6 block fall");
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        notes.add("link +" + ate + ", boots cast " + cast);
    }

    /** With these switches, every research page has an icon and its parents, and every loaded recipe can be unlocked. */
    /** Our values in another mod's data map have to be there with its switch on, and gone with it off. */
    private static <T> void dataMap(MinecraftServer server, ResourceKey<Registry<T>> registry, String map, String thing, Object ours, ATFeatures feature, String modid) {
        if (!OptionalCompat.loaded(modid)) return;
        var type = RegistryManager.getDataMap(registry, ResourceLocation.parse(map));
        if (type == null) {
            failures.add("there is no data map " + map);
            return;
        }
        var holder = server.registryAccess().registryOrThrow(registry).getHolder(ResourceKey.create(registry, ResourceLocation.parse(thing)));
        if (holder.isEmpty()) {
            // Our own enchantments leave with the same switch.
            if (feature.on() || !thing.startsWith(ArsThaumaturgia.MODID + ":")) failures.add("there is no " + thing);
            return;
        }
        Object value = holder.get().getData(type);
        // Bases already gives every burnable log a lower value, so only our own number counts there.
        boolean there = ours == null ? value != null : ours.equals(value);
        notes.add(map + " gives " + thing + " " + value);
        if (there != feature.on()) failures.add(map + (there ? " still has" : " lost") + " the value for " + thing);
    }

    private static void groups(MinecraftServer server) {
        dataMap(server, Registries.ITEM, "thaumaturgicbases:campfire_logs", "ars_nouveau:blue_archwood_log", 6400, ATFeatures.COMPAT_BASES, OptionalCompat.BASES);
        for (String id : List.of("ars_thaumaturgia:deep_reserve", "ars_nouveau:mana_boost")) {
            dataMap(server, Registries.ENCHANTMENT, "thaumaturgictinkerer:enchanter_cost", id, null, ATFeatures.COMPAT_TINKERER, "thaumaturgictinkerer");
        }
        StringBuilder off = new StringBuilder("off:");
        for (ATFeatures f : ATFeatures.values()) if (!f.on()) off.append(' ').append(f.key());
        notes.add(off.toString());
        var research = server.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY);
        var recipes = server.getRecipeManager();
        int pages = 0;
        for (var e : research.entrySet()) {
            ResourceLocation id = e.getKey().location();
            if (!id.getNamespace().equals(ArsThaumaturgia.MODID)) continue;
            pages++;
            for (ResearchIcon icon : e.getValue().icons()) {
                if (icon.kind() == ResearchIcon.Kind.ITEM && !BuiltInRegistries.ITEM.containsKey(icon.id())) failures.add(id + " has a blank icon, " + icon.id());
            }
            for (var parent : e.getValue().parents()) if (!research.containsKey(parent.id())) failures.add(id + " needs missing research " + parent.id());
            if (id.getPath().equals("source_foci") && !ATFeatures.FOCI.on()) failures.add("the Source Foci chapter shows with foci off");
            var listed = e.getValue().stages().stream().flatMap(s -> s.recipes().stream()).toList();
            if (!listed.isEmpty() && listed.stream().noneMatch(r -> recipes.byKey(r).isPresent())) notes.add(id + " is a text page here");
        }
        var first = research.get(ArsThaumaturgia.id("unlock_ars_thaumaturgia"));
        if (first == null || first.stages().getFirst().recipes().isEmpty() == ATFeatures.MACHINES.on()
                || first.stages().getFirst().textKey().contains("_no_machines") == ATFeatures.MACHINES.on()) {
            failures.add("the first chapter shows the wrong page about the Source Scribing Prism");
        }
        if (first != null && first.stages().getFirst().textKey().endsWith("_no_glyphs") == ATFeatures.GLYPHS.on()) {
            failures.add("the first chapter shows the wrong page about Crossover Glyphs");
        }
        var prism = research.get(ArsThaumaturgia.id("thaumic_spell_prism"));
        if ((prism != null) != ATFeatures.MACHINES.on()) failures.add("the Thaumic Spell Prism chapter does not follow the machines switch");
        if (prism != null && prism.stages().getFirst().textKey().endsWith("_no_foci") == ATFeatures.FOCI.on()) {
            failures.add("the Thaumic Spell Prism chapter asks for the wrong chapters");
        }
        int ours = 0;
        TreeSet<String> locked = new TreeSet<>();
        for (var r : recipes.getRecipes()) {
            boolean mine = r.id().getNamespace().equals(ArsThaumaturgia.MODID);
            if (mine) ours++;
            if (r.value() instanceof ResearchGated gated) {
                gated.researchGate().ifPresent(g -> {
                    // Thaumaturge's ResearchProgressionEvents.learn/markComplete grants this flag
                    // after the first dream. It is not a registered research page.
                    if (r.id().equals(ResourceLocation.parse("thaumaturge:dust_trigger/bookshelf_to_thaumonomicon"))
                            && g.entry().equals(ResourceLocation.parse("thaumaturge:gotdream"))) return;
                    if (!g.negate() && !research.containsKey(g.entry())) locked.add(r.id() + " by " + g.entry());
                });
            }
            if (mine && r.value().getIngredients().stream().anyMatch(i -> !i.isEmpty() && i.hasNoItems())) failures.add(r.id() + " asks for something that doesn't exist");
        }
        for (String l : locked) failures.add("recipe locked for good: " + l);
        long items = BuiltInRegistries.ITEM.keySet().stream().filter(i -> i.getNamespace().equals(ArsThaumaturgia.MODID)).count();
        notes.add(pages + " research pages, " + ours + " recipes, " + items + " items, Bases " + OptionalCompat.loaded(OptionalCompat.BASES));
        if (ATFeatures.MACHINES.on() != BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id("aurelian_sourcelink"))) failures.add("the machines switch did not hold");
        if (ATFeatures.WEAPONS.on() != BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id("sourcewood_lance"))) failures.add("the weapons switch did not hold");
        if (ATFeatures.GLYPHS.on() != BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id("glyph_aspectize"))) failures.add("the glyphs switch did not hold");
        held(ATFeatures.GOLEMS, BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id("golem_mage_hat")));
        held(ATFeatures.GOLEMS, server.registryAccess().registryOrThrow(com.leclowndu93150.thaumaturge.api.golems.parts.GolemMaterial.REGISTRY_KEY).containsKey(ArsThaumaturgia.id("sourcewood")));
        held(ATFeatures.GOLEM_SEALS, BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id("seal_ritual")));
        held(ATFeatures.THREADS, BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id("thread_revealing")));
        held(ATFeatures.BULWARK, BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id("sourcestone_bulwark")));
        held(ATFeatures.BULWARK, BuiltInRegistries.ENTITY_TYPE.containsKey(ArsThaumaturgia.id("sourcestone_bulwark")));
        held(ATFeatures.BOSSES, BuiltInRegistries.ENTITY_TYPE.containsKey(ArsThaumaturgia.id("archwood_serpent")));
        for (String weapon : List.of("golem_lance", "source_maul", "fourfold_glaive", "hierophants_quill", "manuscript_fan", "inkwell_blade", "prism_flail", "threadbinder", "weavers_shuttle", "wildroot_bow")) {
            if (com.arsthaumaturgia.piece.Pieces.bossWeapons() != BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id(weapon))) failures.add(weapon + " did not follow the bosses and weapons switches");
        }
        for (String own : List.of("spellguard_blade", "oathbound_spear", "chakram_a")) {
            if (ATFeatures.WEAPONS.on() != BuiltInRegistries.ITEM.containsKey(ArsThaumaturgia.id(own))) failures.add(own + " did not follow the weapons switch");
        }
        if (com.arsthaumaturgia.piece.Pieces.summons() != BuiltInRegistries.ENTITY_TYPE.containsKey(ArsThaumaturgia.id("familiar_archwood_stag"))) failures.add("the summons did not follow the bosses and summons switches");
        chapter(research, "source_golem_seals", ATFeatures.GOLEM_SEALS.on(), "");
        chapter(research, "sourcewood_golems", ATFeatures.GOLEMS.on(), "");
        chapter(research, "warding_threads", ATFeatures.THREADS.on(), "");
        chapter(research, "archwood_golems", ATFeatures.GOLEMS.on() || ATFeatures.BULWARK.on(),
                !ATFeatures.GOLEMS.on() ? "_no_golems" : !ATFeatures.BULWARK.on() ? "_no_bulwark" : "");
        chapter(research, "thaumic_threads", ATFeatures.THREADS.on() || ATFeatures.WAND_PARTS.on(),
                !ATFeatures.THREADS.on() ? "_no_threads" : !ATFeatures.WAND_PARTS.on() ? "_no_wand_parts" : "");
    }

    private static void held(ATFeatures feature, boolean there) {
        if (feature.on() != there) failures.add("the " + feature.key() + " switch did not hold");
    }

    /** A chapter has to be there only with its switch, and with the last page that fits what is on. */
    private static void chapter(net.minecraft.core.Registry<IResearchEntry> research, String id, boolean wanted, String ending) {
        var entry = research.get(ArsThaumaturgia.id(id));
        if ((entry != null) != wanted) failures.add("the " + id + " chapter does not follow its switch");
        else if (entry != null && !entry.stages().getLast().textKey().endsWith("stage_1" + ending)) {
            failures.add("the " + id + " chapter ends with " + entry.stages().getLast().textKey());
        }
    }
}
