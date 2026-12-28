package com.arsthaumaturgia.summon.scholar;

import com.arsthaumaturgia.summon.SummonRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class PageScholarClient {
    private PageScholarClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(PageScholarContent.SUMMONED_SCHOLAR.get(), context ->
                        new SummonRenderer<>(context, new SummonRenderer.Model<>("summoned_scholar", 40), 1F, 0.8F)));
    }
}
