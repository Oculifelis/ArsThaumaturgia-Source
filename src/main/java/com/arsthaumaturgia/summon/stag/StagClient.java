package com.arsthaumaturgia.summon.stag;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class StagClient {
    private StagClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(StagContent.FAMILIAR_STAG.get(), StagRenderer::new));
    }
}
