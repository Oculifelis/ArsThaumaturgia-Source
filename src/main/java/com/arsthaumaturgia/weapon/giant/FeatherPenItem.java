package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.golem.BossWeaponItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The Feather Pen. Each swing writes a {@link FeatherPenLine} across the air in front of the player. */
public class FeatherPenItem extends BossWeaponItem {
    private static final double AHEAD = 2.0;

    public FeatherPenItem(Properties properties) {
        super(properties);
    }

    @Override
    protected void swung(ServerPlayer player, ItemStack stack, @Nullable LivingEntity struck) {
        var line = GiantWeaponContent.LINE.get().create(player.serverLevel());
        if (line == null) return;
        Vec3 eye = player.getEyePosition().subtract(0, 0.3, 0);
        // A wall in the way brings the line to the near side of it.
        Vec3 middle = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(AHEAD)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getLocation();
        Vec3 across = Vec3.directionFromRotation(0, player.getYRot() + 90).scale(PieceData.number("hierophants_quill.line_length"));
        line.reach(across);
        line.place(player, stack, middle.subtract(across.scale(0.5)), PieceData.whole("hierophants_quill.line_ticks"), PieceData.whole("hierophants_quill.lines"));
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.4F);
    }
}
