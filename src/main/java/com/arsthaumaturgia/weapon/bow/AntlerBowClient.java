package com.arsthaumaturgia.weapon.bow;

import com.arsthaumaturgia.ArsThaumaturgia;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

final class AntlerBowClient {
    private AntlerBowClient() {}

    static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            Item bow = AntlerBowContent.ANTLER_BOW.get();
            // Fire 0, water 0.25, earth 0.5, air 0.75.
            ItemProperties.register(bow, ArsThaumaturgia.id("element"), (stack, level, entity, seed) -> AntlerBowItem.next(stack).ordinal() / 4F);
            ItemProperties.register(bow, ResourceLocation.withDefaultNamespace("pull"), (stack, level, entity, seed) ->
                    entity == null || entity.getUseItem() != stack ? 0 : (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()) / 20F);
            ItemProperties.register(bow, ResourceLocation.withDefaultNamespace("pulling"), (stack, level, entity, seed) ->
                    entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1 : 0);
        }));
    }
}
