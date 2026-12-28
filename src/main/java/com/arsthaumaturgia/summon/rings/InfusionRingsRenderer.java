package com.arsthaumaturgia.summon.rings;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.List;

/** Draws the rings round the matrix under the block. */
final class InfusionRingsRenderer implements BlockEntityRenderer<InfusionRingsTile> {
    /** From the block down to the floor of the altar. */
    private static final int ABOVE_FLOOR = 3;

    @Override
    public void render(InfusionRingsTile tile, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5, -ABOVE_FLOOR, 0.5);
        InfusionRingsModel.INSTANCE.draw(pose, buffers, InfusionRingsModel.time(tile.getLevel(), partialTick), light, overlay, tile.shown(), tile.getLevel(), false);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(InfusionRingsTile tile) {
        BlockPos pos = tile.getBlockPos();
        return new AABB(pos.getX() - 2, pos.getY() - 2, pos.getZ() - 2, pos.getX() + 3, pos.getY() + 3, pos.getZ() + 3);
    }

    /** The item shows the whole block, made small enough to fit a slot. */
    static final class Held extends BlockEntityWithoutLevelRenderer implements IClientItemExtensions {
        private static final float SCALE = 0.23F;
        private static final float MIDDLE = 57 / 16F;

        Held() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            return this;
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            pose.scale(SCALE, SCALE, SCALE);
            pose.translate(0, -MIDDLE, 0);
            InfusionRingsModel.INSTANCE.draw(pose, buffers,
                    InfusionRingsModel.time(Minecraft.getInstance().level, InfusionRingsModel.partialTick()), light, overlay, List.of(), null, context == ItemDisplayContext.GUI);
            pose.popPose();
        }
    }
}
