package com.arsthaumaturgia.boss.golem;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATProgression;
import com.arsthaumaturgia.ritual.BrazierResearch;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.client.particle.ParticleUtil;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.ritual.RitualAwakening;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.Comparator;
import java.util.Optional;

/** The golem before it wakes. A Ritual of Awakening that runs close enough to reach it turns it into the boss. */
public class EmptyGolemBodyBlock extends Block {
    private static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The ritual ticks once a second. */
    private static final int LOOK_EVERY = 20;
    /** The progress after which the ritual looks for something to wake. */
    private static final int READY = 5;

    public EmptyGolemBodyBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        level.scheduleTick(pos, this, LOOK_EVERY);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, LOOK_EVERY);
        for (BlockPos near : reach(pos)) {
            if (!(level.getBlockEntity(near) instanceof RitualBrazierTile brazier) || brazier.isOff || !awakens(brazier.ritual)) continue;
            AbstractRitual ritual = brazier.ritual;
            if (!ritual.isRunning() || ritual.isDone() || ritual.getProgress() <= READY) continue;
            // The body can be set down after the ritual was started for something else.
            if (chapter().filter(chapter -> !BrazierResearch.userKnows(brazier, chapter)).isPresent()) continue;
            Optional<Vec3> room = room(level, pos);
            if (room.isPresent()) {
                // Another mod can refuse the golem, and then the body and the ritual wait.
                if (wake(level, pos, room.get())) ritual.setFinished();
                return;
            }
            Player starter = ritual.playerUUID == null ? null : level.getPlayerByUUID(ritual.playerUUID);
            if (starter != null) starter.displayClientMessage(Component.translatable("message.ars_thaumaturgia.golem_body_no_room"), true);
        }
    }

    /** The same blocks around the brazier that the ritual itself looks through. */
    private static Iterable<BlockPos> reach(BlockPos pos) {
        return BlockPos.withinManhattan(pos, 3, 1, 3);
    }

    /** With Writable Books in it the ritual makes a Bookwyrm instead. */
    private static boolean awakens(AbstractRitual ritual) {
        return ritual instanceof RitualAwakening awakening && !awakening.isBookwyrms();
    }

    private static boolean wake(ServerLevel level, BlockPos body, Vec3 at) {
        FourArmedGolem golem = FourArmedGolemContent.FOUR_ARMED_GOLEM.get().create(level);
        if (golem == null) return false;
        golem.moveTo(at.x, at.y, at.z, level.random.nextInt(4) * 90, 0);
        EventHooks.finalizeMobSpawn(golem, level, level.getCurrentDifficultyAt(body), MobSpawnType.TRIGGERED, null);
        if (!level.addFreshEntity(golem)) return false;
        level.removeBlock(body, false);
        ParticleUtil.spawnPoof(level, body);
        level.playSound(null, body, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.HOSTILE, 2, 0.5F);
        return true;
    }

    /** The nearest spot where the golem fits. The brazier stands right beside the body, so its own spot is often too small. */
    private static Optional<Vec3> room(ServerLevel level, BlockPos body) {
        return BlockPos.betweenClosedStream(body.offset(-4, -1, -4), body.offset(4, 1, 4)).map(BlockPos::immutable)
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(body)))
                .filter(pos -> fits(level, body, pos)).findFirst().map(Vec3::atBottomCenterOf);
    }

    private static boolean fits(ServerLevel level, BlockPos body, BlockPos feet) {
        BlockPos below = feet.below();
        if (below.equals(body) || level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return false;
        AABB box = FourArmedGolemContent.FOUR_ARMED_GOLEM.get().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(feet));
        return BlockPos.betweenClosedStream(box.deflate(1.0E-4))
                .allMatch(pos -> pos.equals(body) || level.getBlockState(pos).getCollisionShape(level, pos).isEmpty());
    }

    /** The chapter for lighting the ritual beside a body, so other uses of the ritual stay as they are. */
    public static Optional<ResourceLocation> chapter(RitualBrazierTile brazier) {
        if (!FourArmedGolemContent.REGISTER.on() || !awakens(brazier.ritual)) return Optional.empty();
        for (BlockPos near : reach(brazier.getBlockPos())) {
            if (brazier.getLevel().getBlockState(near).is(FourArmedGolemContent.EMPTY_GOLEM_BODY.get())) return chapter();
        }
        return Optional.empty();
    }

    private static Optional<ResourceLocation> chapter() {
        return ATProgression.chapterFor(ATProgression.RITUALS, ArsThaumaturgia.id("runebound_golem"));
    }
}
