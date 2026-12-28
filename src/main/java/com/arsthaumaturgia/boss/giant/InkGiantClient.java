package com.arsthaumaturgia.boss.giant;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class InkGiantClient {
    private InkGiantClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(InkGiantContent.INK_GIANT.get(), InkGiantRenderer::new);
            event.registerEntityRenderer(InkGiantContent.PAGE.get(), InkGiantPageRenderer::new);
            event.registerEntityRenderer(InkGiantContent.POOL.get(), InkPoolRenderer::new);
        });
    }
}
