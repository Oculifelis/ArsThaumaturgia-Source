package com.arsthaumaturgia.weapon;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.spell.PrismRayBehavior;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The Sourcewood Lance, a spear in {@code #fundamentum:spears}. Hold use to draw it back: let go after half a second
 * and it thrusts a Prism Ray line that bends through Ars Spell Prisms and hurts the first creature it meets. Sneaking
 * throws it instead (the spear throw in {@code fundamentum/spear_throws}).
 */
public class SourcewoodLanceItem extends Item {
    public static final int DRAW_TICKS = 10;
    static final double RAY_RANGE = 16.0;
    static final float RAY_DAMAGE = 6.0F;
    static final int COOLDOWN = 30;

    public SourcewoodLanceItem(Properties properties) {
        super(properties);
    }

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
        int held = getUseDuration(stack, user) - timeLeft;
        if (held < DRAW_TICKS || !(level instanceof ServerLevel server) || !(user instanceof Player player)) {
            return;
        }
        thrust(server, player, player.getUsedItemHand(), stack);
    }

    /** Fires the Prism Ray thrust from the player's eyes; returns the creature it hurt, or null. */
    public static Entity thrust(ServerLevel level, Player player, InteractionHand hand, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return null;
        }
        player.getCooldowns().addCooldown(stack.getItem(), COOLDOWN);
        Vec3 eye = player.getEyePosition();
        SpellTarget hit = PrismRayBehavior.trace(level, player, eye, player.getLookAngle(), RAY_RANGE);
        level.playSound(null, player, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
        Entity struck = null;
        if (hit != null && hit.hit() instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity target) {
            if (target.hurt(level.damageSources().indirectMagic(player, player), RAY_DAMAGE)) {
                struck = target;
                ATFx.spawnBurst(level, target.blockPosition().above(), ATFx.SOURCE_VIOLET, ATFx.BRASS_GOLD, 8);
            }
        }
        if (!player.getAbilities().instabuild) {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
        return struck;
    }

    /** Wear from a thrust must not dip the lance out of view in the middle of it. */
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
        tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.sourcewood_lance").withStyle(ChatFormatting.GRAY));
    }
}
