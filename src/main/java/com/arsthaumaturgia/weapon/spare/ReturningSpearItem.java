package com.arsthaumaturgia.weapon.spare;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * The old spear. A draw throws it and it flies back to the hand. It has no {@code fundamentum/spear_throws} file, since
 * that throw leaves a spear where it lands.
 */
public class ReturningSpearItem extends ChargedLanceItem {
    public static final int DRAW_TICKS = 10;

    public ReturningSpearItem(Properties properties) {
        super(properties, DRAW_TICKS, "tooltip.ars_thaumaturgia.oathbound_spear");
    }

    @Override
    protected void release(ServerLevel level, ServerPlayer player, InteractionHand hand, ItemStack stack) {
        CheckedThrow.from(level, player, hand, (world, thrown) -> new SpellThrown(LanceContent.OLD_SPEAR_THROWN.get(), world));
    }
}
