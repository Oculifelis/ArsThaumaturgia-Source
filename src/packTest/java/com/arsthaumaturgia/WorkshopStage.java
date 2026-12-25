package com.arsthaumaturgia;

import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.content.aura.AuraData;
import com.leclowndu93150.thaumaturge.content.aura.AuraManager;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * A stone platform in the sky with players who have really joined. Blocks are ticked by the server's own tick,
 * and players use, break and throw things the way the game does it.
 */
abstract class WorkshopStage {
    interface Scene {
        void play() throws Exception;
    }

    private static final int FLOOR_Y = 260;

    protected final MinecraftServer server;
    protected final ServerLevel level;
    private final List<String> failures;
    private final Field nextTick;
    protected final Map<ServerPlayer, EmbeddedChannel> online = new LinkedHashMap<>();
    /** The middle of the platform, one block above its stone. */
    protected BlockPos at;
    protected ServerPlayer player;
    private String scene = "";

    protected WorkshopStage(MinecraftServer server, List<String> failures) throws Exception {
        this.server = server;
        this.level = server.overworld();
        this.failures = failures;
        nextTick = MinecraftServer.class.getDeclaredField("nextTickTimeNanos");
        nextTick.setAccessible(true);
        at = new ChunkPos(level.getSharedSpawnPos()).getMiddleBlockPosition(FLOOR_Y);
    }

    protected abstract void scenes() throws Exception;

    final void all() {
        GameRules rules = level.getGameRules();
        boolean mobs = rules.getBoolean(GameRules.RULE_DOMOBSPAWNING);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        rules.getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(true, server);
        ChunkPos mid = new ChunkPos(at);
        long start = Util.getMillis();
        try {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(mid.x + x, mid.z + z, true);
            player = join("ATWorkshop");
            if (!until(600, () -> level.isPositionEntityTicking(at) && level.isPositionEntityTicking(at.offset(32, 0, 32)))) {
                failures.add(getClass().getSimpleName() + ": the platform's chunks never loaded");
            }
            scenes();
        } catch (Throwable t) {
            ArsThaumaturgia.LOGGER.error("SELFTEST {} threw", getClass().getSimpleName(), t);
            failures.add(getClass().getSimpleName() + ": " + t);
        } finally {
            for (ServerPlayer p : List.copyOf(online.keySet())) leave(p);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(mid.x + x, mid.z + z, false);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(mobs, server);
            ArsThaumaturgia.LOGGER.info("SELFTEST {} took {} ms", getClass().getSimpleName(), Util.getMillis() - start);
        }
    }

    // --- scenes ---

    protected void scene(String name, Scene play) {
        scene = name;
        int before = failures.size();
        long start = Util.getMillis();
        try {
            clear();
            for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) {
                level.setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            player.getInventory().clearContent();
            player.setHealth(player.getMaxHealth());
            stand(player, at.offset(0, 0, 6));
            play.play();
        } catch (Throwable t) {
            ArsThaumaturgia.LOGGER.error("SELFTEST {} threw", name, t);
            failures.add(name + ": " + t);
        }
        for (ServerPlayer p : List.copyOf(online.keySet())) if (p != player) leave(p);
        clear();
        ArsThaumaturgia.LOGGER.info("SELFTEST scene '{}' {} in {} ms", name, failures.size() == before ? "passed" : "FAILED", Util.getMillis() - start);
    }

