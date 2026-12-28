package com.arsthaumaturgia.summon.rings;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.infusion.InfusionSource;
import com.hollingsworth.arsnouveau.api.source.ISpecialSourceProvider;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import com.leclowndu93150.thaumaturge.api.aspect.AspectCapabilities;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectSource;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Remembers the last infusion of the matrix below. Once that infusion finishes, the rings put the finished item into a nearby
 * chest, take the same items from there, set them out on the same pedestals and start it again. Nothing is taken until
 * everything for the next round is there.
 */
public final class InfusionRingsTile extends BlockEntity {
    /** Blocks the rings may take from and put into. */
    public static final TagKey<Block> CHESTS = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("infusion_rings_chests"));

    private static final String MESSAGE = "message.ars_thaumaturgia.infusion_rings.";
    /** Ticks between two items, and between two looks when something is missing. */
    private static final int STEP = 8, REST = 40;
    /** How long a claim's answer about a chest counts. */
    private static final int ASK_AGAIN = 100;
    /** The matrix draws essentia from this far. */
    private static final int ESSENTIA_RANGE = 12;
    /** A new round starts from here up. An idle matrix always climbs back to 25. */
    private static final float CALM = 12.5F;
    private static final BlockPos CENTER = new BlockPos(0, -2, 0);

    /** An item and the pedestal it belongs on, counted from the matrix. */
    private record Placed(BlockPos offset, ItemStack stack) {
        static final Codec<Placed> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("offset").forGetter(Placed::offset),
                ItemStack.CODEC.fieldOf("item").forGetter(Placed::stack)).apply(i, Placed::new));

        boolean center() {
            return offset.equals(CENTER);
        }
    }

    /** The catalyst comes first in {@code items}. */
    private record Memory(List<Placed> items, UUID player, AspectList essentia, int source) {
        static final Codec<Memory> CODEC = RecordCodecBuilder.create(i -> i.group(
                Placed.CODEC.listOf().fieldOf("items").forGetter(Memory::items),
                UUIDUtil.CODEC.fieldOf("player").forGetter(Memory::player),
                AspectList.CODEC.fieldOf("essentia").forGetter(Memory::essentia),
                Codec.INT.fieldOf("source").forGetter(Memory::source)).apply(i, Memory::new));
    }

    private record Slot(IItemHandler chest, int index) {}

    /** A chest in range. {@code other} is the second half of a double chest. */
    private record Chest(IItemHandler items, BlockPos pos, @Nullable BlockPos other) {}

    private record Answer(boolean may, long until) {}

    private @Nullable Memory memory;
    /** True once the remembered infusion has finished, false while it runs and after it fails. */
    private boolean ready;
    /** What the finished infusion left on its pedestals. */
    private final List<Placed> left = new ArrayList<>();
    private List<ItemStack> shown = List.of();
    private long next;
    private @Nullable Component waiting;
    /** What the claims said about each chest, kept for a while so that a chest is not clicked over and over. */
    private final Map<BlockPos, Answer> answers = new HashMap<>();

    public InfusionRingsTile(BlockPos pos, BlockState state) {
        super(FloatingRingsContent.INFUSION_RINGS_TILE.get(), pos, state);
    }

    // --- told by the matrix ---

    private static @Nullable InfusionRingsTile over(ServerLevel level, BlockPos matrix) {
        return level.getBlockEntity(matrix.above()) instanceof InfusionRingsTile rings ? rings : null;
    }

    /** An infusion has just started, with all its items still on the pedestals. */
    public static void started(ServerLevel level, BlockPos matrix, Player player, AspectList essentia, int source) {
        InfusionRingsTile rings = over(level, matrix);
        if (rings == null) return;
        List<Placed> items = new ArrayList<>();
        items.add(new Placed(CENTER, item(level, matrix.offset(CENTER)).copyWithCount(1)));
        for (BlockPos pos : MatrixEnvironment.survey(level, matrix).pedestals()) {
            ItemStack stack = item(level, pos);
            if (!stack.isEmpty()) items.add(new Placed(pos.subtract(matrix), stack.copyWithCount(1)));
        }
        rings.memory = new Memory(List.copyOf(items), player.getUUID(), essentia, source);
        rings.ready = false;
        rings.left.clear();
        rings.answers.clear();
        rings.changed();
    }

    public static void finished(ServerLevel level, BlockPos matrix) {
        InfusionRingsTile rings = over(level, matrix);
        if (rings == null || rings.memory == null) return;
        rings.ready = true;
        rings.left.clear();
        for (Placed placed : rings.memory.items()) {
            ItemStack stack = item(level, matrix.offset(placed.offset()));
            if (!stack.isEmpty()) rings.left.add(new Placed(placed.offset(), stack.copy()));
        }
        rings.waiting = null;
        rings.next = level.getGameTime() + REST;
        rings.changed();
    }

    public static void failed(ServerLevel level, BlockPos matrix) {
        InfusionRingsTile rings = over(level, matrix);
        if (rings == null) return;
        rings.ready = false;
        rings.changed();
    }

    // --- the next round ---

    static void tick(Level level, BlockPos pos, BlockState state, InfusionRingsTile rings) {
        if (!rings.ready || rings.memory == null || level.getGameTime() < rings.next) return;
        rings.next = level.getGameTime() + REST;
        rings.waiting = rings.work((ServerLevel) level, rings.memory);
    }

    /** Does one step, or says what it waits for. */
    private @Nullable Component work(ServerLevel level, Memory memory) {
        BlockPos at = worldPosition.below();
        if (!(level.getBlockEntity(at) instanceof BlockEntityInfusionMatrix matrix) || matrix.isCrafting()) return null;
        if (!matrix.isActive()) return says("asleep");
        if (level.hasNeighborSignal(worldPosition) || level.hasNeighborSignal(at)) return says("redstone");

        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(memory.player());
        if (owner == null) return says("owner");

        for (Placed old : List.copyOf(left)) {
            boolean stays = memory.items().stream().anyMatch(placed -> !placed.center() && placed.offset().equals(old.offset())
                    && ItemStack.isSameItemSameComponents(placed.stack(), old.stack()));
            if (!stays && level.getBlockEntity(at.offset(old.offset())) instanceof BlockEntityPedestal pedestal && ItemStack.matches(pedestal.getItem(), old.stack())) {
                if (!store(level, chests(level, at), pedestal.getItem(), owner)) return says("room");
                pedestal.setItem(ItemStack.EMPTY);
                left.remove(old);
                return step(level, pedestal.getBlockPos());
            }
            left.remove(old);
        }

        List<Placed> missing = new ArrayList<>();
        for (Placed placed : memory.items()) {
            if (!(level.getBlockEntity(at.offset(placed.offset())) instanceof BlockEntityPedestal pedestal)) return says("pedestal");
            ItemStack held = pedestal.getItem();
            if (held.isEmpty()) missing.add(placed);
            else if (!ItemStack.isSameItemSameComponents(held, placed.stack())) return says("busy");
        }
        if (matrix.stability() < CALM) return says("calm");

        List<Chest> chests = chests(level, at);
        Map<Slot, Integer> taken = new HashMap<>();
        Slot first = null;
        for (Placed placed : missing) {
            Slot slot = find(level, chests, placed.stack(), taken, owner);
            if (slot == null) return Component.translatable(MESSAGE + "item", placed.stack().getHoverName());
            if (first == null) first = slot;
            taken.merge(slot, 1, Integer::sum);
        }
        int each = ATConfig.INFUSION_RINGS_SOURCE.get();
        if (source(level, at) < (long) each * missing.size() + (InfusionSource.enabled() ? memory.source() : 0)) return says("source");
        if (!essentia(level, at, memory.essentia())) return says("essentia");
        Set<BlockPos> ours = new HashSet<>();
        memory.items().forEach(placed -> ours.add(at.offset(placed.offset())));
        for (BlockPos pos : MatrixEnvironment.survey(level, at).pedestals()) {
            if (!ours.contains(pos) && !item(level, pos).isEmpty()) return says("busy");
        }

        if (missing.isEmpty()) {
            if (matrix.tryStartCraft(level, owner)) return null;
            ready = false;
            changed();
            return null;
        }
        BlockEntityPedestal pedestal = (BlockEntityPedestal) level.getBlockEntity(at.offset(missing.getFirst().offset()));
        ItemStack stack = first.chest().extractItem(first.index(), 1, false);
        if (stack.isEmpty() || pedestal == null) return null;
        if (!InfusionSource.take(level, at, each)) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(first.chest(), stack, false);
            if (!rest.isEmpty()) Block.popResource(level, worldPosition, rest);
            return says("source");
        }
        pedestal.setItem(stack);
        return step(level, pedestal.getBlockPos());
    }

    private @Nullable Component step(ServerLevel level, BlockPos pedestal) {
        level.playSound(null, pedestal, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6F, 1.2F);
        level.sendParticles(ParticleTypes.WITCH, pedestal.getX() + 0.5, pedestal.getY() + 1.4, pedestal.getZ() + 0.5, 6, 0.15, 0.15, 0.15, 0);
        next = level.getGameTime() + STEP;
        setChanged();
        return null;
    }

    private static ItemStack item(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BlockEntityPedestal pedestal ? pedestal.getItem() : ItemStack.EMPTY;
    }

    // --- what is near ---

    private static List<BlockEntity> near(ServerLevel level, BlockPos at, int range) {
        List<BlockEntity> found = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(at.getX() - range); x <= SectionPos.blockToSectionCoord(at.getX() + range); x++) {
            for (int z = SectionPos.blockToSectionCoord(at.getZ() - range); z <= SectionPos.blockToSectionCoord(at.getZ() + range); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    BlockPos pos = entity.getBlockPos();
                    if (Math.abs(pos.getX() - at.getX()) <= range && Math.abs(pos.getY() - at.getY()) <= range
                            && Math.abs(pos.getZ() - at.getZ()) <= range) found.add(entity);
                }
            }
        }
        return found;
    }

    /** Nearest first. Both halves of a double chest are one chest, and a chest nobody has opened yet stays shut. */
    private static List<Chest> chests(ServerLevel level, BlockPos at) {
        List<BlockEntity> near = near(level, at, ATConfig.INFUSION_RINGS_RANGE.get());
        near.sort(Comparator.comparingDouble((BlockEntity entity) -> entity.getBlockPos().distSqr(at)).thenComparing(BlockEntity::getBlockPos));
        Set<BlockPos> used = new HashSet<>();
        List<Chest> chests = new ArrayList<>();
        for (BlockEntity entity : near) {
            BlockState state = entity.getBlockState();
            if (!state.is(CHESTS) || unopened(entity)) continue;
            BlockPos pos = entity.getBlockPos(), other = null;
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                other = pos.relative(ChestBlock.getConnectedDirection(state));
                if (used.contains(other) || unopened(level.getBlockEntity(other))) continue;
            }
            IItemHandler chest = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, state, entity, null);
            if (chest == null) continue;
            used.add(pos);
            chests.add(new Chest(chest, pos, other));
        }
        return chests;
    }

    private boolean mayOpen(ServerLevel level, Chest chest, ServerPlayer owner) {
        return remembered(level, chest.pos(), owner) && (chest.other() == null || remembered(level, chest.other(), owner));
    }

    private boolean remembered(ServerLevel level, BlockPos pos, ServerPlayer owner) {
        long now = level.getGameTime();
        answers.values().removeIf(answer -> answer.until() <= now);
        Answer known = answers.get(pos);
        if (known == null) answers.put(pos, known = new Answer(mayOpen(level, pos, owner), now + ASK_AGAIN));
        return known.may();
    }

    /** Asks claims and spawn protection as an empty-handed stand-in for the player, so nothing the player holds is used. */
    private static boolean mayOpen(ServerLevel level, BlockPos pos, ServerPlayer owner) {
        if (!level.mayInteract(owner, pos)) return false;
        FakePlayer hand = FakePlayerFactory.get(level, owner.getGameProfile());
        hand.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        hand.setPos(Vec3.atBottomCenterOf(pos.above()));
        var click = CommonHooks.onRightClickBlock(hand, InteractionHand.MAIN_HAND, pos, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return !click.isCanceled() && click.getUseBlock() != TriState.FALSE;
    }

    private static boolean unopened(@Nullable BlockEntity entity) {
        return entity instanceof RandomizableContainer chest && chest.getLootTable() != null;
    }

    /** Asks about a chest only once it has what is wanted. */
    private @Nullable Slot find(ServerLevel level, List<Chest> chests, ItemStack wanted, Map<Slot, Integer> taken, ServerPlayer owner) {
        for (Chest near : chests) {
            IItemHandler chest = near.items();
            for (int i = 0; i < chest.getSlots(); i++) {
                ItemStack stack = chest.getStackInSlot(i);
                if (!ItemStack.isSameItemSameComponents(stack, wanted)) continue;
                Slot slot = new Slot(chest, i);
                if (stack.getCount() <= taken.getOrDefault(slot, 0) || chest.extractItem(i, 1, true).isEmpty()) continue;
                if (!mayOpen(level, near, owner)) break;
                return slot;
            }
        }
        return null;
    }

    private boolean store(ServerLevel level, List<Chest> chests, ItemStack stack, ServerPlayer owner) {
        for (Chest near : chests) {
            IItemHandler chest = near.items();
            if (!ItemHandlerHelper.insertItemStacked(chest, stack.copy(), true).isEmpty() || !mayOpen(level, near, owner)) continue;
            ItemHandlerHelper.insertItemStacked(chest, stack.copy(), false);
            return true;
        }
        return false;
    }

    private static long source(ServerLevel level, BlockPos at) {
        long sum = 0;
        for (ISpecialSourceProvider jar : SourceUtil.canTakeSource(at, level, ATConfig.INFUSION_SOURCE_RANGE.get())) sum += jar.getSource().getSource();
        return sum;
    }

    private static boolean essentia(ServerLevel level, BlockPos at, AspectList needed) {
        if (needed.isEmpty()) return true;
        List<IAspectSource> jars = new ArrayList<>();
        for (BlockEntity entity : near(level, at, ESSENTIA_RANGE)) {
            if (level.getCapability(AspectCapabilities.CONTAINER, entity.getBlockPos(), entity.getBlockState(), entity, null) instanceof IAspectSource jar
                    && !jar.isBlocked()) jars.add(jar);
        }
        for (AspectInstance need : needed.entries()) {
            if (jars.stream().mapToLong(jar -> jar.amountOf(need.aspect())).sum() < need.amount()) return false;
        }
        return true;
    }

    // --- shown to players ---

    private static Component says(String key) {
        return Component.translatable(MESSAGE + key);
    }

    /** One line about what the rings are doing. */
    public Component status() {
        if (memory == null) return says("empty");
        if (level != null && level.getBlockEntity(worldPosition.below()) instanceof BlockEntityInfusionMatrix matrix && matrix.isCrafting()) return says("running");
        if (!ready) return says("stopped");
        return waiting == null ? says("placing") : waiting;
    }

    /** The remembered items without the catalyst, for the trays. */
    List<ItemStack> shown() {
        return shown;
    }

    // --- saved ---

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        if (memory != null) Memory.CODEC.encodeStart(ops, memory).ifSuccess(saved -> tag.put("Memory", saved));
        if (!left.isEmpty()) Placed.CODEC.listOf().encodeStart(ops, left).ifSuccess(saved -> tag.put("Left", saved));
        tag.putBoolean("Ready", ready);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        memory = tag.contains("Memory") ? Memory.CODEC.parse(ops, tag.get("Memory")).result().orElse(null) : null;
        left.clear();
        if (tag.contains("Left")) Placed.CODEC.listOf().parse(ops, tag.get("Left")).ifSuccess(left::addAll);
        ready = tag.getBoolean("Ready");
        shown = memory == null ? List.of() : memory.items().stream().filter(placed -> !placed.center()).map(Placed::stack).toList();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
