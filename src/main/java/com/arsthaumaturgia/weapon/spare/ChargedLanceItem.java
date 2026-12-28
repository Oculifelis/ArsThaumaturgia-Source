package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** A spear that is drawn back with use and does its own thing when let go after {@code drawTicks}. */
public abstract class ChargedLanceItem extends Item {
    private final int drawTicks;
    private final String tooltip;

    protected ChargedLanceItem(Properties properties, int drawTicks, String tooltip) {
        super(properties);
        this.drawTicks = drawTicks;
        this.tooltip = tooltip;
    }

    /** Let go after a full draw, on the server. */
    protected abstract void release(ServerLevel level, ServerPlayer player, InteractionHand hand, ItemStack stack);

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
        if (getUseDuration(stack, user) - timeLeft >= drawTicks && level instanceof ServerLevel server && user instanceof ServerPlayer player) {
            release(server, player, user.getUsedItemHand(), stack);
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player) WeaponSpells.struck(player, stack, target);
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
    }

    static void wear(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
    }

    /** Whether an area attack of {@code player} may hurt {@code target}: never friends, their own pets or the mount under them. */
    static boolean foe(Player player, LivingEntity target) {
        if (target == player || !target.isAlive() || !target.attackable() || target.isSpectator()) return false;
        if (player.isAlliedTo(target) || target.hasPassenger(player)) return false;
        if (target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) return false;
        return !(target instanceof Player other) || player.canHarmPlayer(other);
    }

    /** Wear from an attack must not dip the lance out of view in the middle of it. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(before, after);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue() {
        return 14;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(tooltip).withStyle(ChatFormatting.GRAY));
    }
}
