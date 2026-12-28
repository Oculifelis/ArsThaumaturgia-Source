package com.arsthaumaturgia;

import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.ritual.RitualEldritchScrying;
import com.arsthaumaturgia.ritual.RitualWarpSoothing;
import com.hollingsworth.arsnouveau.ArsNouveau;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.client.particle.ColorParticleTypeData;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.lib.RitualLib;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBurst;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.proxy.ServerProxy;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ModPotions;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.entity.EntityCultist;
import com.leclowndu93150.thaumaturge.content.entity.EntityCultistCleric;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Rituals started by hand at a real brazier, wands charging in a player's pack, and add-on gear used by a logged-in player. */
final class RitualWandSelfTest {
    private interface Scene { void play() throws Exception; }

    private final MinecraftServer server;
    private final ServerLevel level;
    private final List<String> failures;
    private final BlockPos base;
    private final Map<ServerPlayer, EmbeddedChannel> online = new HashMap<>();
    private final Map<ServerPlayer, List<Object>> sent = new HashMap<>();

    private RitualWandSelfTest(ServerLevel level, List<String> failures) {
        this.server = level.getServer();
        this.level = level;
        this.failures = failures;
        var spawn = level.getChunkAt(level.getSharedSpawnPos()).getPos();
        this.base = new BlockPos(spawn.getBlockX(8), 250, spawn.getBlockZ(8));
    }

    static void run(ServerLevel level, List<String> failures) {
        new RitualWandSelfTest(level, failures).all();
    }

    private void all() {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
        scene("cultists", this::cultists);
        scene("sourcewood charging", this::sourcewood);
        scene("sceptre", this::sceptre);
        scene("small mana bar", this::smallBar);
        scene("warp soothing chat", this::soothingChat);
        scene("warp soothing with nobody near", this::soothingWaits);
        scene("eldritch scrying", this::scrying);
        if (ModList.get().isLoaded("thaumaturgicexploration")) scene("meteor boots", this::meteor);
        if (ModList.get().isLoaded("thaumaturgicbases")) {
            scene("bracelet", () -> Bases.bracelet(this));
            scene("revolver frame", () -> Bases.frame(this));
        }
    }

