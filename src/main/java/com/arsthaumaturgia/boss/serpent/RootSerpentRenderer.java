package com.arsthaumaturgia.boss.serpent;

import com.arsthaumaturgia.boss.model.BossRenderer;
import com.arsthaumaturgia.boss.serpent.SerpentFight.Element;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

final class RootSerpentRenderer extends BossRenderer<RootSerpent> {
    /** The shards on the model, each with the crystal it belongs to. */
    private static final Element[] SHARDS = {Element.IGNIS, Element.AQUA, Element.TERRA, Element.AER, Element.AER, Element.IGNIS};

    RootSerpentRenderer(EntityRendererProvider.Context context) {
        super(context, "archwood_serpent", 2.6F);
    }

    /** The coil turns on its own, apart from the serpent. */
    @Override
    protected float turn(RootSerpent serpent, float partialTick) {
        return 0;
    }

    /** A round shadow only fits the coil. */
    @Override
    protected float getShadowRadius(RootSerpent serpent) {
        return super.getShadowRadius(serpent) * (1 - 0.7F * serpent.stretched());
    }

    @Override
    protected void pose(RootSerpent serpent, float partialTick) {
        SerpentPose.pose(rig, serpent.pose(partialTick), time(serpent, partialTick), serpent.flinch(partialTick), serpent.place(serpent.getPosition(partialTick), partialTick));
        for (int i = 0; i < SHARDS.length; i++) {
            if (serpent.broken(SHARDS[i])) rig.hide("shard" + i);
            else if (serpent.lit() == SHARDS[i]) rig.shine("shard" + i);
        }
    }
}
