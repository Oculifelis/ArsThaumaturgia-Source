package com.arsthaumaturgia.client;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.critter.FamiliarWisp;
import com.arsthaumaturgia.registry.ATCritters;
import com.hollingsworth.arsnouveau.client.renderer.entity.familiar.GenericFamiliarRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class ATCritterClient {
    private ATCritterClient() {}

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (ATFeatures.FAMILIARS.on()) {
            event.registerEntityRenderer(ATCritters.FAMILIAR_WISP.get(), ctx -> {
                GenericFamiliarRenderer<FamiliarWisp> renderer = new GenericFamiliarRenderer<>(ctx, new WispModel());
                // eye, iris, gems and rune ticks glow from textures/entity/familiar_wisp_glowmask.png
                renderer.addRenderLayer(new AutoGlowingGeoLayer<>(renderer));
                return renderer;
            });
            event.registerEntityRenderer(ATCritters.FAMILIAR_PECH.get(), FamiliarPechRenderer::new);
        }
        if (ATFeatures.BULWARK.on()) event.registerEntityRenderer(ATCritters.SOURCESTONE_BULWARK.get(), SourcestoneBulwarkRenderer::new);
    }

    public static class WispModel extends GeoModel<FamiliarWisp> {
        private static final ResourceLocation MODEL = ArsThaumaturgia.id("geo/familiar_wisp.geo.json");
        private static final ResourceLocation ANIM = ArsThaumaturgia.id("animations/familiar_wisp.animation.json");

        @Override
        public ResourceLocation getModelResource(FamiliarWisp animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(FamiliarWisp animatable) {
            return FamiliarWisp.TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(FamiliarWisp animatable) {
            return ANIM;
        }
    }
}