    private void scene(String name, Scene scene) {
        int before = failures.size();
        try {
            clear();
            scene.play();
        } catch (Throwable t) {
            failures.add("rituals and wands, " + name + ": " + t);
            ArsThaumaturgia.LOGGER.error("Rituals and wands scene {} threw", name, t);
        }
        for (ServerPlayer p : List.copyOf(online.keySet())) {
            server.getPlayerList().remove(p);
            online.remove(p);
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST rituals and wands {}: {}", name, failures.size() == before ? "ok" : "FAILED");
    }

    private void check(boolean ok, String message) {
        if (!ok) failures.add("rituals and wands, " + message);
    }

    private static void log(String message) {
        ArsThaumaturgia.LOGGER.info("SELFTEST {}", message);
    }

    // --- stage ---

    private void clear() {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-10, -1, -10), base.offset(10, 8, 10))) {
            level.setBlock(pos, (pos.getY() < base.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        clearMobs();
    }

    private void clearMobs() {
        for (Entity e : level.getEntities((Entity) null, new AABB(base).inflate(40), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    private void advance(int ticks) {
        for (int i = 0; i < ticks; i++) {
            server.tickServer(() -> true);
            for (ServerPlayer p : List.copyOf(online.keySet())) p.doTick();
            online.forEach((p, channel) -> {
                for (Object o; (o = channel.readOutbound()) != null; ) sent.get(p).add(o);
            });
        }
    }

    private ServerPlayer login(String name, BlockPos at) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(server, level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        online.put(player, channel);
        sent.put(player, new ArrayList<>());
        stand(player, at);
        advance(80);
        stand(player, at);
        player.setInvulnerable(true);
        return player;
    }

    private static void stand(ServerPlayer player, BlockPos pos) {
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
        player.setYHeadRot(180);
        player.setDeltaMovement(Vec3.ZERO);
        player.setOnGround(true);
    }

    private void click(ServerPlayer player, BlockPos pos, ItemStack held) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** A brazier with this ritual's tablet set in it by hand and endless Source beside it. */
    private RitualBrazierTile brazier(ServerPlayer player, ResourceLocation ritual) {
        level.setBlockAndUpdate(base, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(base.west(2), BlockRegistry.CREATIVE_SOURCE_JAR.get().defaultBlockState());
        click(player, base, new ItemStack(RitualRegistry.getRitualItemMap().get(ritual)));
        var tile = (RitualBrazierTile) level.getBlockEntity(base);
        if (tile.ritual == null) throw new IllegalStateException("the tablet did not set " + ritual);
        return tile;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    // --- summoned cultists ---

    private void cultists() {
        var player = login("ATCultist", base.south(2));
        com.leclowndu93150.thaumaturge.content.research.ResearchManager.complete(player, ArsThaumaturgia.id("dark_summoning"));
        int seen = 0;
        for (int round = 0; round < 5; round++) {
            var tile = brazier(player, ArsNouveau.prefix(RitualLib.ANIMAL_SUMMON));
            click(player, base, new ItemStack(item("thaumaturge:curio_rites")));
            check(!tile.ritual.canConsumeItem(new ItemStack(item("thaumaturge:curio_rites"))), "the brazier takes a second offering that fits no summoning");
            click(player, base, ItemStack.EMPTY);
            check(tile.ritual != null && tile.ritual.isRunning(), "the cultist summoning did not start");
            for (int i = 0; i < 400 && tile.ritual != null; i++) advance(1);
            var mobs = level.getEntitiesOfClass(Mob.class, new AABB(base).inflate(30));
            check(mobs.size() == 3, "one cultist summoning brought " + mobs.size() + " mobs instead of 3");
            for (Mob mob : mobs) {
                seen++;
                String name = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
                log("cultist: " + name + " wears " + mob.getItemBySlot(EquipmentSlot.CHEST) + ", holds " + mob.getMainHandItem());
                check(mob instanceof EntityCultist, "the cultist summoning brought a " + name);
                check(!mob.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && !mob.getItemBySlot(EquipmentSlot.LEGS).isEmpty(), "a summoned " + name + " has no robes");
                check(mob instanceof EntityCultistCleric || !mob.getMainHandItem().isEmpty(), "a summoned " + name + " has no weapon");
                check(!mob.isPassenger() && !mob.isVehicle(), "a summoned " + name + " came with a rider or a mount");
            }
            clearMobs();
        }
        check(seen == 15, "five summonings brought " + seen + " cultists");
    }

    // --- wands in the pack ---

    private static ItemStack wand(WandCap cap, WandRod rod, boolean sceptre) {
        return ItemWand.create(TTItems.WAND.get(), cap, rod, sceptre);
    }

    private static List<Integer> vis(ItemStack wand) {
        return TTAspects.PRIMALS.stream().map(a -> WandVisHelper.getVis(wand, a)).toList();
    }

    /** Lets a player with a bar of {@code tier} carry the wand, the bar full before each tick. Returns the most Mana one tick took. */
    private double carry(ServerPlayer player, ItemStack wand, int tier, int ticks) {
        var mana = CapabilityRegistry.getMana(player);
        mana.setBookTier(tier);
        player.getInventory().clearContent();
        player.getInventory().setItem(5, wand);
        advance(60);
        double most = 0;
        for (int i = 0; i < ticks; i++) {
            mana.setMana(mana.getMaxMana());
            advance(1);
            most = Math.max(most, mana.getMaxMana() - mana.getCurrentMana());
        }
        return most;
    }

    private void sourcewood() {
        var player = login("ATWand", base);
        for (var rod : List.of(ATRegistry.ROD_SOURCEWOOD, ATRegistry.STAFF_SOURCEWOOD)) {
            var wand = wand(TTWandParts.CAP_VOID.get(), rod.get(), false);
            WandVisHelper.setAllVis(wand, com.leclowndu93150.thaumaturge.api.wands.WandVis.EMPTY);
            double cost = carry(player, wand, 3, 480);
            List<Integer> vis = vis(player.getInventory().getItem(5));
            log("wand: " + rod.getId().getPath() + " holds " + vis + " centivis after charging, " + cost + " Mana a step");
            int low = vis.stream().min(Integer::compare).orElseThrow(), high = vis.stream().max(Integer::compare).orElseThrow();
            check(low >= 100, "a charging " + rod.getId().getPath() + " left a primal at " + low + " centivis: " + vis);
            check(high - low <= 100, "a charging " + rod.getId().getPath() + " fills its primals unevenly: " + vis);
        }
        // One primal spent is the next one filled.
        var wand = wand(TTWandParts.CAP_VOID.get(), ATRegistry.ROD_SOURCEWOOD.get(), false);
        WandVisHelper.fill(wand);
        WandVisHelper.storeVis(wand, TTAspects.AER, 12000);
        WandVisHelper.storeVis(wand, TTAspects.PERDITIO, 1000);
        carry(player, wand, 3, 80);
        ItemStack held = player.getInventory().getItem(5);
        check(WandVisHelper.getVis(held, TTAspects.PERDITIO) > 1000 && WandVisHelper.getVis(held, TTAspects.AER) == 12000,
                "a Sourcewood wand short of Perditio charged another primal first: " + vis(held));
    }

    private void sceptre() {
        var player = login("ATSceptre", base);
        var wand = wand(TTWandParts.CAP_VOID.get(), ATRegistry.ROD_BLAZING_ARCHWOOD.get(), true);
        int max = WandVisHelper.getMaxVis(wand);
        WandVisHelper.setAllVis(wand, com.leclowndu93150.thaumaturge.api.wands.WandVis.EMPTY);
        WandVisHelper.storeVis(wand, TTAspects.IGNIS, max - 150);
        carry(player, wand, 3, 160);
        int held = WandVisHelper.getVis(player.getInventory().getItem(5), TTAspects.IGNIS);
        log("sceptre: " + held + " of " + max);
        check(held == max, "an Archwood sceptre stopped charging at " + held + " of " + max + " centivis");
    }

    private void smallBar() {
        var player = login("ATNovice", base);
        var wand = wand(TTWandParts.CAP_VOID.get(), ATRegistry.ROD_BLAZING_ARCHWOOD.get(), false);
        WandVisHelper.setAllVis(wand, com.leclowndu93150.thaumaturge.api.wands.WandVis.EMPTY);
        double cost = carry(player, wand, 0, 80);
        int held = WandVisHelper.getVis(player.getInventory().getItem(5), TTAspects.IGNIS);
        int bar = CapabilityRegistry.getMana(player).getMaxMana();
        log("small bar: " + bar + " max Mana gave " + held + " centivis, " + cost + " Mana a step");
        check(bar < 110, "the small bar scene had a bar of " + bar);
        check(held > 0, "a player with " + bar + " max Mana never charges an Archwood core");
        check(held == 0 || Math.abs(cost - 55) < 1, "half a Vis cost " + cost + " Mana instead of 55");
    }

    // --- Warp Soothing ---

    private static boolean isOfferingLine(Component text) {
        return text.getContents() instanceof TranslatableContents t && t.getKey().equals("ars_thaumaturgia.ritual.warp_soothing.offering");
    }

    private void soothingChat() {
        var player = login("ATSoother", base.south(2));
        ResearchManager.complete(player, ArsThaumaturgia.id("thaumic_rituals"));
        var tile = brazier(player, RitualWarpSoothing.ID);
        advance(5);
        for (int use = 1; use <= 2; use++) {
            sent.get(player).clear();
            click(player, base, ItemStack.EMPTY);
            advance(5);
            long lines = sent.get(player).stream().filter(o -> o instanceof ClientboundSystemChatPacket p && isOfferingLine(p.content())).count();
            check(lines == 1, "use " + use + " of a brazier without its offering wrote " + lines + " chat lines");
        }
        // The client's tooltip and its half of the click, with a player who is not the server's.
        int[] lines = {0};
        var viewer = new Player(level, base, 0, new GameProfile(UUID.randomUUID(), "ATViewer")) {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return false; }
            @Override public void sendSystemMessage(Component text) { if (isOfferingLine(text)) lines[0]++; }
        };
        var proxy = ArsNouveau.proxy;
        List<Component> tooltip = new ArrayList<>();
        try {
            ArsNouveau.proxy = new ServerProxy() {
                @Override public Player getPlayer() { return viewer; }
            };
            for (int frame = 0; frame < 60; frame++) tile.getTooltip(tooltip);
        } finally {
            ArsNouveau.proxy = proxy;
        }
        log("warp soothing: 60 frames of tooltip wrote " + lines[0] + " chat lines");
        check(tooltip.size() >= 120, "the brazier's tooltip was empty");
        check(lines[0] == 0, "60 frames of the brazier's tooltip wrote " + lines[0] + " chat lines");
        // This viewer has no research, and only the chat line is looked at here.
        boolean gating = ATConfig.REQUIRE_RESEARCH_GATING.get();
        try {
            ATConfig.REQUIRE_RESEARCH_GATING.set(false);
            tile.startRitual(viewer);
        } finally {
            ATConfig.REQUIRE_RESEARCH_GATING.set(gating);
        }
        check(lines[0] == 0, "the client's half of the click wrote a second chat line");
    }

    private void soothingWaits() {
        var player = login("ATWarped", base.south(2));
        ResearchManager.complete(player, ArsThaumaturgia.id("thaumic_rituals"));
        var tile = brazier(player, RitualWarpSoothing.ID);
        click(player, base, new ItemStack(item("thaumaturge:bath_salts")));
        WarpHelper.addWarp(player, 5, WarpType.TEMPORARY);
        WarpHelper.addWarp(player, 60, WarpType.NORMAL);
        int temporary = WarpHelper.getWarp(player).get(WarpType.TEMPORARY), normal = WarpHelper.getWarp(player).get(WarpType.NORMAL);
        click(player, base, ItemStack.EMPTY);
        check(tile.ritual != null && tile.ritual.isRunning(), "Warp Soothing did not start with its offering");
        stand(player, base.south(9));
        advance(60);
        check(tile.ritual != null, "Warp Soothing ended with nobody beside the brazier");
        check(WarpHelper.getWarp(player).get(WarpType.NORMAL) == normal, "Warp Soothing reached a player nine blocks away");
        stand(player, base.south(2));
        advance(5);
        int left = WarpHelper.getWarp(player).get(WarpType.NORMAL);
        log("warp soothing: normal " + normal + " -> " + left + ", temporary " + temporary + " -> " + WarpHelper.getWarp(player).get(WarpType.TEMPORARY));
        check(temporary > 0 && WarpHelper.getWarp(player).get(WarpType.TEMPORARY) == 0 && normal >= 10 && left == normal - 5, "Warp Soothing left " + left + " of " + normal + " normal Warp");
        check(tile.ritual == null, "Warp Soothing did not end after soothing a player");
    }

    // --- Eldritch Scrying ---

    private List<ClientboundLevelParticlesPacket> particles(ServerPlayer player, int ticks) {
        sent.get(player).clear();
        advance(ticks);
        return sent.get(player).stream().filter(ClientboundLevelParticlesPacket.class::isInstance).map(ClientboundLevelParticlesPacket.class::cast)
                .filter(p -> p.getParticle() instanceof ColorParticleTypeData && p.getCount() == 3)
                .filter(p -> !BlockPos.containing(p.getX(), p.getY(), p.getZ()).closerThan(base, 2.5)).toList();
    }

    private static ClientboundLevelParticlesPacket at(List<ClientboundLevelParticlesPacket> packets, BlockPos pos) {
        return packets.stream().filter(p -> BlockPos.containing(p.getX(), p.getY(), p.getZ()).equals(pos)).findFirst().orElse(null);
    }

    private void seen(List<ClientboundLevelParticlesPacket> packets, BlockPos pos, String what, int r, int g, int b) {
        var packet = at(packets, pos);
        if (packet == null) {
            check(false, "Eldritch Scrying does not show " + what);
            return;
        }
        if (!(packet.getParticle() instanceof ColorParticleTypeData glow)) {
            check(false, "Eldritch Scrying shows " + what + " with " + BuiltInRegistries.PARTICLE_TYPE.getKey(packet.getParticle().getType()) + ", which walls hide");
            return;
        }
        check(glow.disableDepthTest, "walls hide the glow on " + what);
        int off = Math.abs(glow.color.getRedInt() - r) + Math.abs(glow.color.getGreenInt() - g) + Math.abs(glow.color.getBlueInt() - b);
        check(off <= 6, "the glow on " + what + " is " + glow.color.getRedInt() + "," + glow.color.getGreenInt() + "," + glow.color.getBlueInt());
    }

    private void scrying() {
        BlockPos amber = base.east(4), far = base.offset(50, -30, 0), corner = base.offset(-52, 0, -52);
        var cinnabar = block("thaumaturge:ore_cinnabar").defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(7, 7, 7))) level.setBlock(pos, cinnabar, Block.UPDATE_CLIENTS);
        level.setBlock(far, cinnabar, Block.UPDATE_CLIENTS);
        level.setBlock(amber, block("thaumaturge:ore_amber").defaultBlockState(), Block.UPDATE_CLIENTS);
        try {
            var player = login("ATSeer", base.south(2));
            ResearchManager.complete(player, ArsThaumaturgia.id("thaumic_rituals"));
            var bystander = login("ATBystander", base.south(30));
            stand(player, base.south(2));
            var tile = brazier(player, RitualEldritchScrying.ID);
            click(player, base, ItemStack.EMPTY);
            advance(45);
            check(tile.ritual != null && tile.ritual.isRunning(), "Eldritch Scrying did not start");
            var shown = particles(player, 20);
            log("scrying: " + RitualEldritchScrying.countAround(level, base) + " blocks found, " + shown.size() + " marks sent in a second");
            check(shown.size() > 1, "Eldritch Scrying sent nothing");
            check(shown.size() <= 400, "Eldritch Scrying sent " + shown.size() + " particle packets in a second");
            seen(shown, amber, "Amber four blocks away", 255, 173, 38);
            seen(shown, far, "Cinnabar 50 blocks away", 230, 38, 38);
            check(!player.hasEffect(ModPotions.SCRYING_EFFECT), "Eldritch Scrying also gives Ars's scrying, in random colours");
            check(particles(bystander, 20).isEmpty(), "a player 30 blocks from the brazier sees the marks");

            // Down in the mine, a hundred blocks below the brazier, the marks are still there.
            stand(player, base.offset(40, -100, 0));
            seen(particles(player, 20), far, "Cinnabar to a player who went down to it", 230, 38, 38);
            level.setBlock(far, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            advance(20);
            check(at(particles(player, 20), far) == null, "Eldritch Scrying still marks ore that was mined");

            // The time spent is written to the world.
            var chunk = level.getChunkAt(base);
            chunk.setUnsaved(false);
            advance(25);
            check(chunk.isUnsaved(), "the time Eldritch Scrying has run is not saved");
        } finally {
            for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(7, 7, 7))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(far, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(amber, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // --- Meteor Boots ---

    private void meteor() {
        var player = login("ATMeteor", base);
        AuraHelper.addVis(level, base, 300);
        var plain = new ItemStack(item("thaumaturgicexploration:meteor_boots"));
        var bound = plain.copy();
        bound.set(ATRegistry.BOUND_ARS_SPELL.get(), new Spell(MethodTouch.INSTANCE, EffectBurst.INSTANCE, EffectHarm.INSTANCE));
        float burst = dive(player, plain);
        float both = dive(player, bound);
        ArsThaumaturgia.LOGGER.info("SELFTEST meteor boots: burst {}, burst and Harm {}", burst, both);
        check(burst > 0, "a Meteor Boots landing did no damage");
        check(both >= burst + 3, "Harm in the Meteor Boots added " + (both - burst) + " damage to a burst of " + burst);
    }

    /** What a golem two blocks from the landing loses to one real dive. */
    private float dive(ServerPlayer player, ItemStack boots) {
        var golem = EntityType.IRON_GOLEM.create(level);
        golem.setNoAi(true);
        golem.setPos(Vec3.atBottomCenterOf(base.north(2)));
        level.addFreshEntity(golem);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        advance(40);
        // Other test arenas put floors above spawn. Clear the entire descent, including headroom.
        for (int dy = 0; dy <= 52; dy++) level.setBlock(base.above(dy), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        stand(player, base.above(50));
        player.setOnGround(false);
        player.setNoGravity(false);
        advance(8);
        player.setShiftKeyDown(true);
        for (int i = 0; i < 100 && !player.onGround(); i++) advance(1);
        check(player.onGround() && player.blockPosition().equals(base),
                "Meteor dive ended at " + player.blockPosition() + " instead of " + base);
        advance(2);
        player.setShiftKeyDown(false);
        player.setNoGravity(true);
        float lost = golem.getMaxHealth() - golem.getHealth();
        golem.discard();
        return lost;
    }

    // --- Thaumaturgic Bases ---

    static final class Bases {
        static void bracelet(RitualWandSelfTest t) {
            var player = t.login("ATBracelet", t.base);
            var bracelet = com.arsthaumaturgia.compat.bases.BasesCompat.braceletStack();
            WandVisHelper.setAllVis(bracelet, com.leclowndu93150.thaumaturge.api.wands.WandVis.EMPTY);
            double cost = t.carry(player, bracelet, 3, 120);
            var wand = wand(ATRegistry.CAP_SOURCE_GEM.get(), ATRegistry.ROD_SOURCEWOOD.get(), false);
            WandVisHelper.setAllVis(wand, com.leclowndu93150.thaumaturge.api.wands.WandVis.EMPTY);
            double wandCost = t.carry(player, wand, 3, 120);
            log("bracelet: " + cost + " Mana a Vis, a wand with Source Gem caps " + wandCost);
            t.check(Math.abs(wandCost - 75) < 1, "a wand with Source Gem caps charges for " + wandCost + " Mana a Vis");
            t.check(Math.abs(cost - 75) < 1, "the Source Gem bracelet charges for " + cost + " Mana a Vis");
        }

        static void frame(RitualWandSelfTest t) {
            var player = t.login("ATGunner", t.base);
            var golem = EntityType.IRON_GOLEM.create(t.level);
            golem.setNoAi(true);
            golem.setPos(Vec3.atBottomCenterOf(t.base.north(8)));
            t.level.addFreshEntity(golem);
            var gun = new ItemStack(com.thaumaturgicbases.revolver.TBRevolver.REVOLVER.get());
            gun.set(com.thaumaturgicbases.revolver.TBRevolver.SLOT_COMPONENTS.get(com.thaumaturgicbases.revolver.TBRevolver.FRAME_SLOT).get(),
                    new com.thaumaturgicbases.revolver.TBRevolver.Level(ArsThaumaturgia.id("sigil"), 1));
            gun.set(com.thaumaturgicbases.revolver.TBRevolver.SHOTS.get(), 4);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, golem.getBoundingBox().getCenter());
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);
            player.gameMode.useItem(player, t.level, gun, InteractionHand.MAIN_HAND);
            // put away while the bullet is in the air
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            t.advance(15);
            log("revolver frame: golem lost " + (golem.getMaxHealth() - golem.getHealth()) + ", marked " + golem.hasEffect(MobEffects.GLOWING));
            t.check(golem.getHealth() < golem.getMaxHealth(), "the revolver did not hit");
            t.check(golem.hasEffect(MobEffects.GLOWING), "a Sigil bullet lost its mark because the gun was put away");
        }
    }
}
