package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.block.JarDraw;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.piece.PieceData;
import com.fundamentum.boss.BossEvents;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A player who sneaks and uses the book on a Ritual Brazier without a ritual burns it and calls the Ink Giant. */
final class InkGiantCall {
    private static final double APART = 48;
    private static final ParticleColor SOURCE = new ParticleColor(150, 70, 220);

    private InkGiantCall() {}

    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();
        if (player.isSpectator() || event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || held.isEmpty()) return;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof RitualBrazierTile brazier) || brazier.ritual != null) return;
        InkGiantRules.Call rules = InkGiantRules.get().call();
        if (!BuiltInRegistries.ITEM.getKey(held.getItem()).equals(rules.item())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer caller) call(caller, caller.serverLevel(), event.getPos(), held, rules);
    }

    private static void call(ServerPlayer player, ServerLevel level, BlockPos brazier, ItemStack held, InkGiantRules.Call rules) {
        if (!ATResearchGate.hasCompletedResearch(player, rules.research())) {
            ATResearchGate.showRequired(player, rules.research());
            return;
        }
        if (!level.getEntitiesOfClass(InkGiant.class, new AABB(brazier).inflate(APART), InkGiant::isAlive).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.unwritten_hierophant.busy"), true);
            return;
        }
        BlockPos spot = spot(level, brazier, player, rules.distance());
        InkGiant giant = spot == null ? null : InkGiantContent.INK_GIANT.get().create(level);
        if (giant == null) {
            player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.unwritten_hierophant.no_space"), true);
            return;
        }
        int cost = beaten(player) ? PieceData.whole("unwritten_hierophant.repeat_source") : 0;
        int range = PieceData.whole("unwritten_hierophant.source_range");
        if (cost > 0 && JarDraw.held(level, brazier, range) < cost) {
            player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.unwritten_hierophant.no_source", cost), true);
            return;
        }
        Vec3 at = Vec3.atBottomCenterOf(spot);
        giant.moveTo(at.x, at.y, at.z, player.getYRot() + 180, 0);
        ItemStack book = held.copyWithCount(1);
        giant.keep(book, brazier, player.getUUID());
        if (!level.addFreshEntity(giant)) return;
        if (cost > 0) JarDraw.draw(level, brazier, range, cost, SOURCE);
        held.shrink(1);
        level.sendParticles(ParticleTypes.FLAME, brazier.getX() + 0.5, brazier.getY() + 1, brazier.getZ() + 0.5, 30, 0.2, 0.3, 0.2, 0.03);
        level.sendParticles(InkPool.INK, at.x, at.y + 1, at.z, 60, 0.8, 1.5, 0.8, 0.05);
    }

    /** The first fight is free. A Blank Page from someone else does not count as a win. */
    private static boolean beaten(ServerPlayer player) {
        var advancement = player.server.getAdvancements().get(ArsThaumaturgia.id("unwritten_hierophant"));
        if (advancement == null) return false;
        var killed = player.getAdvancements().getOrStartProgress(advancement).getCriterion("killed");
        return killed != null && killed.isDone();
    }

    /** The far side of the brazier comes first. The giant needs room to stand and a floor. */
    private static BlockPos spot(ServerLevel level, BlockPos brazier, Player player, int distance) {
        Direction away = player.getDirection();
        for (Direction side : new Direction[] {away, away.getClockWise(), away.getCounterClockWise(), away.getOpposite()}) {
            for (int up : new int[] {0, 1, -1}) {
                BlockPos pos = brazier.relative(side, distance).above(up);
                AABB room = InkGiantContent.INK_GIANT.get().getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && level.noCollision(room)
                        && !level.containsAnyLiquid(room)) return pos;
            }
        }
        return null;
    }

    static void onReset(BossEvents.Reset event) {
        if (event.entity() instanceof InkGiant giant) giant.playersLost();
    }

    /** Everyone who fought gets the advancement, not only the player with the last hit. */
    static void onDefeated(BossEvents.Defeated event) {
        if (!(event.entity() instanceof InkGiant giant) || !(giant.level() instanceof ServerLevel level)) return;
        var advancement = level.getServer().getAdvancements().get(ArsThaumaturgia.id("unwritten_hierophant"));
        if (advancement == null) return;
        for (var id : event.fighters()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player == null) continue;
            for (String part : player.getAdvancements().getOrStartProgress(advancement).getRemainingCriteria()) {
                player.getAdvancements().award(advancement, part);
            }
        }
    }
}
