package com.arsthaumaturgia;

import com.arsthaumaturgia.block.ThaumicSpellPrismBlock;
import com.arsthaumaturgia.block.ThaumicSpellPrismBlockEntity;
import com.arsthaumaturgia.glyph.AugmentVisTapped;
import com.arsthaumaturgia.glyph.AugmentWarped;
import com.arsthaumaturgia.glyph.EffectEssentiaSiphon;
import com.arsthaumaturgia.glyph.EffectFluxLance;
import com.arsthaumaturgia.glyph.EffectInfuseAspect;
import com.arsthaumaturgia.glyph.EffectSealCommand;
import com.arsthaumaturgia.registry.ATCritters;
import com.arsthaumaturgia.registry.ATRegistry;
import com.fundamentum.element.ElementAuras;
import com.fundamentum.whip.Whips;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.api.event.SpellResolveEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.block.BasicSpellTurret;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.common.network.PacketCastSpell;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentPierce;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBreak;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBurst;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectSlowfall;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.entity.champion.ChampionHelper;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.spell.item.FocusItems;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import com.leclowndu93150.thaumaturge.registry.TTGolemParts;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** Logged-in players use the real items on the real blocks while the server ticks. */
final class RealPathSelfTest {
    final MinecraftServer server;
    final ServerLevel level;
    private final List<String> failures;
    private final List<ServerPlayer> online = new ArrayList<>();
    final BlockPos base;

    RealPathSelfTest(ServerLevel level, List<String> failures) {
        this.server = level.getServer();
        this.level = level;
        this.failures = failures;
        var spawn = level.getChunkAt(level.getSharedSpawnPos()).getPos();
        this.base = new BlockPos(spawn.getBlockX(8), 220, spawn.getBlockZ(8));
    }

    static void run(ServerLevel level, List<String> failures) {
        new RealPathSelfTest(level, failures).runAll();
    }

    interface Scene {
        void play() throws Exception;
    }

    private void runAll() {
        load();
        scene("source bloom", this::sourceBloom);
        scene("spell prism", this::spellPrism);
        scene("two prisms on one spell", this::prismAspects);
        scene("spell whip", this::spellWhip);
        if (ModList.get().isLoaded("taintedmagic")) scene("spell katana", () -> Tainted.run(this));
        scene("essentia siphon", this::essentiaSiphon);
        scene("focus prices", this::focusPrices);
        scene("focus with Touch or no form", this::focusTouch);
        scene("focus with Lob and Cloud", this::focusSpread);
        scene("focus with the Ars part before a Cloud", this::focusBeforeCloud);
        scene("refused crossbow", this::refusedCrossbow);
        scene("Vis-Tapped bow and crossbow", this::tappedBows);
        scene("two crossbows and a saved arrow", this::tappedShotsKeepTheirVis);
        scene("Source Bloom light in a claim", this::bloomClaim);
        scene("focus delivered to the caster", this::focusSelf);
        scene("boots with a Self spell", this::selfBoots);
        scene("Vis-Tapped", this::visTapped);
        scene("Warped", this::warped);
        scene("Essentia Siphon on a row", this::siphonRow);
        scene("Verdant Purge", this::verdantPurge);
        scene("Infuse Aspect", this::infuseAspect);
        scene("Seal Command", this::sealCommand);
        scene("Flux Lance", this::fluxLance);
        scene("delayed Prism Ray, caster gone", () -> casterLeaves("delay", Map.of("ticks", 20), "prism_ray"));
        scene("delayed Ars part, caster gone", () -> casterLeaves("delay", Map.of("ticks", 20), "ars"));
        scene("echoed Ars part, caster gone", () -> casterLeaves("echo", Map.of("repeats", 3), "ars"));
    }

    void load() {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
    }

