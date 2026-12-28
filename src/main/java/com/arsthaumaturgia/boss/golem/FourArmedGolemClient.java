package com.arsthaumaturgia.boss.golem;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class FourArmedGolemClient {
    private FourArmedGolemClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(FourArmedGolemContent.FOUR_ARMED_GOLEM.get(), FourArmedGolemRenderer::new));
    }
}
