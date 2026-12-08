package com.arsthaumaturgia.client;

import com.arsthaumaturgia.critter.GolemAccessoryLooks;
import com.arsthaumaturgia.registry.ATCritters;
import com.leclowndu93150.thaumaturge.api.client.golems.GolemAccessoryAnchor;
import com.leclowndu93150.thaumaturge.api.client.golems.GolemAccessoryRenderContext;
import com.leclowndu93150.thaumaturge.api.client.golems.GolemAccessoryRenderer;
import com.leclowndu93150.thaumaturge.api.client.golems.RegisterGolemAccessoryRenderersEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the Mage Hat and Drygmy Mask on Thaumaturge golems. Thaumaturge's golem renderer is a plain
 * EntityRenderer with its own accessory table, so this hooks its RegisterGolemAccessoryRenderersEvent
 * (mod bus, fired whenever the golem renderer is built) instead of a vanilla render layer. The golem
 * renderer looks up each equipped accessory by id and calls the matching renderer at the head anchor.
 *
 * Anchor frame (from Thaumaturge's own accessory meshes): block units, +Y up, front is -Z, head top at
 * Y 0.315, face at Z -0.32, head about 0.6 wide. The pose is turned 180 degrees about Z so the cube uses
 * the usual entity model convention (pixels, -Y up), which keeps box UVs the right way up.
 *
 * Both textures are 32x32 with one 8x8x8 box at UV (0,0): up (8,0), down (16,0), east (0,8),
 * north/front (8,8), west (16,8), south/back (24,8). The mask is mostly see-through (front plate and
 * a strap), so it wraps the whole head and renders with cutout.
 */
public final class GolemAccessoryRenderers {
    private GolemAccessoryRenderers() {}

    public static void register(RegisterGolemAccessoryRenderersEvent event) {
        // Hat: cube sitting on the head top, sunk a hair to hide the seam.
        event.register(ATCritters.MAGE_HAT, GolemAccessoryAnchor.HEAD,
                cube(GolemAccessoryLooks.MAGE_HAT_TEXTURE, -8f, 0f, -0.31f, 0f, 1f, 1f, 1f));
        // Mask: cube around the head, centred at eye height, slightly larger than the head on X and Z.
        event.register(ATCritters.DRYGMY_MASK, GolemAccessoryAnchor.HEAD,
                cube(GolemAccessoryLooks.DRYGMY_MASK_TEXTURE, -4f, 0f, -0.18f, 0f, 1.3f, 0.72f, 1.34f));
    }

    /** One 8x8x8 box (texOffs 0,0) with its top at boxTop pixels, placed at (x,y,z) in the turned frame and scaled. */
    private static GolemAccessoryRenderer cube(ResourceLocation texture, float boxTop, float x, float y, float z,
                                               float sx, float sy, float sz) {
        ModelPart model = box(boxTop);
        return (PoseStack pose, MultiBufferSource buffers, GolemAccessoryRenderContext ctx) -> {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(180f));
            pose.translate(x, y, z);
            pose.scale(sx, sy, sz);
            model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), ctx.lightCoords(), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        };
    }

    private static ModelPart box(float top) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("box", CubeListBuilder.create().texOffs(0, 0).addBox(-4f, top, -4f, 8, 8, 8), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32).bakeRoot();
    }
}
