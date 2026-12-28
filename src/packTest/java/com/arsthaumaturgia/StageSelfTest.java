package com.arsthaumaturgia;

import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.capability.ManaCap;
import com.hollingsworth.arsnouveau.common.network.PacketCastSpell;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.entity.champion.ChampionHelper;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.Util;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** A stone floor in the air, logged-in players and a running server, shared by the gear and creature tests. */
abstract class StageSelfTest {
    interface Scene { void play() throws Exception; }

    static final int HALF = 14;

    final MinecraftServer server;
    final ServerLevel level;
    final List<String> failures;
    final List<ServerPlayer> online = new ArrayList<>();
    final BlockPos base;
    private final String group;
    private final Field nextTick;
    private String scene = "";
    private String mark = "";

    StageSelfTest(ServerLevel level, List<String> failures, String group) throws ReflectiveOperationException {
        this.server = level.getServer();
        this.level = level;
        this.failures = failures;
        this.group = group;
        this.nextTick = MinecraftServer.class.getDeclaredField("nextTickTimeNanos");
        this.nextTick.setAccessible(true);
        var spawn = level.getChunkAt(level.getSharedSpawnPos()).getPos();
        this.base = spawn.getMiddleBlockPosition(230);
    }

    abstract void scenes() throws Exception;

    final void play() {
        var spawning = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        boolean spawned = spawning.get();
        spawning.set(false, server);
        // Other tests leave their players standing, and a boss fight goes on while anyone is near.
        for (ServerPlayer left : List.copyOf(server.getPlayerList().getPlayers())) server.getPlayerList().remove(left);
        try {
            force(true);
            // Entity ticking alone does not guarantee that the block entities under test can run.
            if (!until(400, () -> level.shouldTickBlocksAt(base) && level.isPositionEntityTicking(base)
                    && level.shouldTickBlocksAt(base.offset(-HALF, 0, -HALF))
                    && level.shouldTickBlocksAt(base.offset(HALF, 0, HALF)))) {
                throw new IllegalStateException("stage chunks never began ticking at " + base);
            }
            scenes();
        } catch (Throwable t) {
            ArsThaumaturgia.LOGGER.error("SELFTEST {} could not run", group, t);
            failures.add(group + " could not run: " + t);
        }
        force(false);
        spawning.set(spawned, server);
    }

