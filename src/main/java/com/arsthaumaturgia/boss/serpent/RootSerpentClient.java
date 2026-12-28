package com.arsthaumaturgia.boss.serpent;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class RootSerpentClient {
    private RootSerpentClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(RootSerpentContent.ROOT_SERPENT.get(), RootSerpentRenderer::new));
    }
}