    private void clear() {
        // An eight-candle brazier searches the whole 14-block cube. Clear earlier test jars above and below it too.
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-16, -14, -16), at.offset(16, 14, 16))) {
            if (level.getBlockState(pos).isAir()) continue;
            level.removeBlockEntity(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (Entity e : level.getEntities((Entity) null, new AABB(at).inflate(40, 30, 40), e -> !(e instanceof Player))) e.discard();
    }

    protected boolean check(boolean ok, String message) {
        if (!ok) failures.add(scene + ": " + message);
        return ok;
    }

    protected static void log(String text, Object... args) {
        ArsThaumaturgia.LOGGER.info("SELFTEST " + text, args);
    }

    // --- time ---

    private void touch() {
        try {
            nextTick.setLong(server, Util.getNanos());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Runs whole server ticks until {@code done}, at most {@code max} of them. */
    protected boolean until(int max, BooleanSupplier done) {
        for (int i = 0; i < max; i++) {
            if (done.getAsBoolean()) return true;
            touch();
            server.tickServer(() -> true);
            for (ServerPlayer p : List.copyOf(online.keySet())) p.doTick();
            while (level.getChunkSource().pollTask()) touch();
        }
        return done.getAsBoolean();
    }

    protected void tick(int ticks) {
        until(ticks, () -> false);
    }

    // --- players ---

    protected ServerPlayer join(String name) {
        ClientInformation info = ClientInformation.createDefault();
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        ServerPlayer p = new ServerPlayer(server, level, profile, info);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, p, new CommonListenerCookie(profile, 0, info, false));
        p.setGameMode(GameType.SURVIVAL);
        p.setNoGravity(true);
        level.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).keySet().forEach(id -> ResearchManager.complete(p, id));
        online.put(p, channel);
        stand(p, at.offset(0, 0, 6));
        return p;
    }

    private void leave(ServerPlayer p) {
        online.remove(p);
        server.getPlayerList().remove(p);
    }

    protected void stand(ServerPlayer p, BlockPos pos) {
        p.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }

    /** Right-clicks the top of a block with {@code stack} in hand; whatever is left stays in hand. */
    protected InteractionResult use(BlockPos pos, ItemStack stack) {
        return use(pos, stack, Direction.UP);
    }

    protected InteractionResult use(BlockPos pos, ItemStack stack, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 where = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5));
        return player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(where, face, pos, false));
    }

    /** Mines a block as a player does. */
    protected void mine(BlockPos pos, ItemStack tool) {
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        check(player.gameMode.destroyBlock(pos), "the player could not break the block at " + pos);
    }

    // --- things ---

    protected static Thing id(String id) {
        return new Thing(ResourceLocation.parse(id));
    }

    /** One id, as a block or as an item; a wrong id throws instead of giving air. */
    protected record Thing(ResourceLocation id) {
        Block block() {
            return BuiltInRegistries.BLOCK.getOptional(id).orElseThrow(() -> new IllegalStateException("no block " + id));
        }

        ItemStack stack() {
            return stack(1);
        }

        ItemStack stack(int count) {
            return new ItemStack(BuiltInRegistries.ITEM.getOptional(id).orElseThrow(() -> new IllegalStateException("no item " + id)), count);
        }
    }

    protected void put(BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state);
    }

    protected void put(BlockPos pos, Block block) {
        put(pos, block.defaultBlockState());
    }

    @SuppressWarnings("unchecked")
    protected <T extends BlockEntity> T be(BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) throw new IllegalStateException("no block entity at " + pos + ", there is " + level.getBlockState(pos));
        return (T) be;
    }

    /** Saves a block entity, throws it away and loads it again from the save, as an unloaded chunk does. */
    protected <T extends BlockEntity> T reload(BlockPos pos) {
        BlockEntity old = be(pos);
        CompoundTag saved = old.saveWithFullMetadata(level.registryAccess());
        BlockState state = level.getBlockState(pos);
        level.removeBlockEntity(pos);
        BlockEntity loaded = BlockEntity.loadStatic(pos, state, saved, level.registryAccess());
        if (loaded == null) throw new IllegalStateException("the save of " + state + " does not load");
        level.setBlockEntity(loaded);
        return be(pos);
    }

    protected ItemEntity drop(ItemStack stack, Vec3 where) {
        ItemEntity entity = new ItemEntity(level, where.x, where.y, where.z, stack, 0, 0, 0);
        level.addFreshEntity(entity);
        return entity;
    }

    protected List<ItemStack> dropsNear(BlockPos pos, double r) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(r)).stream().map(ItemEntity::getItem).toList();
    }

    protected SourceJarTile sourceJar(BlockPos pos, int source) {
        put(pos, BlockRegistry.SOURCE_JAR.get());
        SourceJarTile jar = be(pos);
        jar.setSource(source);
        return jar;
    }

    protected Holder<IAspect> aspect(String path) {
        return level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY)
                .getHolderOrThrow(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", path)));
    }

    /** A Warded Jar with essentia in it. */
    protected IAspectContainer essentiaJar(BlockPos pos, String aspect, int amount) {
        put(pos, TTBlocks.JAR_NORMAL.get());
        IAspectContainer jar = essentia(pos);
        if (amount > 0) jar.fill(aspect(aspect), amount);
        return jar;
    }

    protected IAspectContainer essentia(BlockPos pos) {
        return (IAspectContainer) be(pos);
    }

    protected AuraData aura(int dx, int dz) {
        ChunkPos mid = new ChunkPos(at);
        return AuraManager.chunkAt(level, new ChunkPos(mid.x + dx, mid.z + dz));
    }

    /** Sets the aura of every loaded chunk near the platform. */
    protected void setAura(float vis, float flux) {
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            AuraData data = aura(x, z);
            if (data == null) continue;
            data.setVis(vis);
            data.setFlux(flux);
        }
    }

    /** The chunks near the platform whose flux is not {@code wanted}. */
    protected String fluxOff(float wanted) {
        var off = new java.util.TreeMap<String, Float>();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            var data = aura(x, z);
            if (data != null && Math.abs(data.getFlux() - wanted) > 2) off.put(x + "," + z, data.getFlux());
        }
        return off + ", taint origin " + com.leclowndu93150.thaumaturge.content.taint.spread.TaintOrigins.claimingOrigin(level, at);
    }

    /** Every chunk the scene filled. Flux drifts between chunks, so only the whole field shows what the ritual took. */
    protected float fluxInField() {
        float sum = 0;
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            var data = aura(x, z);
            if (data != null) sum += data.getFlux();
        }
        return sum;
    }

    /** Room for the Flux, so Thaumaturge's own random Flux events (in full chunks and in nearly empty ones) stay out of the count. */
    protected void roomyAura(Runnable scene) {
        var bases = new java.util.IdentityHashMap<com.leclowndu93150.thaumaturge.content.aura.AuraData, Short>();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            var data = aura(x, z);
            if (data != null) bases.put(data, data.getBase());
        }
        bases.keySet().forEach(data -> data.setBase((short) 120));
        // A Flux Rift that opened during an earlier scene feeds on the flux this scene measures.
        for (var rift : level.getEntitiesOfClass(com.leclowndu93150.thaumaturge.content.entity.EntityFluxRift.class, new AABB(at).inflate(130, 300, 130))) {
            log("{}: removed a Flux Rift at {}", this.scene, rift.blockPosition());
            rift.discard();
        }
        try {
            scene.run();
        } finally {
            bases.forEach((data, base) -> data.setBase(base));
        }
    }
}
