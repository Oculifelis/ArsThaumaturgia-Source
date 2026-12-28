package com.arsthaumaturgia.weapon.giant;

import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class GiantWeaponClient {
    private GiantWeaponClient() {}

    /** Lines and pools are only particles. */
    static void init(IEventBus modBus) {
        modBus.addListener(FeatherPenInk::register);
        modBus.addListener(FeatherPenInk::reloads);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(GiantWeaponContent.LINE.get(), NoopRenderer::new);
            event.registerEntityRenderer(GiantWeaponContent.PAGE.get(), PageFanPageRenderer::new);
            event.registerEntityRenderer(GiantWeaponContent.POOL.get(), NoopRenderer::new);
        });
    }
}
