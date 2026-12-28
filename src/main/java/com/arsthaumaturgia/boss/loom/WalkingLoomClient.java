package com.arsthaumaturgia.boss.loom;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class WalkingLoomClient {
    private WalkingLoomClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(WalkingLoomContent.WALKING_LOOM.get(), WalkingLoomRenderer::new));
    }
}
