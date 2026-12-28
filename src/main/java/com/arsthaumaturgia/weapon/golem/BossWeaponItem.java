package com.arsthaumaturgia.weapon.golem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A held weapon whose own move hangs on its swings. A swing counts when it hurts a creature, or when it meets nothing at
 * all, and never sooner than the weapon's attack speed allows. Clicks on blocks and on creatures it does not hurt are left out.
 */
public abstract class BossWeaponItem extends Item {
    protected BossWeaponItem(Properties properties) {
        super(properties);
    }

    /** One counted swing. {@code struck} is the creature it hurt, or null when it met only air. */
    protected abstract void swung(ServerPlayer player, ItemStack stack, @Nullable LivingEntity struck);

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player && player.getMainHandItem() == stack && SwingClock.take(player)) swung(player, stack, target);
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
    }

    /** The attack comes in before its swing does, so a swing that hit has already been counted here. */
    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && entity instanceof ServerPlayer player && metNothing(player) && SwingClock.take(player)) {
            swung(player, stack, null);
        }
        return false;
    }

    private static boolean metNothing(ServerPlayer player) {
        if (player.isSpectator() || player.pick(player.blockInteractionRange(), 1.0F, false).getType() != HitResult.Type.MISS) return false;
        double reach = player.entityInteractionRange();
        Vec3 eye = player.getEyePosition(), way = player.getLookAngle().scale(reach);
        return ProjectileUtil.getEntityHitResult(player, eye, eye.add(way), player.getBoundingBox().expandTowards(way).inflate(1.0),
                e -> !e.isSpectator() && e.isPickable(), reach * reach) == null;
    }

    /** The state a weapon keeps on its stack changes in the middle of a swing and must not dip it out of view. */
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
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia." + BuiltInRegistries.ITEM.getKey(this).getPath()).withStyle(ChatFormatting.GRAY));
    }
}
