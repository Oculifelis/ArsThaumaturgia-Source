package com.arsthaumaturgia.summon.rings;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

final class FloatingRingsClient {
    private FloatingRingsClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(FloatingRingsContent.INFUSION_RINGS_TILE.get(), context -> new InfusionRingsRenderer()));
        modBus.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(InfusionRingsModel.INSTANCE));
        modBus.addListener((RegisterClientExtensionsEvent event) ->
                event.registerItem(new InfusionRingsRenderer.Held(), FloatingRingsContent.INFUSION_RINGS_ITEM.get()));
    }
}
