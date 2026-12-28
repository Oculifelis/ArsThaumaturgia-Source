package com.arsthaumaturgia.weapon.golem;

import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.fundamentum.thrown.ThrownWeapon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Circle Blade. Holding use opens the spell circle in its guard, which stops projectiles from the front. The first swing
 * after the circle closes casts the held spell on the creature it hits, or on whatever is ahead.
 */
public class CircleBladeItem extends BossWeaponItem {
    public CircleBladeItem(Properties properties) {
        super(properties);
    }

    /** Whether the blade still carries the circle it last opened. */
    public static boolean ready(ItemStack stack, long now) {
        Long closed = stack.get(GolemWeaponContent.READY.get());
        return closed != null && now >= closed && now - closed <= PieceData.whole("spellguard_blade.ready_ticks");
    }

    /** Whether this player holds the circle open. */
    public static boolean open(LivingEntity player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof CircleBladeItem
                && player.getTicksUsingItem() >= PieceData.whole("spellguard_blade.open_ticks");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int left) {
        if (!(entity instanceof ServerPlayer player)) return;
        int since = getUseDuration(stack, entity) - left - PieceData.whole("spellguard_blade.open_ticks");
        if (since < 0) return;
        if (since == 0) level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
        if (since % 3 == 0) for (int i = 0; i < 4; i++) CircleGlaiveItem.draw(player.serverLevel(), player, i);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int left) {
        if (!level.isClientSide && getUseDuration(stack, entity) - left >= PieceData.whole("spellguard_blade.open_ticks")) {
            stack.set(GolemWeaponContent.READY.get(), level.getGameTime());
        }
    }

    @Override
    protected void swung(ServerPlayer player, ItemStack stack, @Nullable LivingEntity struck) {
        ServerLevel level = player.serverLevel();
        if (!ready(stack, level.getGameTime())) return;
        boolean cast = struck != null ? struck.isAlive() && WeaponSpells.struck(player, stack, struck) : WeaponSpells.cast(player, stack, ahead(player));
        if (!cast) return;
        stack.remove(GolemWeaponContent.READY.get());
        for (int i = 0; i < 4; i++) CircleGlaiveItem.draw(level, player, i);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    private static HitResult ahead(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(PieceData.number("spellguard_blade.range")));
        HitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        end = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0),
                e -> e instanceof LivingEntity living && WeaponBurst.foe(player, living), 0.3F);
        return hit != null ? hit : block;
    }

    /** Runs on both sides, so an arrow does not fly on through the player on their own screen. */
    static void onImpact(ProjectileImpactEvent event) {
        Projectile shot = event.getProjectile();
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player player) || !open(player)
                || shot.getOwner() == player) return;
        Vec3 way = shot.getDeltaMovement();
        if (way.dot(player.getLookAngle()) > 0) return;
        event.setCanceled(true);
        boolean fast = way.lengthSqr() > 0.1;
        // Anything that can be picked up again drops. A fireball or a spell is gone.
        if (shot instanceof AbstractArrow || shot instanceof ThrownWeapon) {
            shot.setDeltaMovement(fast ? way.normalize().scale(-0.12) : way);
            shot.hasImpulse = true;
        } else if (!shot.level().isClientSide) {
            shot.discard();
        }
        if (fast && player instanceof ServerPlayer server) {
            server.level().playSound(null, server.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.0F, 1.0F);
            server.getUseItem().hurtAndBreak(1, server, EquipmentSlot.MAINHAND);
        }
    }
}
