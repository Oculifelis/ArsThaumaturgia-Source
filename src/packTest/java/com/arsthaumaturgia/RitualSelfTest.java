package com.arsthaumaturgia;

import com.arsthaumaturgia.ritual.RitualEldritchScrying;
import com.arsthaumaturgia.ritual.RitualFluxCleansing;
import com.arsthaumaturgia.ritual.RitualWarpSoothing;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.client.particle.ColorParticleTypeData;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Every ritual the mod adds, begun on a Ritual Brazier with its tablet, its offering and Source from jars. */
final class RitualSelfTest extends WorkshopStage {
    private RitualSelfTest(MinecraftServer server, List<String> failures) throws Exception {
        super(server, failures);
    }

    static void run(MinecraftServer server, List<String> failures) {
        try {
            new RitualSelfTest(server, failures).all();
        } catch (Exception e) {
            failures.add("rituals: " + e);
        }
    }

    @Override
    protected void scenes() {
        scene("flux cleansing", () -> roomyAura(this::fluxCleansing));
        scene("flux cleansing short of source", () -> roomyAura(this::fluxCleansingShort));
        scene("warp soothing", this::warpSoothing);
        scene("eldritch scrying", this::scrying);
        scene("eldritch scrying after a reload", this::scryingReload);
        scene("taint summoning", () -> summon("thaumaturge:tainted_goo", 4, Set.of("taint_crawler", "taint_swarm", "taintacle")));
        scene("crimson cult summoning", () -> summon("thaumaturge:curio_rites", 3, Set.of("cultist_knight", "cultist_cleric", "cultist_ranger")));
        scene("crimson cult summoning begun in Peaceful", this::summonPeaceful);
        concilium("Crimson Annales summoning", "thaumaturgicconcilium:crimson_annales", 4, "thaumaturgicconcilium:crimson_paladin",
                Set.of("crimson_paladin", "crimson_archer", "crimson_hound", "crimson_hexer", "crimson_ritualist"));
        // The gunners need Bases for the cloth and a Concilium that has them.
        concilium("Bloody Cloth summoning", "thaumaturgicbases:bloody_cloth", 3, "thaumaturgicconcilium:crimson_duelist",
                Set.of("crimson_duelist", "crimson_seer", "crimson_bloodletter"));
        scene("ritual candles", this::candles);
    }

    // --- the brazier ---

    /** Puts a brazier in the middle and lays the tablet on it by hand. */
    private RitualBrazierTile brazier(ResourceLocation ritual) {
        put(at, BlockRegistry.RITUAL_BLOCK.get());
        ItemStack tablet = new ItemStack(RitualRegistry.getRitualItemMap().get(ritual));
        use(at, tablet);
        RitualBrazierTile tile = be(at);
        check(tile.ritual != null && tile.ritual.getRegistryName().equals(ritual), "the tablet did not go on the brazier");
        check(tablet.isEmpty(), "the tablet was not used up");
        return tile;
    }

    private void light() {
        use(at, ItemStack.EMPTY);
    }

    private RitualBrazierTile tile() {
        return be(at);
    }

    private boolean running() {
        return tile().ritual != null && tile().ritual.isRunning();
    }

    // --- Flux Cleansing ---

