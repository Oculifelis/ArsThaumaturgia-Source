package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.piece.PieceData;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Lance B. A full draw let go while looking at the ground in reach raises a line of thorns away from the player. */
public class ThornLanceItem extends ChargedLanceItem {
    public static final int DRAW_TICKS = 10;

    public ThornLanceItem(Properties properties) {
        super(properties, DRAW_TICKS, "tooltip.ars_thaumaturgia.lance_b");
    }

    @Override
    protected void release(ServerLevel level, ServerPlayer player, InteractionHand hand, ItemStack stack) {
        BlockHitResult ground = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (ground.getType() != HitResult.Type.BLOCK || ground.getDirection() != Direction.UP || player.getCooldowns().isOnCooldown(this)) return;
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
        if (!LanceThorn.raise(level, player, stack, ground.getLocation(), ahead, PieceData.whole("boss_lances.thorn_count"))) return;
        player.getCooldowns().addCooldown(this, PieceData.whole("boss_lances.thorn_cooldown"));
        level.playSound(null, player, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
        wear(player, hand, stack);
    }
}
