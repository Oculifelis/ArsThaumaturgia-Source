package com.arsthaumaturgia.weapon;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** The Archwood Spell Whip item. Its swing, reach and damage come from its whip definition in {@link ATWeapons}. */
public class SpellWhipItem extends Item {
    public SpellWhipItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.spell_whip").withStyle(ChatFormatting.GRAY));
    }
}
