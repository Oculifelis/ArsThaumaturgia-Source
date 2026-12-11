package com.arsthaumaturgia.compat.bases;

import com.hollingsworth.arsnouveau.common.items.RendererBlockItem;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.function.Supplier;

/** Block items drawn by Ars Nouveau's animated renderers with our textures. */
final class BasesItems {
    private BasesItems() {}

    static Item geoBlockItem(Block block, String kind) {
        return new RendererBlockItem(block, new Item.Properties()) {
            @Override
            public Supplier<BlockEntityWithoutLevelRenderer> getRenderer() {
                return BasesClient.itemRenderer(kind);
            }
        };
    }
}