    private void force(boolean on) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, on);
    }

    void scene(String name, Scene play) {
        scene = name;
        int before = failures.size();
        long start = Util.getMillis();
        try {
            clear();
            play.play();
        } catch (Throwable t) {
            failures.add(mark + group + ", " + name + ": " + t + (t.getCause() == null ? "" : " / " + t.getCause()));
            ArsThaumaturgia.LOGGER.error("SELFTEST {} scene {} threw", group, name, t);
        }
        ArsThaumaturgia.LOGGER.info("SELFTEST {} {}: {}{} in {} ms", group, name, mark, failures.size() == before ? "ok" : "FAILED", Util.getMillis() - start);
        for (ServerPlayer player : List.copyOf(online)) logout(player);
    }

    /** A scene that fails until the named fix is in. It still counts as a failure, and says so. */
    void waits(String fix, String name, Scene play) {
        mark = "[waits for: " + fix + "] ";
        try {
            scene(name, play);
        } finally {
            mark = "";
        }
    }

    boolean check(boolean ok, String message) {
        if (!ok) failures.add(mark + group + ", " + scene + ": " + message);
        return ok;
    }

    void saw(String text, Object... args) {
        ArsThaumaturgia.LOGGER.info("SELFTEST " + group + " saw, " + scene + ": " + text, args);
    }

    static boolean near(double seen, double wanted, double off) {
        return Math.abs(seen - wanted) <= off;
    }

    // --- stage ---

    void clear() {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-HALF, -2, -HALF), base.offset(HALF, 9, HALF))) {
            level.setBlock(pos, (pos.getY() < base.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (Entity e : level.getEntities((Entity) null, new AABB(base).inflate(40), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    void advance(int ticks) {
        until(ticks, () -> false);
    }

    boolean until(int max, BooleanSupplier done) {
        for (int i = 0; i < max; i++) {
            if (done.getAsBoolean()) return true;
            tick();
        }
        return done.getAsBoolean();
    }

    void tick() {
        touch();
        server.tickServer(() -> true);
        for (ServerPlayer player : List.copyOf(online)) {
            // As the player's connection does it: the player ticks, then stands where the client last said.
            Vec3 at = player.position();
            player.doTick();
            player.absMoveTo(at.x, at.y, at.z, player.getYRot(), player.getXRot());
        }
        while (level.getChunkSource().pollTask()) touch();
    }

    private void touch() {
        try {
            nextTick.setLong(server, Util.getNanos());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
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
        online.add(player);
        try {
            // The client has loaded and agreed where it stands, so its moves count.
            Field waiting = ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");
            waiting.setAccessible(true);
            waiting.set(player.connection, null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        stand(player, base);
        level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).keySet().forEach(id -> ResearchManager.complete(player, id));
        advance(80);
        player.getInventory().clearContent();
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

    static void look(ServerPlayer player, Vec3 at) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, at);
    }

    void put(BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state);
    }

    <T extends Mob> T mob(EntityType<T> type, BlockPos pos, boolean still) {
        T mob = type.create(level);
        mob.setNoAi(still);
        mob.setPersistenceRequired();
        mob.setPos(Vec3.atBottomCenterOf(pos));
        // Thaumaturge turns about one hostile mob in a hundred into a champion as it joins, and an armoured one takes
        // only 0.76 of every hit. A mob the tests measure on is always a plain one.
        ChampionHelper.markRolled(mob);
        level.addFreshEntity(mob);
        return mob;
    }

    /** Runs one hit on a creature with a Flux mark and names every reaction it set off. */
    List<String> reactions(LivingEntity target, Runnable hit) {
        var flux = com.fundamentum.element.ElementRef.parse("#ars_thaumaturgia:element/flux");
        com.fundamentum.element.ElementAuras.apply(target, flux,
                new com.fundamentum.element.ElementAuras.AuraDef(java.util.Optional.of(flux), 1, 140, 0, 3, 0), null);
        List<String> seen = new ArrayList<>();
        java.util.function.Consumer<com.fundamentum.element.ElementEvents.Reacted> listen = e -> {
            if (e.getTarget() == target) seen.add(e.getId().toString());
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.fundamentum.element.ElementEvents.Reacted.class, listen);
        try {
            hit.run();
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listen);
        }
        saw("reactions {}", seen);
        return seen;
    }

    static float lost(LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    ItemEntity drop(ItemStack stack, Vec3 pos) {
        ItemEntity item = new ItemEntity(level, pos.x, pos.y + 0.2, pos.z, stack, 0, 0, 0);
        level.addFreshEntity(item);
        return item;
    }

    int lying(Predicate<ItemStack> want) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(24, 8, 24), e -> e.isAlive() && want.test(e.getItem()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    static int held(ServerPlayer player, Predicate<ItemStack> want) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && want.test(s)) n += s.getCount();
        }
        return n;
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("no item " + id));
    }

    // --- what a player does ---

    static void use(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItem(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    void useOn(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    static void click(ServerPlayer player, Entity target, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(target, InteractionHand.MAIN_HAND);
    }

    /** Walks, falls or rises to {@code to} with the packet a client sends, then lets one tick pass. */
    void step(ServerPlayer player, Vec3 to, boolean ground) {
        player.connection.resetPosition();
        player.setDeltaMovement(to.subtract(player.position()));
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(to.x, to.y, to.z, ground));
        tick();
    }

    /** Falls onto {@code floor} from {@code height} blocks up, sneaking for the lower part when {@code dive}. */
    void fall(ServerPlayer player, BlockPos floor, double height, boolean dive) {
        Vec3 land = Vec3.atBottomCenterOf(floor);
        double y = height, speed = 0;
        for (int i = 0; i < 8; i++) step(player, land.add(0, height + (i % 2 == 0 ? 0.01 : 0), 0), false);
        if (dive) player.setShiftKeyDown(true);
        while (y > 0) {
            speed = Math.min(speed + 0.08, 1.5);
            y = Math.max(0, y - speed);
            step(player, land.add(0, y, 0), y == 0);
        }
        advance(3);
        player.setShiftKeyDown(false);
    }

    /** Puts armour on with a right click and lets the player tick into it. */
    void wear(ServerPlayer player, ItemStack stack) {
        EquipmentSlot slot = player.getEquipmentSlotForItem(stack);
        use(player, stack);
        if (player.getItemBySlot(slot).isEmpty()) throw new IllegalStateException(stack + " did not go on with a right click");
        advance(2);
    }

    void takeOff(ServerPlayer player, EquipmentSlot slot) {
        player.setItemSlot(slot, ItemStack.EMPTY);
        advance(2);
    }

    /** Casts a spell book the way a client does and returns the mana it really took. */
    static double book(ServerPlayer player, Vec3 aim, AbstractSpellPart... parts) {
        var book = new ItemStack(item("ars_nouveau:archmage_spell_book"));
        book.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(parts)));
        look(player, aim);
        use(player, book);
        double before = mana(player).getCurrentMana();
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        buf.writeInt(0);
        buf.writeFloat(player.getXRot());
        buf.writeFloat(player.getYRot());
        buf.writeEnum(InteractionHand.MAIN_HAND);
        buf.writeBoolean(false);
        new PacketCastSpell(buf).onServerReceived(player.server, player);
        return before - mana(player).getCurrentMana();
    }

    // --- mana, vis and Source ---

    static ManaCap mana(ServerPlayer player) {
        return CapabilityRegistry.getMana(player);
    }

    /** A big mana pool that stays, as a high tier book with many glyphs gives. */
    void bigMana(ServerPlayer player) {
        mana(player).setBookTier(3);
        mana(player).setGlyphBonus(60);
        advance(65);
        mana(player).setMana(mana(player).getMaxMana());
    }

    static ItemStack wand(Holder<WandRod> rod, Holder<WandCap> cap) {
        var wand = new ItemStack(TTItems.WAND.get());
        wand.set(TTDataComponents.WAND_PARTS.get(), new WandParts(cap.value(), rod.value(), false));
        return wand;
    }

    static int stored(ItemStack wand) {
        return WandVisHelper.getAllVis(wand).centivis().values().stream().mapToInt(Integer::intValue).sum();
    }

    void aura(BlockPos pos, float vis) {
        AuraHelper.drainVis(level, pos, 10000, false);
        if (vis > 0) AuraHelper.addVis(level, pos, vis);
    }

    /**
     * Plays with the aura's own refill and its flow between chunks undone at {@code pos}, so that only what is drawn there counts.
     * Every second a chunk gets back its own share and up to 1 Vis from each fuller neighbour.
     */
    static void stillAura(ServerLevel level, BlockPos pos, Scene play) throws Exception {
        float[] held = {0};
        Consumer<LevelTickEvent.Post> before = event -> {
            if (event.getLevel() == level) held[0] = AuraHelper.getVis(level, pos);
        };
        Consumer<LevelTickEvent.Post> after = event -> {
            if (event.getLevel() != level) return;
            float gained = AuraHelper.getVis(level, pos) - held[0];
            if (gained > 0) AuraHelper.drainVis(level, pos, gained, false);
            else if (gained < 0) AuraHelper.addVis(level, pos, -gained);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LevelTickEvent.Post.class, before);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LevelTickEvent.Post.class, after);
        try {
            play.play();
        } finally {
            NeoForge.EVENT_BUS.unregister(before);
            NeoForge.EVENT_BUS.unregister(after);
        }
    }

    float vis(BlockPos pos) {
        return AuraHelper.getVis(level, pos);
    }

    ISourceCap sourceJar(BlockPos pos, int source) {
        put(pos, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        ISourceCap cap = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
        if (source > 0) cap.receiveSource(source, false);
        return cap;
    }

    Holder<IAspect> aspect(String name) {
        return level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY)
                .getHolderOrThrow(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", name)));
    }

    static List<ResourceKey<IAspect>> primals() {
        return TTAspects.PRIMALS;
    }
}
