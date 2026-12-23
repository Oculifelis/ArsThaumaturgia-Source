package com.arsthaumaturgia.compat.bases;

import com.hollingsworth.arsnouveau.common.block.SourceJar;
import com.hollingsworth.arsnouveau.common.items.data.BlockFillContents;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class ThauminiteJarBlock extends SourceJar {
    public ThauminiteJarBlock(Properties props) {
        super(props, "thauminite_source_jar");
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThauminiteSourceJarTile(pos, state);
    }

    /** Shows the Source a placed jar already holds; Ars Nouveau only does this for its own jar. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        context.getLevel().scheduleTick(context.getClickedPos(), this, 1);
        return super.getStateForPlacement(context);
    }

    /** Ars Nouveau's fullness line expects a jar of 10,000, so it gets the same share of that. */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ItemStack shown = stack.copy();
        int share = (int) (BlockFillContents.get(stack) * 10000L / ThauminiteSourceJarTile.capacity());
        shown.set(DataComponentRegistry.BLOCK_FILL_CONTENTS.get(), new BlockFillContents(share));
        super.appendHoverText(shown, context, tooltip, flag);
    }
}
