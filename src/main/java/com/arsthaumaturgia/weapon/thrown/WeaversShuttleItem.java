package com.arsthaumaturgia.weapon.thrown;

import com.arsthaumaturgia.weapon.spare.CheckedThrow;
import com.fundamentum.thrown.ThrownWeaponItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** The Weaver's Shuttle. Its flight is in {@link WeaversShuttle}. */
public class WeaversShuttleItem extends ThrownWeaponItem {
    public WeaversShuttleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        CheckedThrow.from(level, player, hand, (l, stack) -> new WeaversShuttle(LoomThrownContent.SHUTTLE_ENTITY.get(), l));
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.weavers_shuttle").withStyle(ChatFormatting.GRAY));
    }
}
