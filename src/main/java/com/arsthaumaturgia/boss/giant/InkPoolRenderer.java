package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The ink lies on the block tops. The texture's alpha says how early each pixel is reached: the first pass drops the
 * pixels the ink has not reached yet, and the second pass lights the rest, the way the dragon breaks up.
 */
final class InkPoolRenderer extends EntityRenderer<InkPool> {
    private static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/entity/boss/ink_pool.png");
    private static final int GRID = 4;
    private static final int FRAME_TICKS = 2;

    InkPoolRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(InkPool pool, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float spread = pool.spread(partialTick);
        if (spread <= 0.01F) return;
        int alpha = Mth.clamp((int) (255 * (1 - 0.86F * spread)), 0, 255);
        floor(pool, pose, buffers.getBuffer(RenderType.dragonExplosionAlpha(TEXTURE)), alpha << 24 | 0xFFFFFF);
        floor(pool, pose, buffers.getBuffer(RenderType.entityDecal(TEXTURE)), -1);
    }

    private static void floor(InkPool pool, PoseStack pose, VertexConsumer out, int color) {
        Level level = pool.level();
        double r = pool.full();
        // Pixels line up with the block pixels.
        double x0 = Math.round((pool.getX() - r) * 16) / 16.0, z0 = Math.round((pool.getZ() - r) * 16) / 16.0;
        double x1 = x0 + r * 2, z1 = z0 + r * 2;
        int frame = pool.tickCount / FRAME_TICKS % (GRID * GRID);
        for (BlockPos at : BlockPos.betweenClosed(Mth.floor(x0), 0, Mth.floor(z0), Mth.floor(x1), 0, Mth.floor(z1))) {
            BlockPos.MutableBlockPos block = new BlockPos.MutableBlockPos(at.getX(), Mth.floor(pool.getY() + 0.01), at.getZ());
            double top = top(level, block);
            if (Double.isNaN(top)) continue;
            double ax = Math.max(x0, at.getX()), bx = Math.min(x1, at.getX() + 1);
            double az = Math.max(z0, at.getZ()), bz = Math.min(z1, at.getZ() + 1);
            if (ax >= bx || az >= bz) continue;
            float y = (float) (top - pool.getY() + 0.02);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(at.getX(), top + 0.01, at.getZ()));
            corner(pool, pose, out, color, light, frame, ax, y, az, x0, z0, r);
            corner(pool, pose, out, color, light, frame, ax, y, bz, x0, z0, r);
            corner(pool, pose, out, color, light, frame, bx, y, bz, x0, z0, r);
            corner(pool, pose, out, color, light, frame, bx, y, az, x0, z0, r);
        }
    }

    /** The floor in this column, at most one block above or two below the pool. */
    private static double top(Level level, BlockPos.MutableBlockPos block) {
        for (int i = 0; i < 3; i++, block.move(0, -1, 0)) {
            VoxelShape shape = level.getBlockState(block).getCollisionShape(level, block);
            if (shape.isEmpty()) continue;
            AABB box = shape.bounds();
            boolean open = level.getBlockState(block.above()).getCollisionShape(level, block.above()).isEmpty();
            return open && box.getXsize() >= 1 && box.getZsize() >= 1 ? block.getY() + box.maxY : Double.NaN;
        }
        return Double.NaN;
    }

    private static void corner(InkPool pool, PoseStack pose, VertexConsumer out, int color, int light, int frame,
                               double x, float y, double z, double x0, double z0, double r) {
        float u = (float) (((x - x0) / (r * 2) + frame % GRID) / GRID), v = (float) (((z - z0) / (r * 2) + frame / GRID) / GRID);
        out.addVertex(pose.last(), (float) (x - pool.getX()), y, (float) (z - pool.getZ())).setColor(color).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), 0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(InkPool pool) {
        return TEXTURE;
    }
}
