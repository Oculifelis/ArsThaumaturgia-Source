package com.arsthaumaturgia.summon.rings;

import com.arsthaumaturgia.item.ATTooltipBlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** Goes on top of a Runic Matrix whichever side of it is clicked, and says so when it is used anywhere else. */
public final class InfusionRingsItem extends ATTooltipBlockItem {
    public static final String NEEDS_MATRIX = "message.ars_thaumaturgia.infusion_rings.needs_matrix";
    public static final String NO_ROOM = "message.ars_thaumaturgia.infusion_rings.no_room";

    public InfusionRingsItem(Block block, Properties properties) {
        super(block, properties, "tooltip.ars_thaumaturgia.infusion_rings");
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPos clicked = context.replacingClickedOnBlock() ? context.getClickedPos()
                : context.getClickedPos().relative(context.getClickedFace().getOpposite());
        BlockPlaceContext target = InfusionRingsBlock.isMatrix(context.getLevel(), clicked)
                ? BlockPlaceContext.at(context, clicked, Direction.UP) : context;
        BlockPos spot = target.getClickedPos();
        if (!InfusionRingsBlock.isMatrix(context.getLevel(), spot.below())) return refuse(context, NEEDS_MATRIX);
        if (!target.canPlace()) return refuse(context, NO_ROOM);
        return super.place(target);
    }

    private static InteractionResult refuse(BlockPlaceContext context, String message) {
        if (context.getPlayer() != null && !context.getLevel().isClientSide) {
            context.getPlayer().displayClientMessage(Component.translatable(message), true);
        }
        return InteractionResult.FAIL;
    }
}
