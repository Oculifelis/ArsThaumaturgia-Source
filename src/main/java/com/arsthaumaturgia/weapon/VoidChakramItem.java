package com.arsthaumaturgia.weapon;

import com.fundamentum.thrown.ThrownWeaponItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** The Void Chakram: a returning thrown ring. Hits pull Source back to the thrower (see {@link ATWeapons}). */
public class VoidChakramItem extends ThrownWeaponItem {
    public VoidChakramItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.void_chakram").withStyle(ChatFormatting.GRAY));
    }
}
