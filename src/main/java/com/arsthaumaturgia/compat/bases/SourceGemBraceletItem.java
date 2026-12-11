package com.arsthaumaturgia.compat.bases;

import com.thaumaturgicbases.item.CastingBraceletItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A casting bracelet with Source Gem caps whose Vis refills from the wearer's Mana. */
public class SourceGemBraceletItem extends CastingBraceletItem {
    public SourceGemBraceletItem(Properties props) {
        super(props);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.ars_thaumaturgia.source_gem_casting_bracelet");
    }
}
