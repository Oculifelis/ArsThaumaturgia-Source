package com.arsthaumaturgia.summon;

import com.arsthaumaturgia.ArsThaumaturgia;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Draws a summon from its block model, with the glowing parts lit and the head turned to what it looks at. */
public class SummonRenderer<T extends LivingEntity & GeoAnimatable> extends GeoEntityRenderer<T> {
    public SummonRenderer(EntityRendererProvider.Context context, Model<T> model, float scale, float shadow) {
        super(context, model);
        withScale(scale);
        shadowRadius = shadow;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    /** Thin parts have a face on both sides, so the far sides stay hidden or the two would flicker. */
    @Override
    public RenderType getRenderType(T summon, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return RenderType.entityCutout(texture);
    }

    /** The death move does the falling over. */
    @Override
    protected float getDeathMaxRotation(T summon) {
        return 0;
    }

    @Override
    public int getPackedOverlay(T summon, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(summon.hurtTime > 0));
    }

    public static class Model<T extends LivingEntity & GeoAnimatable> extends GeoModel<T> {
        private final ResourceLocation geometry;
        private final ResourceLocation texture;
        private final ResourceLocation moves;
        private final float most;

        /** @param most how far the head turns, in degrees */
        public Model(String name, float most) {
            geometry = ArsThaumaturgia.id("geo/" + name + ".geo.json");
            texture = ArsThaumaturgia.id("textures/entity/" + name + ".png");
            moves = ArsThaumaturgia.id("animations/" + name + ".animation.json");
            this.most = most;
        }

        @Override
        public ResourceLocation getModelResource(T summon) {
            return geometry;
        }

        @Override
        public ResourceLocation getTextureResource(T summon) {
            return texture;
        }

        @Override
        public ResourceLocation getAnimationResource(T summon) {
            return moves;
        }

        /** Every move sets the head anew each frame, so this adds to it. */
        @Override
        public void setCustomAnimations(T summon, long id, AnimationState<T> state) {
            var look = state.getData(DataTickets.ENTITY_MODEL_DATA);
            var head = getAnimationProcessor().getBone("head");
            if (look == null || head == null || summon.deathTime > 0) return;
            head.setRotX(head.getRotX() + Mth.clamp(look.headPitch(), -most, most) * 0.6F * Mth.DEG_TO_RAD);
            head.setRotY(head.getRotY() + Mth.clamp(look.netHeadYaw(), -most, most) * Mth.DEG_TO_RAD);
        }
    }
}
