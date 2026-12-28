package com.arsthaumaturgia.summon.tortoise;

import com.arsthaumaturgia.summon.SummonRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class TortoiseClient {
    private TortoiseClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(TortoiseContent.SUMMONED_TORTOISE.get(), context ->
                        new SummonRenderer<>(context, new SummonRenderer.Model<>("summoned_archwood_tortoise", 25), 0.75F, 1.6F)));
    }
}
