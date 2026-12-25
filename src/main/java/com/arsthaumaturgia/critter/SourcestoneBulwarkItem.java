package com.arsthaumaturgia.critter;

import java.util.List;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import com.arsthaumaturgia.registry.ATRegistry;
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
        ItemStack stack = ctx.getItemInHand();
        Float health = stack.get(ATRegistry.BULWARK_HEALTH.get());
        if (health != null) bulwark.setHealth(Math.max(1.0F, health));
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        if (name != null) bulwark.setCustomName(name);
        if (!level.addFreshEntity(bulwark)) return InteractionResult.FAIL;
        stack.consume(1, ctx.getPlayer());
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        Float health = stack.get(ATRegistry.BULWARK_HEALTH.get());
        if (health != null) {
            tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.bulwark_health", Math.max(1, Math.round(health))).withStyle(ChatFormatting.GRAY));
        }
    }
}
