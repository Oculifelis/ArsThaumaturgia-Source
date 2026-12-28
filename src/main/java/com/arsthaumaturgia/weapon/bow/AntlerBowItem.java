package com.arsthaumaturgia.weapon.bow;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A bow whose every fourth arrow carries fire, water, earth or air, in that order. */
public class AntlerBowItem extends BowItem {
    /** Shots until the four elements begin again. */
    static final int ROUND = 16;
    private static final int EVERY = 4;

    public AntlerBowItem(Properties properties) {
        super(properties);
    }

    /** The element the next charged arrow carries. The gems on the limbs show it. */
    public static ArrowElement next(ItemStack bow) {
        return ArrowElement.values()[shots(bow) / EVERY];
    }

    private static int shots(ItemStack bow) {
        return Math.floorMod(bow.getOrDefault(AntlerBowContent.SHOTS, 0), ROUND);
    }

    @Override
    public AbstractArrow customArrow(AbstractArrow arrow, ItemStack ammo, ItemStack bow) {
        int shots = shots(bow);
        if (shots % EVERY == EVERY - 1) arrow.setData(AntlerBowContent.ELEMENT, next(bow));
        bow.set(AntlerBowContent.SHOTS, (shots + 1) % ROUND);
        return super.customArrow(arrow, ammo, bow);
    }

    /** The count changes with every shot and must not dip the bow out of view. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(before, after);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.wildroot_bow").withStyle(ChatFormatting.GRAY));
    }
}
