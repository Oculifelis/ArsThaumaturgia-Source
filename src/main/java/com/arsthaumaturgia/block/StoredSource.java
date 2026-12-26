package com.arsthaumaturgia.block;

import com.hollingsworth.arsnouveau.common.items.data.BlockFillContents;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Source kept on a machine's item when the machine is broken, in the same component as an Ars Source Jar. The block's
 * loot table copies it. An empty machine carries no component, so empty ones still stack.
 */
public final class StoredSource {
    static final BlockFillContents NONE = new BlockFillContents(0);

    private StoredSource() {}

    static void collect(DataComponentMap.Builder components, int source) {
        if (source > 0) components.set(DataComponentRegistry.BLOCK_FILL_CONTENTS.get(), new BlockFillContents(source));
    }

    public static void tooltip(ItemStack stack, List<Component> lines) {
        int source = BlockFillContents.get(stack);
        if (source > 0) lines.add(Component.translatable("tooltip.ars_thaumaturgia.stored_source", source).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
