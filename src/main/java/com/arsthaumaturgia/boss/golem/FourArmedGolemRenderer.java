package com.arsthaumaturgia.boss.golem;

import com.arsthaumaturgia.boss.model.BossRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

final class FourArmedGolemRenderer extends BossRenderer<FourArmedGolem> {
    FourArmedGolemRenderer(EntityRendererProvider.Context context) {
        super(context, "runebound_golem", 2.4F);
    }

    @Override
    protected void pose(FourArmedGolem golem, float partialTick) {
        boolean[] lit = new boolean[GolemSpell.values().length];
        for (GolemSpell spell : golem.spells()) lit[spell.ordinal()] = true;
        GolemPose.pose(rig, golem.pose(partialTick), time(golem, partialTick), golem.flinch(partialTick), lit);
    }
}
