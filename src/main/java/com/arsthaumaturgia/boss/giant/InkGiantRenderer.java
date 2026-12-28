package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.boss.model.BossRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

final class InkGiantRenderer extends BossRenderer<InkGiant> {
    InkGiantRenderer(EntityRendererProvider.Context context) {
        super(context, "unwritten_hierophant", 2.2F);
    }

    @Override
    protected void pose(InkGiant giant, float partialTick) {
        GiantPose.pose(rig, giant.pose(partialTick), time(giant, partialTick), giant.flinch(partialTick));
    }
}
