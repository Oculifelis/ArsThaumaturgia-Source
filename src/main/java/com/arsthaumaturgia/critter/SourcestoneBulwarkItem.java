package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.registry.ATCritters;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Sets a Sourcestone Bulwark down on the clicked face; it keeps to that spot. */
public class SourcestoneBulwarkItem extends Item {
    public SourcestoneBulwarkItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        SourcestoneBulwark bulwark = ATCritters.SOURCESTONE_BULWARK.get().create(level, null, pos, MobSpawnType.SPAWN_EGG, true, false);
        if (bulwark == null) return InteractionResult.FAIL;
        if (ctx.getPlayer() != null) bulwark.setYRot(ctx.getPlayer().getYRot() + 180.0F);
        bulwark.setYHeadRot(bulwark.getYRot());
        bulwark.setYBodyRot(bulwark.getYRot());
        bulwark.setHome(pos);
        if (!level.addFreshEntity(bulwark)) return InteractionResult.FAIL;
        ctx.getItemInHand().consume(1, ctx.getPlayer());
        return InteractionResult.CONSUME;
    }
}