    private float fluxAround() {
        float sum = 0;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) sum += aura(x, z).getFlux();
        return sum;
    }

    private void fluxCleansing() {
        setAura(60, 30);
        SourceJarTile source = sourceJar(at.offset(4, 0, 0), 5000);
        var vitium = essentiaJar(at.north(), "vitium", 0);
        brazier(RitualFluxCleansing.ID);
        tick(40);
        check(source.getSource() == 5000 && vitium.amountOf(aspect("vitium")) == 0 && fluxAround() > 260, "the ritual worked before it was lit: "
                + source.getSource() + " Source, " + vitium.amountOf(aspect("vitium")) + " Vitium, flux " + fluxAround() + ", chunks off 30: " + fluxOff(30));
        light();
        check(running(), "an empty hand did not light the brazier");
        float before = fluxAround(), field = fluxInField();
        int ticks = 0;
        while (tile().ritual != null && ticks < 2000) {
            tick(1);
            ticks++;
        }
        int spent = 5000 - source.getSource(), got = vitium.amountOf(aspect("vitium"));
        log("flux cleansing: {} ticks, {} Source, flux of 9 chunks {} to {}, of the field {} to {}, {} Vitium", ticks, spent, before, fluxAround(), field, fluxInField(), got);
        check(ticks < 2000, "the ritual never ended");
        check(ticks >= 1200 && ticks <= 1260, "the ritual took " + ticks + " ticks, wanted about 1200");
        check(spent == 2400, "it cost " + spent + " Source, wanted 2400");
        check(got >= 47 && got <= 54, "12 cycles left " + got + " Vitium, wanted up to 54");
        check(field - fluxInField() >= 190, "the flux of the field only fell by " + (field - fluxInField()) + ", wanted about 216");
        check(before - fluxAround() >= 90, "the flux around only fell by " + (before - fluxAround()));
    }

    private void fluxCleansingShort() {
        setAura(60, 30);
        SourceJarTile source = sourceJar(at.offset(4, 0, 0), 500);
        var vitium = essentiaJar(at.north(), "vitium", 0);
        brazier(RitualFluxCleansing.ID);
        light();
        tick(500);
        int got = vitium.amountOf(aspect("vitium")), done = tile().ritual.getProgress();
        log("flux cleansing on 500 Source: {} cycles, {} left, {} Vitium", done, source.getSource(), got);
        check(done == 2 && source.getSource() == 100, "500 Source paid for " + done + " cycles and left " + source.getSource());
        check(got >= 8 && got <= 9, "two cycles left " + got + " Vitium");
        tick(200);
        check(tile().ritual.getProgress() == 2 && vitium.amountOf(aspect("vitium")) == got, "the ritual went on without Source");

        // Saved and loaded in the middle of a cycle: nothing is paid twice and the time already served counts.
        source.setSource(1100);
        check(until(60, () -> source.getSource() == 900), "the ritual did not take the next 200 Source");
        tick(60);
        reload(at);
        check(running() && tile().ritual.getProgress() == 2, "the ritual was not running at cycle 2 after a reload");
        check(until(45, () -> tile().ritual.getProgress() == 3), "the third cycle began again after the reload");
        check(source.getSource() == 900 || source.getSource() == 700, "the reload cost Source: " + source.getSource());

        // Broken in the middle: it stops, gives no tablet back, and the jar keeps its Vitium.
        tick(50);
        int left = source.getSource(), kept = vitium.amountOf(aspect("vitium"));
        mine(at, new ItemStack(Items.NETHERITE_PICKAXE));
        tick(150);
        check(level.isEmptyBlock(at), "the brazier is still there");
        check(source.getSource() == left && vitium.amountOf(aspect("vitium")) == kept, "a broken brazier went on working");
        List<ItemStack> drops = dropsNear(at, 4);
        check(drops.stream().anyMatch(s -> s.is(BlockRegistry.RITUAL_BLOCK.asItem())), "the brazier did not drop itself: " + drops);
        check(drops.stream().noneMatch(s -> s.is(RitualRegistry.getRitualItemMap().get(RitualFluxCleansing.ID))), "a running ritual gave its tablet back");
    }

    // --- Warp Soothing ---

    private void setWarp(ServerPlayer p, int permanent, int normal, int temporary) {
        var warp = WarpHelper.getWarp(p);
        WarpHelper.addWarp(p, permanent - warp.get(WarpType.PERMANENT), WarpType.PERMANENT);
        WarpHelper.addWarp(p, normal - warp.get(WarpType.NORMAL), WarpType.NORMAL);
        WarpHelper.addWarp(p, temporary - warp.get(WarpType.TEMPORARY), WarpType.TEMPORARY);
    }

    private String warpOf(ServerPlayer p) {
        var warp = WarpHelper.getWarp(p);
        return warp.get(WarpType.PERMANENT) + "/" + warp.get(WarpType.NORMAL) + "/" + warp.get(WarpType.TEMPORARY);
    }

    private void warpSoothing() {
        ServerPlayer far = join("ATFar");
        stand(player, at.offset(0, 0, 3));
        stand(far, at.offset(9, 0, 0));
        SourceJarTile source = sourceJar(at.offset(-4, 0, 0), 5900);
        RitualBrazierTile tile = brazier(RitualWarpSoothing.ID);
        light();
        check(!running(), "it began without an offering");
        // A placeable block can be used on the floor even when the ritual rejects it.
        ItemStack wrong = new ItemStack(Items.STICK);
        use(at, wrong);
        check(wrong.getCount() == 1 && tile.ritual.getConsumedItems().isEmpty(), "it took a stick");
        // The offering thrown on it, two at once: only one is wanted.
        var salts = drop(id("thaumaturge:bath_salts").stack(2), Vec3.atCenterOf(at).add(0, 0.8, 0));
        tick(12);
        check(tile.ritual.getConsumedItems().size() == 1 && salts.getItem().getCount() == 1,
                "of two Bath Salts " + salts.getItem().getCount() + " are left, burned " + tile.ritual.getConsumedItems());
        setWarp(player, 4, 16, 7);
        setWarp(far, 4, 10, 6);
        light();
        check(running(), "Bath Salts did not let it begin");
        tick(60);
        check(warpOf(player).equals("4/16/7") && source.getSource() == 5900, "5,900 Source did something: warp " + warpOf(player) + ", " + source.getSource() + " left");
        reload(at);
        check(running(), "a waiting ritual was lost in a reload");
        source.setSource(6100);
        check(until(60, () -> tile().ritual == null), "6,100 Source did not finish it");
        log("warp soothing: beside {} (was 4/16/7), 9 blocks off {} (was 4/10/6), {} Source left", warpOf(player), warpOf(far), source.getSource());
        check(source.getSource() == 100, "it left " + source.getSource() + " of 6,100 Source");
        check(warpOf(player).equals("4/11/0"), "permanent/normal/temporary warp is " + warpOf(player) + ", wanted 4/11/0");
        check(warpOf(far).equals("4/10/6"), "it reached a player 9 blocks away");

        // Sanity Soap in hand is the other offering. Below ten, half goes.
        setWarp(player, 4, 6, 2);
        source.setSource(6000);
        brazier(RitualWarpSoothing.ID);
        ItemStack soap = id("thaumaturge:sanity_soap").stack();
        use(at, soap);
        check(soap.isEmpty(), "the brazier did not take Sanity Soap");
        light();
        check(until(60, () -> tile().ritual == null) && warpOf(player).equals("4/3/0"), "the second time left warp " + warpOf(player));
        setWarp(player, 0, 0, 0);
    }

    // --- Eldritch Scrying ---

    /** The block centres that sent this player through-wall marks while {@code ticks} went by. */
    private Set<BlockPos> glowing(ServerPlayer p, int ticks) {
        var sent = online.get(p).outboundMessages();
        sent.clear();
        tick(ticks);
        Set<BlockPos> out = new HashSet<>();
        for (Object o : sent) {
            if (o instanceof ClientboundLevelParticlesPacket packet && packet.getParticle() instanceof ColorParticleTypeData glow && glow.disableDepthTest) {
                out.add(BlockPos.containing(packet.getX(), packet.getY(), packet.getZ()));
            }
        }
        sent.clear();
        return out;
    }

    private int remaining() {
        if (!(tile().ritual instanceof RitualEldritchScrying ritual) || ritual.needsSourceNow()) return 0;
        var saved = new net.minecraft.nbt.CompoundTag();
        ritual.write(level.registryAccess(), saved);
        return RitualEldritchScrying.DURATION - saved.getInt("elapsed");
    }

    private List<BlockPos> hidden() {
        List<BlockPos> ores = new ArrayList<>();
        String[] ids = {"thaumaturge:ore_cinnabar", "thaumaturge:deepslate_ore_cinnabar", "thaumaturge:ore_amber",
                "thaumaturge:deepslate_ore_amber", "thaumaturge:node", "thaumaturge:eldritch_obelisk"};
        for (int i = 0; i < ids.length; i++) {
            BlockPos pos = at.offset(-10 + 4 * i, 2, -10);
            level.setBlock(pos, id(ids[i]).block().defaultBlockState(), 2);
            ores.add(pos);
        }
        put(at.offset(10, 2, 10), Blocks.DIAMOND_ORE);
        return ores;
    }

    private void scrying() {
        player.removeAllEffects();
        List<BlockPos> ores = hidden();
        ServerPlayer far = join("ATFarSight");
        stand(player, at.offset(0, 0, 3));
        stand(far, at.offset(12, 0, 12));
        SourceJarTile source = sourceJar(at.offset(4, 0, 0), 900);
        brazier(RitualEldritchScrying.ID);
        light();
        tick(60);
        check(remaining() == 0 && source.getSource() == 900, "900 Source gave sight for " + remaining() + " ticks and left " + source.getSource());
        source.setSource(1000);
        check(until(40, () -> remaining() > 0), "1,000 Source gave no sight");
        int began = remaining();
        log("scrying: {} ticks left and {} Source left", began, source.getSource());
        check(source.getSource() == 0, "it left " + source.getSource() + " of 1,000 Source");
        check(began >= 3598 && began <= 3600, "sight lasts " + began + " ticks, wanted 3600");
        check(glowing(far, 20).stream().noneMatch(ores::contains), "a player 12 blocks away saw the marks");
        Set<BlockPos> glow = glowing(player, 25);
        for (BlockPos ore : ores) check(glow.contains(ore), level.getBlockState(ore) + " does not glow");
        check(!glow.contains(at.offset(10, 2, 10)), "diamond ore glows");
        // It lasts as long as the sight does and then lets the brazier go.
        int ticks = 45;
        while (tile().ritual != null && ticks < 3800) {
            tick(5);
            ticks += 5;
        }
        log("scrying ended after {} ticks with {} ticks of sight left", ticks, remaining());
        check(ticks >= 3580 && ticks <= 3620, "the ritual lasted " + ticks + " ticks, wanted 3600");
        check(remaining() <= 20, "the sight went on for " + remaining() + " ticks");
        check(glowing(player, 40).stream().noneMatch(ores::contains), "the ores still glow after the end");
    }

    private void scryingReload() {
        player.removeAllEffects();
        List<BlockPos> ores = hidden();
        stand(player, at.offset(0, 0, 3));
        SourceJarTile source = sourceJar(at.offset(4, 0, 0), 2000);
        brazier(RitualEldritchScrying.ID);
        light();
        check(until(40, () -> remaining() > 0), "1,000 Source gave no sight");
        tick(1000);
        int before = remaining();
        stand(player, at.offset(12, 0, 12)); // Only the saved seer list can grant marks here.
        reload(at);
        Set<BlockPos> glow = glowing(player, 25);
        log("scrying reloaded with {} ticks of sight left, 25 ticks later {}, {} of {} blocks glow, {} Source left",
                before, remaining(), glow.stream().filter(ores::contains).count(), ores.size(), source.getSource());
        check(running(), "the ritual was lost in a reload");
        check(source.getSource() == 1000, "the reload cost Source again: " + source.getSource());
        check(glow.containsAll(ores), "the blocks stopped glowing after a reload");
        check(Math.abs(remaining() - (before - 25)) <= 1, "scrying duration changed on reload: " + before + " ticks left before, " + remaining() + " after");

        mine(at, new ItemStack(Items.NETHERITE_PICKAXE));
        check(glowing(player, 40).stream().noneMatch(ores::contains), "the ores glow after the brazier was broken");
        player.removeAllEffects();
    }

    // --- summoning offerings ---

    private void concilium(String name, String offering, int count, String needs, Set<String> kinds) {
        if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(offering)) && BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(needs))) {
            scene(name, () -> summon(offering, count, "thaumaturgicconcilium", kinds));
        } else {
            log("scene '{}' skipped, {} or {} is not loaded", name, offering, needs);
        }
    }

    /** The offering is burnt before the first mob comes, so in Peaceful the ritual waits and still brings all of them later. */
    private void summonPeaceful() {
        List<String> came = new ArrayList<>();
        Consumer<EntityJoinLevelEvent> watch = e -> {
            if (e.getLevel() != level || e.loadedFromDisk() || !(e.getEntity() instanceof Enemy)) return;
            ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
            // Concilium can send a Crimson Paladin in a knight's place.
            if (type.getNamespace().startsWith("thaumaturg")) came.add(type.getPath());
        };
        Difficulty normal = level.getDifficulty() == Difficulty.PEACEFUL ? Difficulty.NORMAL : level.getDifficulty();
        player.getAbilities().invulnerable = true;
        level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, watch);
        try {
            brazier(ResourceLocation.parse("ars_nouveau:ritual_animal_summon"));
            use(at, id("thaumaturge:curio_rites").stack(1));
            light();
            check(running(), "the summoning did not begin in Peaceful");
            tick(300);
            check(running() && tile().ritual.getProgress() == 0, "the summoning went on in Peaceful");
            check(came.isEmpty(), "in Peaceful it brought " + came);
            level.getServer().setDifficulty(normal, true);
            check(until(200, () -> tile().ritual == null), "the summoning never ended after Peaceful");
            check(came.size() == 3, "after Peaceful it brought " + came + ", wanted 3");
        } finally {
            NeoForge.EVENT_BUS.unregister(watch);
            level.getServer().setDifficulty(normal, true);
            player.getAbilities().invulnerable = false;
        }
    }

    private void summon(String offering, int count, Set<String> kinds) {
        summon(offering, count, "thaumaturge", kinds);
    }

    private void summon(String offering, int count, String mod, Set<String> kinds) {
        List<String> came = new ArrayList<>();
        Consumer<EntityJoinLevelEvent> watch = e -> {
            if (e.getLevel() != level || e.loadedFromDisk()) return;
            ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
            // Concilium can cancel a knight's spawn and send a Crimson Paladin in its place.
            boolean replacement = kinds.contains("cultist_knight") && type.toString().equals("thaumaturgicconcilium:crimson_paladin");
            if (replacement || (type.getNamespace().equals(mod) && kinds.contains(type.getPath()))) came.add(type.getPath());
        };
        player.getAbilities().invulnerable = true;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, watch);
        try {
            brazier(ResourceLocation.parse("ars_nouveau:ritual_animal_summon"));
            ItemStack stack = id(offering).stack(2);
            use(at, stack);
            check(stack.getCount() == 1, "the brazier left " + stack.getCount() + " of 2 " + offering);
            light();
            check(running(), offering + " did not begin the summoning");
            int ticks = 0;
            while (tile().ritual != null && ticks < 60 * count + 200) {
                tick(1);
                ticks++;
            }
            log("summoning with {}: {} in {} ticks", offering, came, ticks);
            check(tile().ritual == null, "the summoning never ended");
            check(came.size() == count, "it brought " + came + ", wanted " + count);
            check(ticks <= 60 * count + 5, "it took " + ticks + " ticks for " + count);
        } finally {
            NeoForge.EVENT_BUS.unregister(watch);
            player.getAbilities().invulnerable = false;
        }
    }

    // --- candles ---

    /** Begins Warp Soothing with {@code source} in a jar {@code distance} blocks away; true if it was paid. */
    private boolean soothe(int distance, int source) {
        SourceJarTile jar = sourceJar(at.offset(distance, 0, 0), source);
        brazier(RitualWarpSoothing.ID);
        use(at, id("thaumaturge:bath_salts").stack());
        light();
        boolean paid = until(70, () -> tile().ritual == null);
        log("candles: jar {} blocks off with {} Source, {}, {} left", distance, source, paid ? "paid" : "not paid", jar.getSource());
        check(jar.getSource() == 0 == paid, "the jar went from " + source + " to " + jar.getSource());
        put(at, Blocks.AIR);
        put(at.offset(distance, 0, 0), Blocks.AIR);
        return paid;
    }

    private void candles() {
        // The default test position is six blocks away. Paid Warp Soothing waits for a player within five.
        stand(player, at.south(2));
        check(soothe(6, 6000), "a jar 6 blocks off was out of reach without candles");
        check(!soothe(8, 6000), "a jar 8 blocks off was in reach without candles");
        List<BlockPos> ring = List.of(at.offset(3, 0, 1), at.offset(3, 0, -1), at.offset(-3, 0, 1), at.offset(-3, 0, -1), at.offset(1, 0, 3),
                at.offset(-1, 0, 3), at.offset(1, 0, -3), at.offset(-1, 0, -3), at.offset(2, 0, 2), at.offset(-2, 0, -2));
        for (int i = 0; i < 4; i++) put(ring.get(i), Blocks.CANDLE);
        check(!soothe(9, 4799), "4 candles let it go for 4,799");
        check(soothe(9, 4800), "4 candles did not make it 4,800 at 9 blocks");
        for (int i = 4; i < 8; i++) put(ring.get(i), Blocks.WHITE_CANDLE);
        check(!soothe(13, 3599), "8 candles let it go for 3,599");
        check(soothe(13, 3600), "8 candles did not make it 3,600 at 13 blocks");
        put(ring.get(8), id("thaumaturge:candle_white").block());
        put(ring.get(9), Blocks.CANDLE);
        check(!soothe(13, 3599), "10 candles were cheaper than 8");
        check(soothe(13, 3600), "10 candles cost more than 8");
    }
}
