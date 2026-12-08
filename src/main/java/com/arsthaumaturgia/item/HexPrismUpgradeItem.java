package com.arsthaumaturgia.item;

import com.arsthaumaturgia.block.PrismaticVisCondenserBlock;
import com.arsthaumaturgia.block.PrismaticVisCondenserBlockEntity;
import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.registry.ATRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class HexPrismUpgradeItem extends Item {
    public HexPrismUpgradeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PrismaticVisCondenserBlock block) || block.isHex()) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            PrismaticVisCondenserBlockEntity oldBe = level.getBlockEntity(pos) instanceof PrismaticVisCondenserBlockEntity c ? c : null;
            level.setBlock(pos, ATRegistry.HEX_PRISMATIC_VIS_CONDENSER.get().defaultBlockState(), 3);
            if (oldBe != null && level.getBlockEntity(pos) instanceof PrismaticVisCondenserBlockEntity newBe) {
                newBe.copyStateFrom(oldBe);
            }
            if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
            if (level instanceof ServerLevel sl) {
                ATFx.spawnBurst(sl, pos, ATFx.BRASS_GOLD, ATFx.SOURCE_VIOLET, 16);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable("tooltip.ars_thaumaturgia.hex_prism_upgrade").withStyle(ChatFormatting.GRAY));
    }
}
