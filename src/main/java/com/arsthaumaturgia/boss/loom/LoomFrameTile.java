package com.arsthaumaturgia.boss.loom;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/** Watches the four blocks beside a Loom Frame and wakes the boss when each is a full Source Jar. */
public class LoomFrameTile extends BlockEntity {
    public static final ResourceLocation CHAPTER = ArsThaumaturgia.id("auric_loom_warden");
    public static final int WAKE = 60;
    private static final int LOOK = 10;
    private static final double NEAR = 16;

    /** Whether a player has the chapter. Tests swap it to stand in for a player who lacks it. */
    public static BiPredicate<Player, ResourceLocation> knows = ATResearchGate::hasCompletedResearch;

    private int waking;

    public LoomFrameTile(BlockPos pos, BlockState state) {
        super(WalkingLoomContent.LOOM_FRAME_TILE.get(), pos, state);
    }

    void serverTick() {
        if (!(level instanceof ServerLevel server)) return;
        if (waking == 0 && server.getGameTime() % LOOK != 0) return;
        List<SourceJarTile> jars = fullJars();
        if (jars.size() < 4 || !allowed(server)) {
            waking = 0;
            return;
        }
        if (waking++ % LOOK == 0) {
            for (SourceJarTile jar : jars) ATFx.spawnSourceStream(server, jar.getBlockPos(), worldPosition, ATFx.SOURCE_VIOLET);
            ATFx.spawnAuraRing(server, worldPosition, ATFx.SOURCE_VIOLET, 12, 0.9, waking / (double) WAKE);
        }
        if (waking > WAKE) wake(server, jars);
    }

    private List<SourceJarTile> fullJars() {
        List<SourceJarTile> jars = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockEntity(worldPosition.relative(side)) instanceof SourceJarTile jar && jar.getSource() >= jar.getMaxSource()) jars.add(jar);
        }
        return jars;
    }

    /** Whether the frame may wake now. Tells players close by what is missing. */
    private boolean allowed(ServerLevel server) {
        List<ServerPlayer> near = server.getPlayers(p -> !p.isSpectator() && p.distanceToSqr(worldPosition.getCenter()) <= NEAR * NEAR);
        if (near.isEmpty() || server.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (near.stream().noneMatch(p -> knows.test(p, CHAPTER))) {
            near.forEach(p -> ATResearchGate.showRequired(p, CHAPTER));
            return false;
        }
        // The jars stay where they are, so the loom wakes one block up and stands over them.
        var room = WalkingLoomContent.WALKING_LOOM.get().getSpawnAABB(worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5);
        if (!server.noCollision(room)) {
            near.forEach(p -> p.displayClientMessage(Component.translatable("message.ars_thaumaturgia.loom_frame.no_room"), true));
            return false;
        }
        return true;
    }

    private void wake(ServerLevel server, List<SourceJarTile> jars) {
        WalkingLoom loom = WalkingLoomContent.WALKING_LOOM.get().create(server);
        if (loom == null) return;
        BlockPos pos = worldPosition;
        loom.moveTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0);
        // Another mod can refuse the loom, and then the frame and the jars stay as they are.
        if (!server.addFreshEntity(loom)) {
            waking = 0;
            return;
        }
        for (SourceJarTile jar : jars) jar.setSource(0);
        server.removeBlock(pos, false);
        ATFx.spawnBurst(server, pos.above(), ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 40);
    }
}
