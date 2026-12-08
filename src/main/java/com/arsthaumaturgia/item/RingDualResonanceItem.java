package com.arsthaumaturgia.item;

import com.hollingsworth.arsnouveau.api.item.ArsNouveauCurio;
import com.hollingsworth.arsnouveau.api.mana.IManaDiscountEquipment;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.items.IVisDiscountGear;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Curios Ring granting both Vis Discount (8%) and Ars Mana Discount (8%) plus Resonance Weaving:
 * alternating between Ars Nouveau spells and Thaumaturge foci cuts the opposite system's next cast by 20% for 5 seconds.
 */
public class RingDualResonanceItem extends ArsNouveauCurio implements IManaDiscountEquipment, IVisDiscountGear {
    public RingDualResonanceItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public int getVisDiscount(ItemStack stack) {
        return 8;
    }

    @Override
    public int getManaDiscount(ItemStack stack, Spell spell) {
        return Math.max(4, Math.round(spell.getCost() * 0.08f));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.ring_dual_resonance").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.ring_dual_resonance.weave").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