    void scene(String name, Scene scene) {
        clear();
        int before = failures.size();
        try {
            scene.play();
        } catch (Throwable t) {
            failures.add("real path, " + name + ": " + t + (t.getCause() == null ? "" : " / " + t.getCause()));
            ArsThaumaturgia.LOGGER.error("Real path scene {} threw", name, t);
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST real path {}: {}", name, failures.size() == before ? "ok" : "FAILED");
        for (ServerPlayer player : List.copyOf(online)) logout(player);
    }

    void check(boolean ok, String message) {
        if (!ok) failures.add("real path, " + message);
    }

    // --- stage ---

    void clear() {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-10, -1, -10), base.offset(10, 8, 10))) {
            level.setBlock(pos, (pos.getY() < base.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        }
        for (Entity e : level.getEntities((Entity) null, new AABB(base).inflate(16), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    void advance(int ticks) {
        for (int i = 0; i < ticks; i++) {
            server.tickServer(() -> true);
            for (ServerPlayer player : List.copyOf(online)) player.doTick();
        }
    }

    ServerPlayer login(String name) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(server, level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        online.add(player);
        stand(player, base);
        level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).keySet().forEach(id -> ResearchManager.complete(player, id));
        advance(80);
        stand(player, base);
        return player;
    }

    void logout(ServerPlayer player) {
        online.remove(player);
        server.getPlayerList().remove(player);
    }

    static void stand(ServerPlayer player, BlockPos pos) {
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
        player.setYHeadRot(180);
        player.setDeltaMovement(Vec3.ZERO);
        player.setOnGround(true);
    }

    Mob golemAt(BlockPos pos) {
        var golem = EntityType.IRON_GOLEM.create(level);
        golem.setNoAi(true);
        golem.setPos(Vec3.atBottomCenterOf(pos));
        level.addFreshEntity(golem);
        return golem;
    }

    static void use(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItem(player, player.serverLevel(), stack, InteractionHand.MAIN_HAND);
    }

    static void book(ServerPlayer player, Vec3 aim, AbstractSpellPart... parts) {
        book(player, 1000, aim, parts);
    }

    static void book(ServerPlayer player, int held, Vec3 aim, AbstractSpellPart... parts) {
        var book = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:archmage_spell_book")));
        book.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(parts)));
        var mana = CapabilityRegistry.getMana(player);
        mana.setMaxMana(1000);
        mana.setMana(held);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
        use(player, book);
        // The client answers the click with this packet, and the server casts.
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        buf.writeInt(0);
        buf.writeFloat(player.getXRot());
        buf.writeFloat(player.getYRot());
        buf.writeEnum(InteractionHand.MAIN_HAND);
        buf.writeBoolean(false);
        new PacketCastSpell(buf).onServerReceived(player.server, player);
    }

    // --- Source Bloom ---

    static SpellNode node(String id, Map<String, Integer> settings, SpellNode... children) {
        var key = ResourceKey.create(SpellPart.REGISTRY_KEY, id.contains(":") ? ResourceLocation.parse(id)
                : ResourceLocation.fromNamespaceAndPath("thaumaturge", id));
        return new SpellNode(key, Optional.empty(), settings, List.of(children));
    }

    static SpellNode bloom() {
        return node("ars_thaumaturgia:source_bloom", Map.of());
    }

    static ItemStack wand(ItemStack focus) {
        var wand = new ItemStack(TTItems.WAND.get());
        wand.set(TTDataComponents.WAND_PARTS.get(), new WandParts(TTWandParts.CAP_VOID.get(), TTWandParts.ROD_SILVERWOOD.get(), false));
        TTItems.WAND.get().socketFocus(wand, focus);
        WandVisHelper.fill(wand);
        return wand;
    }

    static int stored(ItemStack wand) {
        return WandVisHelper.getAllVis(wand).centivis().values().stream().mapToInt(Integer::intValue).sum();
    }

    private void sourceBloom() {
        var player = login("ATBloom");
        bloom(player, "touch", CastStyle.INSTANT, 5, node("touch", Map.of(), bloom()));
        bloom(player, "cloud among jars", CastStyle.INSTANT, 640,
                node("touch", Map.of(), node("cloud", Map.of("duration", 30), bloom())));
        bloom(player, "frugal cloud", CastStyle.INSTANT, 640,
                node("efficient", Map.of(), node("touch", Map.of(), node("cloud", Map.of("duration", 30), bloom()))));
        bloom(player, "frugal wide cloud", CastStyle.INSTANT, 640,
                node("efficient", Map.of(), node("touch", Map.of(), node("cloud", Map.of("duration", 30, "radius", 3), bloom()))));
        bloom(player, "frugal fan", CastStyle.INSTANT, 5,
                node("efficient", Map.of(), node("fan", Map.of("count", 7, "arc", 30), node("touch", Map.of(), bloom()))));
        bloom(player, "frugal scatter", CastStyle.INSTANT, 5,
                node("efficient", Map.of(), node("scatter", Map.of("forks", 8, "cone", 10), node("touch", Map.of(), bloom()))));
        bloom(player, "frugal scatter fan", CastStyle.INSTANT, 5,
                node("efficient", Map.of(), node("scatter", Map.of("forks", 8, "cone", 10),
                        node("fan", Map.of("count", 7, "arc", 30), node("touch", Map.of(), bloom())))));
        bloom(player, "echo", CastStyle.INSTANT, 60,
                node("echo", Map.of("repeats", 3), node("touch", Map.of(), bloom())));
        bloom(player, "channeled frugal fan", CastStyle.CHANNELED, 60,
                node("efficient", Map.of(), node("fan", Map.of("count", 7, "arc", 30), node("touch", Map.of(), bloom()))));
        bloom(player, "charged potency", CastStyle.CHARGED, 100,
                node("amplify", Map.of("level", 3), node("touch", Map.of(), bloom())));
        bloom(player, "charged frugal scatter", CastStyle.CHARGED, 100,
                node("efficient", Map.of(), node("scatter", Map.of("forks", 8, "cone", 10), node("touch", Map.of(), bloom()))));
    }

    private void bloom(ServerPlayer player, String name, CastStyle style, int ticks, SpellNode branch) {
        clear();
        stand(player, base);
        // Jars on every side of the air block the spell strikes into, and a wall behind it for spread casts.
        BlockPos air = base.north(2).above();
        List<BlockPos> jars = new ArrayList<>(List.of(air.east(), air.west(), air.above(), air.below()));
        for (int x = -2; x <= 2; x++) for (int y = -1; y <= 2; y++) jars.add(air.north().offset(x, y, 0));
        for (BlockPos pos : jars) level.setBlockAndUpdate(pos, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        Spells.setSpell(focus, new com.leclowndu93150.thaumaturge.api.spell.Spell(style,
                SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN).then(branch)));
        var wand = wand(focus);
        int before = stored(wand);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(air.north()));
        use(player, wand);
        advance(ticks);
        if (style == CastStyle.CHARGED) player.releaseUsingItem();
        if (style == CastStyle.CHANNELED) player.stopUsingItem();
        int paid = before - stored(player.getMainHandItem());
        int source = 0;
        for (BlockPos pos : jars) source += level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null).getSource();
        ArsThaumaturgia.LOGGER.info("SELFTEST bloom {}: paid {} centivis, got {} Source", name, paid, source);
        var problems = FocusItems.summary(focus, level.registryAccess(), player).orElseThrow().problems();
        // Thaumaturge 1.1.1 rejects this pair. On 1.1.0 the combined spell still has to pay for its output.
        if (name.equals("frugal scatter fan") && problems.size() == 1 && problems.get(0).fatal()
                && problems.get(0).message().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents reason
                && reason.getKey().equals("spell.thaumaturge.problem.spread_conflict")) {
            check(paid == 0 && source == 0, "rejected Scatter and Fan took " + paid + " centivis and gave " + source + " Source");
        } else {
            check(paid > 0, "Source Bloom " + name + " was not cast: " + problems);
            check(source > 0, "Source Bloom " + name + " gave no Source");
            check(source < paid, "Source Bloom " + name + " gave " + source + " Source for " + paid + " centivis, and a condenser sells 100 centivis for 100 Source");
        }
        advance(120);
    }

    // --- Thaumic Spell Prism ---

    private ThaumicSpellPrismBlockEntity prism(BlockPos pos, Direction facing, String aspect, int amount) {
        level.removeBlock(pos, false);
        level.setBlockAndUpdate(pos, ATRegistry.THAUMIC_SPELL_PRISM.get().defaultBlockState().setValue(ThaumicSpellPrismBlock.FACING, facing));
        var be = (ThaumicSpellPrismBlockEntity) level.getBlockEntity(pos);
        var holder = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY)
                .getHolderOrThrow(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", aspect)));
        be.addEssentia(holder, amount, Direction.DOWN);
        return be;
    }

    /** Shoots a spell book's projectile at {@code aim} and returns what the target lost in the tick it was hit. */
    private float shoot(ServerPlayer player, Vec3 aim, LivingEntity target) {
        float health = target.getHealth();
        book(player, aim, MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        for (int i = 0; i < 60 && target.getHealth() >= health; i++) advance(1);
        return health - target.getHealth();
    }

    private void spellPrism() {
        var player = login("ATPrism");
        // Out of reach, because a spell book does not cast at a block entity in reach.
        BlockPos at = base.north(7).above();
        Vec3 centre = Vec3.atCenterOf(at);

        var golem = golemAt(base.north(4));
        float plain = shoot(player, golem.getBoundingBox().getCenter(), golem);
        golem.discard();
        golem = golemAt(base.north(7).east(4));
        var prism = prism(at, Direction.EAST, "ignis", 4);
        float infused = shoot(player, centre, golem);
        ArsThaumaturgia.LOGGER.info("SELFTEST prism: plain hit {}, through an Ignis prism {}", plain, infused);
        check(plain > 0, "a projectile spell did no damage without a prism");
        check(prism.getStoredAmount() == 3, "the prism used " + (4 - prism.getStoredAmount()) + " essentia for one spell");
        check(golem.isOnFire(), "a spell through an Ignis prism did not burn its target");
        check(infused >= plain + 1, "the prism's bonus damage added " + (infused - plain));
        golem.discard();

        // Allies and players who may not be fought take no damage
        prism = prism(at, Direction.EAST, "gelum", 4);
        golem = golemAt(base.north(7).east(4));
        var team = level.getScoreboard().addPlayerTeam("at_prism");
        level.getScoreboard().addPlayerToTeam(player.getScoreboardName(), team);
        level.getScoreboard().addPlayerToTeam(golem.getScoreboardName(), team);
        int left = prism.getStoredAmount();
        shoot(player, centre, golem);
        check(prism.getStoredAmount() == left - 1, "a spell did not pass the prism toward a teammate");
        check(golem.getHealth() == golem.getMaxHealth(), "the prism hurt a teammate");
        check(!golem.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the prism slowed a teammate");
        level.getScoreboard().removePlayerTeam(team);
        golem.discard();

        var victim = login("ATVictim");
        stand(player, base);
        stand(victim, base.north(7).east(4));
        boolean pvp = server.isPvpAllowed();
        server.setPvpAllowed(false);
        left = prism.getStoredAmount();
        shoot(player, centre, victim);
        check(prism.getStoredAmount() == left - 1, "a spell did not pass the prism toward a player");
        check(victim.getHealth() == victim.getMaxHealth(), "the prism hurt a player with PvP off");
        check(!victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the prism slowed a player with PvP off");
        server.setPvpAllowed(true);
        check(shoot(player, centre, victim) > 0, "a spell did not hurt a player with PvP on");
        server.setPvpAllowed(pvp);
        logout(victim);

        // Light respects claims
        clear();
        BlockPos lit = at.east(3);
        level.setBlockAndUpdate(lit.east(), Blocks.STONE.defaultBlockState());
        prism = prism(at, Direction.EAST, "lux", 4);
        Consumer<BlockEvent.BreakEvent> claim = event -> event.setCanceled(true);
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, claim);
        book(player, centre, MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        advance(40);
        NeoForge.EVENT_BUS.unregister(claim);
        check(prism.getStoredAmount() == 3, "a spell did not pass the Lux prism");
        check(level.isEmptyBlock(lit), "the Lux prism placed light in a claim");
        book(player, centre, MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        advance(40);
        check(level.getBlockState(lit).getLightEmission() > 0, "the Lux prism left no light");

        // Two Motus prisms facing each other
        clear();
        BlockPos west = at.west(3);
        prism(west, Direction.EAST, "motus", 64);
        prism(west.east(6), Direction.WEST, "motus", 64);
        book(player, Vec3.atCenterOf(west), MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        double fastest = 0;
        for (int i = 0; i < 80; i++) {
            advance(1);
            for (var spell : level.getEntitiesOfClass(EntityProjectileSpell.class, new AABB(base).inflate(64))) {
                fastest = Math.max(fastest, spell.getDeltaMovement().length());
            }
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST prism: fastest between two Motus prisms {}", fastest);
        check(fastest > 1.1, "Motus prisms did not speed a spell up: " + fastest);
        check(fastest < 4.5, "Motus prisms sped a spell up to " + fastest + " blocks a tick");
    }

    private void prismAspects() {
        var player = login("ATPrisms");
        BlockPos first = base.north(7).above(), second = first.east(4);
        BlockPos mark = base.offset(4, 0, -3);
        var golem = golemAt(base.north(4));
        float plain = shoot(player, golem.getBoundingBox().getCenter(), golem);
        golem.discard();

        golem = golemAt(mark);
        var ignis = prism(first, Direction.EAST, "ignis", 4);
        var gelum = prism(second, Direction.SOUTH, "gelum", 4);
        float both = shoot(player, Vec3.atCenterOf(first), golem);
        ArsThaumaturgia.LOGGER.info("SELFTEST prism: plain hit {}, through Ignis and Gelum {}", plain, both);
        check(golem.isOnFire(), "a spell through Ignis and Gelum prisms did not burn its target");
        check(golem.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "a spell through Ignis and Gelum prisms did not slow its target");
        check(both >= plain + 2.5, "two prisms' bonus damage added " + (both - plain));
        check(ignis.getStoredAmount() == 3 && gelum.getStoredAmount() == 3,
                "one spell left " + ignis.getStoredAmount() + " Ignis and " + gelum.getStoredAmount() + " Gelum of 4 each");
        golem.discard();

        // The same aspect again adds nothing and costs nothing.
        golem = golemAt(mark);
        ignis = prism(first, Direction.EAST, "ignis", 4);
        var again = prism(second, Direction.SOUTH, "ignis", 4);
        shoot(player, Vec3.atCenterOf(first), golem);
        check(golem.isOnFire(), "a spell through two Ignis prisms did not burn its target");
        check(ignis.getStoredAmount() == 3 && again.getStoredAmount() == 4,
                "one spell left " + ignis.getStoredAmount() + " and " + again.getStoredAmount() + " Ignis of 4 each");
        golem.discard();

        // The other way round.
        golem = golemAt(mark);
        prism(first, Direction.EAST, "gelum", 4);
        prism(second, Direction.SOUTH, "ignis", 4);
        shoot(player, Vec3.atCenterOf(first), golem);
        check(golem.isOnFire(), "a spell through Gelum and Ignis prisms did not burn its target");
        check(golem.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "a spell through Gelum and Ignis prisms did not slow its target");
        golem.discard();

        // Every aspect that does something to a creature, all on one spell.
        golem = golemAt(mark);
        golem.setHealth(golem.getMaxHealth());
        List<ThaumicSpellPrismBlockEntity> row = new ArrayList<>(List.of(prism(first, Direction.EAST, "ignis", 4),
                prism(first.east(), Direction.EAST, "gelum", 4), prism(first.east(2), Direction.EAST, "perditio", 4),
                prism(first.east(3), Direction.EAST, "vitium", 4), prism(second, Direction.SOUTH, "lux", 4)));
        shoot(player, Vec3.atCenterOf(first), golem);
        for (var one : row) check(one.getStoredAmount() == 3, "one spell left " + one.getStoredAmount() + " of 4 in a prism of the row");
        check(golem.isOnFire(), "a spell with every aspect did not burn its target");
        for (var effect : List.of(MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.WITHER, MobEffects.GLOWING)) {
            check(golem.hasEffect(effect), "a spell with every aspect did not give its target " + effect.getRegisteredName());
        }
        golem.discard();
        for (int i = 1; i < 4; i++) level.removeBlock(first.east(i), false);
    }

    // --- whip and katana ---

    static ItemStack harmFocus() {
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        if (!ATRegistry.SOURCE_FOCUS_ARCHMAGE.get().bindSpell(focus, new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE), null)) {
            throw new IllegalStateException("Unable to bind Harm");
        }
        return focus;
    }

    private void spellWhip() {
        var player = login("ATWhip");
        var golem = golemAt(base.north(4));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ATRegistry.SPELL_WHIP.get()));
        AuraHelper.addVis(level, player.blockPosition(), 200);
        float bare = lash(player, golem);
        player.getMainHandItem().set(ATRegistry.BOUND_ARS_SPELL.get(), new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE));
        float bound = lash(player, golem);
        ArsThaumaturgia.LOGGER.info("SELFTEST whip: best swing {} bare, {} with Harm written on it", bare, bound);
        check(bare > 0, "the Spell Whip did not hit");
        check(bound >= bare + 3, "Harm on the Spell Whip added " + (bound - bare) + " damage");
    }

    /** The most a golem loses to one real swing, from near to the tip of the whip. */
    private float lash(ServerPlayer player, Mob golem) {
        float best = 0;
        for (int i = 0; i < 8; i++) {
            golem.setPos(Vec3.atBottomCenterOf(base.north(3)).add(0, 0, -0.5 * i));
            golem.setHealth(golem.getMaxHealth());
            player.lookAt(EntityAnchorArgument.Anchor.EYES, golem.getBoundingBox().getCenter());
            if (!Whips.swing(player)) throw new IllegalStateException("the whip would not swing");
            advance(40);
            best = Math.max(best, golem.getMaxHealth() - golem.getHealth());
        }
        return best;
    }

    static final class Tainted {
        static void run(RealPathSelfTest t) {
            var player = t.login("ATKatana");
            var level = t.level;
            var golem = t.golemAt(t.base.north(2));
            var beside = t.golemAt(t.base.north(2).east(1));
            AuraHelper.addVis(level, player.blockPosition(), 200);
            // Thaumaturge turns Vis over a chunk's base into Flux at random, so give the chunks room for it.
            for (var pos : new BlockPos[] {player.blockPosition(), golem.blockPosition()}) {
                var aura = com.leclowndu93150.thaumaturge.content.aura.AuraManager.chunkAt(level, new net.minecraft.world.level.ChunkPos(pos));
                aura.setBase((short) Math.max(aura.getBase(), aura.getVis() * 1.5F));
            }
            var plain = new ItemStack(com.arsthaumaturgia.compat.tainted.TaintedCompat.SPELL_KATANA.get());
            var bound = plain.copy();
            bound.set(ATRegistry.BOUND_ARS_SPELL.get(), new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE));
            float clean = AuraHelper.getFlux(level, golem.blockPosition());
            float bare = strike(t, player, golem, plain);
            float flux = AuraHelper.getFlux(level, golem.blockPosition());
            float hit = strike(t, player, golem, bound);
            float added = AuraHelper.getFlux(level, golem.blockPosition()) - flux;
            ArsThaumaturgia.LOGGER.info("SELFTEST katana: {} bare, {} with Harm bound, golem beside lost {}, flux {}", bare, hit,
                    beside.getMaxHealth() - beside.getHealth(), added);
            t.check(bare > 0, "the Spell Katana did not hit");
            t.check(flux <= clean, "a Spell Katana with no spell left flux");
            t.check(!player.getCooldowns().isOnCooldown(plain.getItem()), "casting put the Spell Katana on cooldown and held back its charged strike");
            t.check(hit >= bare + 3, "Harm on the Spell Katana added " + (hit - bare) + " damage");
            t.check(added > 0.2F && added < 0.75F, "one Spell Katana strike left " + added + " flux");
        }

        private static float strike(RealPathSelfTest t, ServerPlayer player, Mob golem, ItemStack katana) {
            player.setItemInHand(InteractionHand.MAIN_HAND, katana);
            t.advance(60);
            stand(player, t.base);
            golem.setHealth(golem.getMaxHealth());
            player.lookAt(EntityAnchorArgument.Anchor.EYES, golem.getBoundingBox().getCenter());
            player.attack(golem);
            return golem.getMaxHealth() - golem.getHealth();
        }
    }

    // --- Essentia Siphon ---

    private void siphon(ServerPlayer player, BlockPos at) {
        player.setShiftKeyDown(true);
        book(player, Vec3.atCenterOf(at), MethodTouch.INSTANCE, EffectEssentiaSiphon.INSTANCE);
        advance(2);
        player.setShiftKeyDown(false);
    }

    private int crystals() {
        var crystal = BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:essentia_crystal"));
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(12), e -> e.getItem().is(crystal)).size();
    }

    int crystalCount() {
        var crystal = BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:essentia_crystal"));
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(12), e -> e.getItem().is(crystal)).stream()
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    private void essentiaSiphon() {
        var player = login("ATSiphon");
        BlockPos at = base.north(2).above();
        level.setBlockAndUpdate(at, Blocks.SHULKER_BOX.defaultBlockState());
        ((ShulkerBoxBlockEntity) level.getBlockEntity(at)).setItem(0, new ItemStack(Items.DIAMOND, 5));
        siphon(player, at);
        check(level.getBlockEntity(at) instanceof ShulkerBoxBlockEntity box && box.getItem(0).getCount() == 5,
                "Essentia Siphon destroyed a filled shulker box");

        level.setBlockAndUpdate(at, Blocks.OAK_LOG.defaultBlockState());
        List<String> asked = new ArrayList<>();
        Consumer<BlockEvent.BreakEvent> claim = event -> {
            asked.add(event.getPlayer().getGameProfile().getName());
            event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, claim);
        siphon(player, at);
        NeoForge.EVENT_BUS.unregister(claim);
        check(level.getBlockState(at).is(Blocks.OAK_LOG) && crystals() == 0, "Essentia Siphon broke a log in a claim");
        check(asked.contains("ATSiphon"), "Essentia Siphon did not ask the claim as its caster: " + asked);

        siphon(player, at);
        check(level.isEmptyBlock(at) && crystals() > 0, "Essentia Siphon did not turn a log into crystals");

        int plain = crystalCount();
        clear();
        level.setBlockAndUpdate(at, Blocks.OAK_LOG.defaultBlockState());
        player.setShiftKeyDown(true);
        book(player, Vec3.atCenterOf(at), MethodTouch.INSTANCE, EffectEssentiaSiphon.INSTANCE, AugmentWarped.INSTANCE);
        player.setShiftKeyDown(false);
        check(crystalCount() == plain + 1, "a Warped Essentia Siphon gave " + crystalCount() + " crystals against " + plain);
    }

    // --- Source Focus ---

    static ItemStack bind(AbstractSpellPart... parts) {
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        ATRegistry.SOURCE_FOCUS_ARCHMAGE.get().bindSpell(focus, new Spell(parts), null);
        return focus;
    }

    static ItemStack design(ItemStack focus, UnaryOperator<SpellNode> around) {
        SpellNode bridge = Spells.spellOf(focus).root().children().getFirst();
        Spells.setSpell(focus, new com.leclowndu93150.thaumaturge.api.spell.Spell(CastStyle.INSTANT,
                SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN).then(around.apply(bridge))));
        return focus;
    }

    /** Casts a focus from a full wand and returns the centivis it took. */
    private int castFocus(ServerPlayer player, ItemStack focus, Vec3 aim) {
        var wand = wand(focus);
        int before = stored(wand);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, aim);
        use(player, wand);
        advance(1);
        return before - stored(player.getMainHandItem());
    }

    private void focusPrices() {
        var player = login("ATPrices");
        int single = landings(player, "alone", 20, 0, bridge -> bridge);
        landings(player, "touch", 20, single, bridge -> node("touch", Map.of(), bridge));
        int fan = landings(player, "fan", 20, single, bridge -> node("fan", Map.of("count", 7, "arc", 30), node("touch", Map.of(), bridge)));
        check(fan >= single * 6, "a fan of seven cost " + fan + " centivis against " + single + " for one hit");
        landings(player, "echo", 100, single, bridge -> node("echo", Map.of("repeats", 3), node("touch", Map.of(), bridge)));
        landings(player, "cloud", 640, single, bridge -> node("touch", Map.of(), node("cloud", Map.of("duration", 30, "radius", 3), bridge)));
        int with = landings(player, "touch with fire", 20, single, bridge -> node("touch", Map.of(), node("fire", Map.of(), bridge)));
        int without = landings(player, "touch again", 20, single, bridge -> node("touch", Map.of(), bridge));
        check(with > without, "a Thaumaturge fire part beside the Ars part cost nothing: " + with + " against " + without);
    }

    /** Casts over a group of golems and compares the price with how often the Ars spell landed. */
    private int landings(ServerPlayer player, String name, int ticks, int single, UnaryOperator<SpellNode> around) {
        clear();
        stand(player, base);
        for (int x = -2; x <= 2; x++) golemAt(base.north(3).east(x));
        int[] landed = {0};
        Consumer<SpellResolveEvent.Post> count = event -> {
            if (event.shooter == player) landed[0]++;
        };
        NeoForge.EVENT_BUS.addListener(SpellResolveEvent.Post.class, count);
        var focus = bind(MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        int paid = castFocus(player, design(focus, around), Vec3.atCenterOf(base.north(3).above()));
        advance(ticks);
        NeoForge.EVENT_BUS.unregister(count);
        ArsThaumaturgia.LOGGER.info("SELFTEST focus {}: paid {} centivis, landed {} times", name, paid, landed[0]);
        check(paid > 0, "a focus with " + name + " was not cast: "
                + FocusItems.summary(focus, level.registryAccess(), player).orElseThrow().problems());
        check(landed[0] > 0, "a focus with " + name + " never landed its Ars spell");
        check(paid + 1 >= landed[0] * single, "a focus with " + name + " landed " + landed[0] + " times for " + paid + " centivis, and one landing costs " + single);
        return paid;
    }

    private void focusTouch() {
        var player = login("ATTouch");
        int nothing = castFocus(player, harmFocus(), Vec3.atCenterOf(base.north(3).above()));
        check(nothing == 0, "a Touch focus aimed at nothing took " + nothing + " centivis");
        var golem = golemAt(base.north(3));
        int paid = castFocus(player, harmFocus(), golem.getBoundingBox().getCenter());
        ArsThaumaturgia.LOGGER.info("SELFTEST touch focus: paid {} centivis, golem lost {}", paid, golem.getMaxHealth() - golem.getHealth());
        check(paid > 0 && golem.getHealth() < golem.getMaxHealth(), "a Touch focus took " + paid + " centivis and did not hurt its target");
        golem.setHealth(golem.getMaxHealth());
        advance(30);
        int formless = castFocus(player, bind(EffectHarm.INSTANCE), golem.getBoundingBox().getCenter());
        check(formless == 0 || golem.getHealth() < golem.getMaxHealth(), "a focus with no form took " + formless + " centivis and did nothing");
        golem.setHealth(golem.getMaxHealth());
        advance(30);
        formless = castFocus(player, design(bind(EffectHarm.INSTANCE), bridge -> node("delay", Map.of("ticks", 20), bridge)), golem.getBoundingBox().getCenter());
        advance(40);
        check(formless == 0 || golem.getHealth() < golem.getMaxHealth(), "a delayed focus with no form took " + formless + " centivis and did nothing");
    }

    private void focusSpread() {
        var player = login("ATSpread");
        var left = golemAt(base.north(3));
        var right = golemAt(base.north(3));
        left.setPos(left.position().add(-1.4, 0, 0));
        right.setPos(right.position().add(1.4, 0, 0));
        Vec3 ground = Vec3.atBottomCenterOf(base.north(4));
        int lob = castFocus(player, design(bind(MethodTouch.INSTANCE, EffectHarm.INSTANCE), bridge -> node("lob", Map.of(), bridge)), ground);
        advance(60);
        float lostLeft = left.getMaxHealth() - left.getHealth();
        float lostRight = right.getMaxHealth() - right.getHealth();
        check(lob > 0 && lostLeft > 0 && lostRight > 0, "a Lob on the ground between two golems did " + lostLeft + " and " + lostRight + " damage");

        clear();
        stand(player, base);
        int cloud = castFocus(player, design(bind(MethodTouch.INSTANCE, EffectHarm.INSTANCE),
                bridge -> node("touch", Map.of(), node("cloud", Map.of("duration", 30, "radius", 3), bridge))), Vec3.atBottomCenterOf(base.north(2)));
        // Out of the cloud, where the caster would take landings too
        stand(player, base.south(5));
        advance(400);
        var late = golemAt(base.north(2));
        advance(160);
        float lostLate = late.getMaxHealth() - late.getHealth();
        ArsThaumaturgia.LOGGER.info("SELFTEST focus spread: Lob {} centivis, {} and {} damage. Cloud {} centivis, a golem walking in after 20 s lost {} in 8 s",
                lob, lostLeft, lostRight, cloud, lostLate);
        check(cloud > 0 && lostLate >= 15, "a cloud on the ground had only " + lostLate + " damage left for a golem that walked in after 20 seconds");

        // One Warped cast is one payment, however often it lands
        clear();
        stand(player, base);
        for (int x = -2; x <= 2; x++) golemAt(base.north(3).east(x));
        int before = WarpHelper.getWarp(player).get(WarpType.TEMPORARY);
        castFocus(player, design(bind(MethodTouch.INSTANCE, EffectFluxLance.INSTANCE, AugmentWarped.INSTANCE),
                bridge -> node("fan", Map.of("count", 7, "arc", 90), node("touch", Map.of(), bridge))), Vec3.atCenterOf(base.north(3).above()));
        advance(5);
        int warp = WarpHelper.getWarp(player).get(WarpType.TEMPORARY) - before;
        check(warp == 2, "one Warped fan cast from a focus gave " + warp + " Warp");
    }

    private void focusBeforeCloud() {
        var player = login("ATBeside");
        beforeCloud(player, "Touch, Ars, Cloud", bridge -> node("touch", Map.of(), bridge.then(fireCloud())));
        beforeCloud(player, "a Split with a Cloud", bridge -> node("branch", Map.of(), node("touch", Map.of(), bridge), node("touch", Map.of(), fireCloud())));
    }

    private static SpellNode fireCloud() {
        return node("cloud", Map.of("duration", 5), node("fire", Map.of()));
    }

    /** A Break that lands on a block as the cloud appears, not out of it. */
    private void beforeCloud(ServerPlayer player, String name, UnaryOperator<SpellNode> around) {
        clear();
        stand(player, base);
        BlockPos wall = base.north(3).above();
        level.setBlockAndUpdate(wall, Blocks.DIRT.defaultBlockState());
        int paid = castFocus(player, design(bind(MethodTouch.INSTANCE, EffectBreak.INSTANCE), around), Vec3.atCenterOf(wall));
        stand(player, base.south(6));
        advance(110);
        check(paid > 0, "a focus with " + name + " was not cast");
        check(level.isEmptyBlock(wall), "a focus with " + name + " took " + paid + " centivis and its Ars spell never landed on the block");
    }

    private void refusedCrossbow() {
        var player = login("ATCrossbow");
        AuraHelper.addVis(level, player.blockPosition(), 100);
        var bow = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:spell_crossbow")));
        bow.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(MethodProjectile.INSTANCE, EffectFluxLance.INSTANCE, AugmentVisTapped.INSTANCE)));
        player.getInventory().add(new ItemStack(Items.ARROW, 16));
        use(player, bow);
        advance(40);
        CapabilityRegistry.getMana(player).setMana(0);
        float before = AuraHelper.getVis(level, player.blockPosition());
        player.releaseUsingItem();
        float drained = before - AuraHelper.getVis(level, player.blockPosition());
        check(!CrossbowItem.isCharged(player.getMainHandItem()), "a Spell Crossbow loaded without mana");
        check(drained < 0.01F, "a Spell Crossbow refused for mana drew " + drained + " vis");
        use(player, player.getMainHandItem());
        advance(40);
        CapabilityRegistry.getMana(player).setMaxMana(1000);
        CapabilityRegistry.getMana(player).setMana(1000);
        before = AuraHelper.getVis(level, player.blockPosition());
        player.releaseUsingItem();
        drained = before - AuraHelper.getVis(level, player.blockPosition());
        ArsThaumaturgia.LOGGER.info("SELFTEST crossbow: a paid load drew {} vis", drained);
        check(CrossbowItem.isCharged(player.getMainHandItem()) && drained > 1, "a paid Vis-Tapped Spell Crossbow drew " + drained + " vis");
    }

    /** A loaded crossbow keeps its own drawn Vis while another one loads, and so does an arrow saved in flight. */
    private void tappedShotsKeepTheirVis() throws Exception {
        for (boolean crossbow : new boolean[]{true, false}) {
            clear();
            var player = login(crossbow ? "ATTwoCrossbows" : "ATSavedArrow");
            stand(player, base);
            player.getInventory().clearContent();
            var golem = golemAt(base.north(6));
            AuraHelper.addVis(level, player.blockPosition(), 100);
            CapabilityRegistry.getMana(player).setMaxMana(1000);
            CapabilityRegistry.getMana(player).setMana(1000);
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", crossbow ? "spell_crossbow" : "spell_bow"));
            var tapped = new ItemStack(item);
            tapped.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(MethodProjectile.INSTANCE, EffectFluxLance.INSTANCE, AugmentVisTapped.INSTANCE)));
            var plain = new ItemStack(item);
            plain.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(MethodProjectile.INSTANCE, EffectFluxLance.INSTANCE)));
            player.getInventory().setItem(9, new ItemStack(Items.ARROW, 16));
            int[] landed = {0};
            Consumer<SpellResolveEvent.Post> count = event -> {
                if (event.spell.getInstanceCount(AugmentVisTapped.INSTANCE) > 0) landed[0]++;
            };
            NeoForge.EVENT_BUS.addListener(SpellResolveEvent.Post.class, count);
            float before = AuraHelper.getVis(level, player.blockPosition());
            StageSelfTest.stillAura(level, player.blockPosition(), () -> {
                player.lookAt(EntityAnchorArgument.Anchor.EYES, golem.getBoundingBox().getCenter());
                use(player, tapped);
                advance(40);
                player.releaseUsingItem();
                if (crossbow) {
                    var first = player.getMainHandItem().copy();
                    check(CrossbowItem.isCharged(first), "the Vis-Tapped crossbow did not load");
                    advance(5);
                    use(player, plain);
                    advance(40);
                    player.releaseUsingItem();
                    check(CrossbowItem.isCharged(player.getMainHandItem()), "the second crossbow did not load");
                    advance(5);
                    use(player, first);
                } else {
                    var found = level.getEntitiesOfClass(com.hollingsworth.arsnouveau.common.entity.EntitySpellArrow.class, player.getBoundingBox().inflate(16));
                    check(found.size() == 1, "the Vis-Tapped bow shot " + found.size() + " arrows");
                    if (found.isEmpty()) return;
                    var saved = new net.minecraft.nbt.CompoundTag();
                    found.getFirst().save(saved);
                    found.getFirst().discard();
                    advance(1);
                    player.getPersistentData().remove("ars_thaumaturgia_tap_bow");
                    var loaded = net.minecraft.world.entity.EntityType.create(saved, level).orElseThrow();
                    level.addFreshEntity(loaded);
                }
                for (int i = 0; i < 40 && landed[0] == 0; i++) advance(1);
            });
            NeoForge.EVENT_BUS.unregister(count);
            float drawn = before - AuraHelper.getVis(level, player.blockPosition());
            String what = crossbow ? "a Vis-Tapped crossbow shot after another one loaded" : "a Vis-Tapped arrow saved in flight";
            ArsThaumaturgia.LOGGER.info("SELFTEST {}: drew {} vis, landed {} times", what, drawn, landed[0]);
            check(landed[0] > 0, what + " never landed its spell");
            check(Math.abs(drawn - 1.5F) < 0.05F, what + " drew " + drawn + " vis, not 1.5");
        }
    }

    private void tappedBows() throws Exception {
        var player = login("ATBow");
        for (String id : List.of("spell_bow", "spell_crossbow")) {
            clear();
            stand(player, base);
            player.getInventory().clearContent();
            var golem = golemAt(base.north(6));
            AuraHelper.addVis(level, player.blockPosition(), 100);
            CapabilityRegistry.getMana(player).setMaxMana(1000);
            CapabilityRegistry.getMana(player).setMana(1000);
            var weapon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", id)));
            weapon.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(MethodProjectile.INSTANCE, EffectFluxLance.INSTANCE, AugmentVisTapped.INSTANCE)));
            player.getInventory().setItem(9, new ItemStack(Items.ARROW, 16));
            int[] landed = {0};
            Consumer<SpellResolveEvent.Post> count = event -> {
                if (event.shooter == player) landed[0]++;
            };
            NeoForge.EVENT_BUS.addListener(SpellResolveEvent.Post.class, count);
            float before = AuraHelper.getVis(level, player.blockPosition());
            StageSelfTest.stillAura(level, player.blockPosition(), () -> {
                player.lookAt(EntityAnchorArgument.Anchor.EYES, golem.getBoundingBox().getCenter());
                use(player, weapon);
                advance(40);
                player.releaseUsingItem();
                // The bow has shot; the crossbow is loaded and shoots with the next click.
                if (CrossbowItem.isCharged(player.getMainHandItem())) {
                    advance(5);
                    use(player, player.getMainHandItem());
                }
                for (int i = 0; i < 40 && landed[0] == 0; i++) advance(1);
            });
            NeoForge.EVENT_BUS.unregister(count);
            float drawn = before - AuraHelper.getVis(level, player.blockPosition());
            ArsThaumaturgia.LOGGER.info("SELFTEST Vis-Tapped {}: drew {} vis, landed {} times", id, drawn, landed[0]);
            check(landed[0] > 0, "a Vis-Tapped " + id + " never landed its spell");
            check(Math.abs(drawn - 1.5F) < 0.05F, "one shot of a Vis-Tapped " + id + " drew " + drawn + " vis, not 1.5");
        }
    }

    private void bloomClaim() {
        var player = login("ATBloomClaim");
        BlockPos wall = base.north(3).above();
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        var focus = new ItemStack(ATRegistry.SOURCE_FOCUS_ARCHMAGE.get());
        Spells.setSpell(focus, new com.leclowndu93150.thaumaturge.api.spell.Spell(CastStyle.INSTANT,
                SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN).then(node("touch", Map.of(), bloom()))));
        Consumer<BlockEvent.BreakEvent> claim = event -> event.setCanceled(true);
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, claim);
        castFocus(player, focus, Vec3.atCenterOf(wall));
        NeoForge.EVENT_BUS.unregister(claim);
        check(level.isEmptyBlock(wall.south()), "Source Bloom placed its light in a claim");
        advance(30);
        castFocus(player, focus, Vec3.atCenterOf(wall));
        check(!level.isEmptyBlock(wall.south()), "Source Bloom placed no light outside a claim");
    }

    private void focusSelf() {
        var player = login("ATSelf");
        var golem = golemAt(base.north(4));
        var focus = design(bind(MethodProjectile.INSTANCE, EffectSlowfall.INSTANCE), bridge -> node("self", Map.of(), bridge));
        int paid = castFocus(player, focus, golem.getBoundingBox().getCenter());
        advance(30);
        check(paid > 0, "a Self focus was not cast");
        check(!golem.hasEffect(MobEffects.SLOW_FALLING), "a spell delivered to its caster flew off at a golem");
        check(player.hasEffect(MobEffects.SLOW_FALLING), "a spell delivered to its caster did not reach the caster");
    }

    private void selfBoots() {
        var player = login("ATBoots");
        AuraHelper.addVis(level, player.blockPosition(), 200);
        var boots = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:traveller_boots")));
        boots.set(ATRegistry.BOUND_ARS_SPELL.get(), new Spell(MethodSelf.INSTANCE, EffectSlowfall.INSTANCE));
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.causeFallDamage(6, 1, player.damageSources().fall());
        check(player.hasEffect(MobEffects.SLOW_FALLING), "a Self spell on boots did not reach the wearer");
    }

    // --- augments ---

    /** Mana, vis and flux of one spell book cast at a golem in a chunk holding {@code vis}. */
    private float[] tap(ServerPlayer player, Mob golem, float vis, AbstractSpellPart... parts) {
        advance(30);
        BlockPos pos = player.blockPosition();
        AuraHelper.drainVis(level, pos, 100000, false);
        AuraHelper.drainFlux(level, pos, 100000, false);
        if (vis > 0) AuraHelper.addVis(level, pos, vis);
        golem.setHealth(golem.getMaxHealth());
        float before = AuraHelper.getVis(level, pos);
        book(player, golem.getBoundingBox().getCenter(), parts);
        return new float[] {(float) (1000 - CapabilityRegistry.getMana(player).getCurrentMana()), before - AuraHelper.getVis(level, pos),
                AuraHelper.getFlux(level, pos)};
    }

    private void visTapped() {
        var player = login("ATTapped");
        var golem = golemAt(base.north(2));
        var tapped = AugmentVisTapped.INSTANCE;
        var amplify = AugmentAmplify.INSTANCE;
        float[] thin = tap(player, golem, 0, MethodTouch.INSTANCE, EffectFluxLance.INSTANCE, amplify, amplify, amplify, tapped);
        float[] rich = tap(player, golem, 100, MethodTouch.INSTANCE, EffectFluxLance.INSTANCE, amplify, amplify, amplify, tapped);
        float[] low = tap(player, golem, 1, MethodTouch.INSTANCE, EffectFluxLance.INSTANCE, amplify, amplify, amplify, tapped);
        float[] stacked = tap(player, golem, 100, MethodTouch.INSTANCE, EffectFluxLance.INSTANCE, amplify, amplify, amplify, tapped, tapped, tapped);
        String all = " (mana, vis, flux) empty aura " + Arrays.toString(thin) + ", full " + Arrays.toString(rich)
                + ", 1 vis " + Arrays.toString(low) + ", three copies " + Arrays.toString(stacked);
        ArsThaumaturgia.LOGGER.info("SELFTEST Vis-Tapped{}", all);
        check(thin[0] > rich[0], "Vis-Tapped saved mana with no vis to draw" + all);
        check(thin[2] <= 0.01F, "Vis-Tapped left flux without drawing vis" + all);
        check(rich[1] > 0.5F && thin[0] - rich[0] <= rich[1] * 25 + 1, "Vis-Tapped saved more mana than its vis is worth" + all);
        check(low[1] > 0 && low[2] <= low[1], "Vis-Tapped left more flux than the vis it drew" + all);
        check(stacked[1] <= rich[1] + 0.1F, "three copies of Vis-Tapped drew more than one" + all);
    }

    /** The player places a turret facing north, writes a spell on it and leaves a full jar beside it. */
    private void turret(ServerPlayer player, Block turret, BlockPos at, AbstractSpellPart... parts) {
        level.setBlockAndUpdate(at, turret.defaultBlockState().setValue(BasicSpellTurret.FACING, Direction.NORTH));
        level.setBlockAndUpdate(at.east(), BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, at.east(), null).setSource(5000);
        var paper = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:spell_parchment")));
        paper.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(parts)));
        player.setItemInHand(InteractionHand.MAIN_HAND, paper);
        player.gameMode.useItemOn(player, level, paper, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
    }

    private void siphonRow() {
        var player = login("ATRow");
        for (String id : List.of("ars_nouveau:basic_spell_turret", "ars_thaumaturgia:thauminite_spell_turret")) {
            var turret = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
            if (turret == Blocks.AIR) continue;
            int one = siphonRow(player, turret, 1);
            int row = siphonRow(player, turret, 5);
            ArsThaumaturgia.LOGGER.info("SELFTEST siphon from {}: {} crystals from one shulker, {} from a row of five", id, one, row);
            check(one > 0, id + " got nothing from a weakened shulker");
            check(row == one, id + " got " + row + " crystals from a row of five shulkers and " + one + " from one");
        }
    }

    private int siphonRow(ServerPlayer player, Block turret, int shulkers) {
        clear();
        stand(player, base.south(2));
        BlockPos at = base.north(1);
        turret(player, turret, at, MethodProjectile.INSTANCE, AugmentPierce.INSTANCE, AugmentPierce.INSTANCE,
                AugmentPierce.INSTANCE, AugmentPierce.INSTANCE, EffectEssentiaSiphon.INSTANCE);
        for (int i = 0; i < shulkers; i++) mob(EntityType.SHULKER, at.north(2 + i)).setHealth(4);
        advance(60);
        int jar = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, at.east(), null).getSource();
        level.setBlockAndUpdate(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        // End this test after one payment. Other scenes have jars in range of the delayed second cast.
        for (int i = 0; i < 20 && level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, at.east(), null).getSource() == jar; i++) advance(1);
        int spent = jar - level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, at.east(), null).getSource();
        check(spent > 0, "no Source paid for the Siphon cast");
        level.removeBlock(at.west(), false);
        level.removeBlock(at.east(), false);
        level.removeBlock(at, false);
        advance(30);
        return crystalCount();
    }

    private void warped() {
        var player = login("ATWarped");
        for (int x = -1; x <= 1; x++) golemAt(base.north(3).east(x));
        var warp = WarpHelper.getWarp(player);
        int before = warp.get(WarpType.TEMPORARY);
        book(player, Vec3.atCenterOf(base.north(3).above()), MethodTouch.INSTANCE, EffectBurst.INSTANCE, EffectFluxLance.INSTANCE, AugmentWarped.INSTANCE);
        advance(5);
        int burst = WarpHelper.getWarp(player).get(WarpType.TEMPORARY) - before;
        check(burst == 2, "one Warped spell over three golems gave " + burst + " Warp");

        // A turret set by the player shoots for the player
        clear();
        stand(player, base);
        stand(player, base.south(2));
        BlockPos at = base.north(1);
        turret(player, BlockRegistry.BASIC_SPELL_TURRET.get(), at, MethodProjectile.INSTANCE, EffectFluxLance.INSTANCE, AugmentWarped.INSTANCE);
        advance(60);
        // Put the target in the projectile path after the turret finishes warming up.
        var golem = golemAt(at.north(5));
        check(golem.isAlive() && level.getEntity(golem.getUUID()) == golem, "Warped target failed to spawn");
        before = WarpHelper.getWarp(player).get(WarpType.TEMPORARY);
        level.setBlockAndUpdate(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        int jar = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, at.east(), null).getSource();
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            advance(1);
            for (var spell : level.getEntitiesOfClass(EntityProjectileSpell.class, new AABB(base).inflate(12))) seen.add(i + " " + spell.position());
        }
        String shot = " (turret paid " + (jar - level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, at.east(), null).getSource()) + ", projectile " + seen + ")";
        int owed = WarpHelper.getWarp(player).get(WarpType.TEMPORARY) - before;
        ArsThaumaturgia.LOGGER.info("SELFTEST Warped: burst gave {} Warp, turret {} for {} damage", burst, owed, golem.getMaxHealth() - golem.getHealth());
        check(golem.getHealth() < golem.getMaxHealth(), "the turret did not hit" + shot);
        check(owed == 2, "a Warped turret spell gave its owner " + owed + " Warp");
    }

    // --- golems, aspects, flux ---

    private EntityThaumaturgeGolem servant(BlockPos pos, ServerPlayer owner) {
        var golem = TTEntities.THAUMATURGE_GOLEM.get().create(level);
        golem.setProperties(GolemProperties.createDefault().withMaterial(ATCritters.FLOURISHING_ARCHWOOD.get()).withAddon(TTGolemParts.ADDON_FIGHTER.get()));
        golem.setPos(Vec3.atBottomCenterOf(pos));
        golem.setNoAi(true);
        if (owner != null) golem.setOwner(owner);
        level.addFreshEntity(golem);
        return golem;
    }

    private void verdantPurge() {
        var player = login("ATPurge");
        var target = golemAt(base.north(2));
        var servant = servant(base.north(3), player);
        servant.doHurtTarget(target);
        float plain = target.getMaxHealth() - target.getHealth();
        check(!servant.hasEffect(MobEffects.REGENERATION), "Verdant Purge went off with no flux on the target");
        servant.removeAllEffects();
        advance(30);
        ElementAuras.clear(target);
        book(player, target.getBoundingBox().getCenter(), MethodTouch.INSTANCE, EffectFluxLance.INSTANCE);
        advance(20);
        target.setHealth(target.getMaxHealth());
        servant.doHurtTarget(target);
        float purge = target.getMaxHealth() - target.getHealth();
        ArsThaumaturgia.LOGGER.info("SELFTEST Verdant Purge: golem blow {} plain, {} on a flux aura", plain, purge);
        check(servant.hasEffect(MobEffects.REGENERATION) && purge > plain, "a Flourishing golem did not set off Verdant Purge: " + plain + " and " + purge);
    }

    private <T extends Mob> T mob(EntityType<T> type, BlockPos pos) {
        T mob = type.create(level);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.setPos(Vec3.atBottomCenterOf(pos));
        // Thaumaturge turns about one hostile mob in a hundred into a champion as it joins, and an armoured one takes
        // only 0.76 of every hit. A mob the tests measure on is always a plain one.
        ChampionHelper.markRolled(mob);
        level.addFreshEntity(mob);
        return mob;
    }

    private void infuseAspect() {
        var player = login("ATInfuse");
        BlockPos at = base.north(2).above();
        var amplify = AugmentAmplify.INSTANCE;
        level.setBlockAndUpdate(at, Blocks.DIRT.defaultBlockState());
        book(player, Vec3.atCenterOf(at), MethodTouch.INSTANCE, EffectInfuseAspect.INSTANCE, amplify, amplify, amplify, amplify);
        advance(1);
        var resistance = player.getEffect(MobEffects.DAMAGE_RESISTANCE);
        check(resistance != null && resistance.getAmplifier() <= 1, "Infuse Aspect on dirt gave " + resistance);

        level.setBlockAndUpdate(at, Blocks.REDSTONE_BLOCK.defaultBlockState());
        book(player, Vec3.atCenterOf(at), MethodTouch.INSTANCE, EffectInfuseAspect.INSTANCE, amplify, amplify, amplify, amplify);
        advance(1);
        for (var effect : player.getActiveEffects()) check(effect.getAmplifier() <= 1, "Infuse Aspect with four Amplify gave " + effect);

        level.setBlockAndUpdate(at, Blocks.OAK_LOG.defaultBlockState());
        player.getFoodData().setFoodLevel(2);
        book(player, Vec3.atCenterOf(at), MethodTouch.INSTANCE, EffectInfuseAspect.INSTANCE, amplify, amplify);
        advance(30);
        int food = player.getFoodData().getFoodLevel();
        check(food == 5, "Infuse Aspect on a log raised food from 2 to " + food);
        level.removeBlock(at, false);

        var zombie = mob(EntityType.ZOMBIE, base.north(2));
        book(player, zombie.getBoundingBox().getCenter(), MethodTouch.INSTANCE, EffectInfuseAspect.INSTANCE);
        check(zombie.hasEffect(MobEffects.WEAKNESS), "Infuse Aspect did nothing to a zombie: " + zombie.getActiveEffects());
        zombie.discard();
        var villager = mob(EntityType.VILLAGER, base.north(2));
        book(player, villager.getBoundingBox().getCenter(), MethodTouch.INSTANCE, EffectInfuseAspect.INSTANCE);
        check(villager.hasEffect(MobEffects.REGENERATION), "Infuse Aspect did nothing to a villager: " + villager.getActiveEffects());
        villager.discard();
        // Any target gets its own aspect's effect, hostile ones too
        var spider = mob(EntityType.SPIDER, base.north(2));
        book(player, spider.getBoundingBox().getCenter(), MethodTouch.INSTANCE, EffectInfuseAspect.INSTANCE);
        check(!spider.getActiveEffects().isEmpty(), "Infuse Aspect did nothing to a spider");
        spider.discard();
    }

    private void sealCommand() {
        var player = login("ATSeal");
        var other = login("ATOther");
        stand(other, base.south(3));
        var mine = servant(base.north(4).east(2), player);
        var theirs = servant(base.north(4).west(2), other);
        var foe = golemAt(base.north(2));
        book(player, foe.getBoundingBox().getCenter(), MethodTouch.INSTANCE, EffectSealCommand.INSTANCE);
        check(mine.getTarget() == foe, "Seal Command did not send the caster's golem");
        check(theirs.getTarget() == null, "Seal Command sent another player's golem");
        foe.discard();
        for (int i = 0; i < 2; i++) {
            mine.setTarget(null);
            var friend = i == 0 ? mob(EntityType.VILLAGER, base.north(2)) : mob(EntityType.WOLF, base.north(2));
            if (friend instanceof Wolf wolf) wolf.tame(player);
            book(player, friend.getBoundingBox().getCenter(), MethodTouch.INSTANCE, EffectSealCommand.INSTANCE);
            check(mine.getTarget() == null, "Seal Command sent a golem at " + friend.getName().getString());
            friend.discard();
        }
    }

    private void fluxLance() {
        var player = login("ATLance");
        var golem = golemAt(base.north(2));
        AuraHelper.drainFlux(level, golem.blockPosition(), 100000, false);
        AuraHelper.addFlux(level, golem.blockPosition(), 10);
        int[] asked = {0};
        Consumer<SpellDamageEvent.Pre> veto = event -> {
            asked[0]++;
            event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(SpellDamageEvent.Pre.class, veto);
        float flux = AuraHelper.getFlux(level, golem.blockPosition());
        book(player, golem.getBoundingBox().getCenter(), MethodTouch.INSTANCE, EffectFluxLance.INSTANCE);
        NeoForge.EVENT_BUS.unregister(veto);
        check(asked[0] == 1 && golem.getHealth() == golem.getMaxHealth(), "Flux Lance passed by the Ars damage event");
        check(AuraHelper.getFlux(level, golem.blockPosition()) >= flux - 0.01F, "a Flux Lance that did no damage used up flux");
        book(player, golem.getBoundingBox().getCenter(), MethodTouch.INSTANCE, EffectFluxLance.INSTANCE);
        float lost = golem.getMaxHealth() - golem.getHealth();
        ArsThaumaturgia.LOGGER.info("SELFTEST Flux Lance: {} damage, flux {} to {}", lost, flux, AuraHelper.getFlux(level, golem.blockPosition()));
        check(lost > 5 && AuraHelper.getFlux(level, golem.blockPosition()) < flux - 1, "Flux Lance did " + lost + " damage");
    }

    // --- a caster who leaves ---

    private void casterLeaves(String wrapper, Map<String, Integer> settings, String part) {
        var player = login("ATLeaver");
        level.setBlockAndUpdate(base.north(2).above(), Blocks.STONE.defaultBlockState());
        var focus = harmFocus();
        SpellNode inner = part.equals("ars") ? Spells.spellOf(focus).root().children().getFirst()
                : node("ars_thaumaturgia:prism_ray", Map.of(), bloom());
        Spells.setSpell(focus, new com.leclowndu93150.thaumaturge.api.spell.Spell(CastStyle.INSTANT,
                SpellNode.of(com.leclowndu93150.thaumaturge.api.spell.Spell.ORIGIN)
                        .then(node(wrapper, settings, inner))));
        var wand = wand(focus);
        int before = stored(wand);
        use(player, wand);
        check(stored(player.getMainHandItem()) < before, wrapper + " / " + part + " was not cast: "
                + FocusItems.summary(focus, level.registryAccess(), player).orElseThrow().problems());
        advance(1);
        logout(player);
        advance(80);
    }
}
