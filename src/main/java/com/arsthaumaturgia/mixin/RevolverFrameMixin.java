package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.bases.BasesGuns;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.thaumaturgicbases.revolver.RevolverItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The revolver fires from either mouse button and has no event for a shot, so the Mana frames charge and count where
 * both buttons end up.
 */
@Pseudo
@Mixin(targets = "com.thaumaturgicbases.revolver.RevolverItem", remap = false)
abstract class RevolverFrameMixin {
    @Inject(method = "fire(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;F)"
            + "Lnet/minecraft/world/InteractionResultHolder;", at = @At("HEAD"), cancellable = true)
    private static void arsThaumaturgia$beforeShot(Level level, Player player, InteractionHand hand, float boost,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack gun = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server) || !(gun.getItem() instanceof RevolverItem)) return;
        BasesGuns.startReload(server, player, gun);
        if (!BasesGuns.beforeShot(server, player, gun)) cir.setReturnValue(InteractionResultHolder.fail(gun));
    }

    @Inject(method = "fire(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;F)"
            + "Lnet/minecraft/world/InteractionResultHolder;", at = @At("RETURN"))
    private static void arsThaumaturgia$afterFire(Level level, Player player, InteractionHand hand, float boost,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (level instanceof ServerLevel) BasesGuns.endReload();
    }

    /** Sneak-clicking a placed jar is the other way to reload. */
    @Inject(method = "useOn", at = @At("HEAD"))
    private void arsThaumaturgia$beforeJar(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (context.getLevel() instanceof ServerLevel server && context.getPlayer() != null) {
            BasesGuns.startReload(server, context.getPlayer(), context.getItemInHand());
        }
    }

    @Inject(method = "useOn", at = @At("RETURN"))
    private void arsThaumaturgia$afterJar(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (context.getLevel() instanceof ServerLevel) BasesGuns.endReload();
    }

    @ModifyReturnValue(method = "dynamo", at = @At("RETURN"))
    private static RevolverItem.Paid arsThaumaturgia$shareWithSource(RevolverItem.Paid paid, ItemStack gun, int need, HolderLookup.Provider registries) {
        return BasesGuns.shareWithSource(gun, need, paid);
    }

    /** The jars could not load the gun, so no Source is owed for what loose ammo does. */
    @Inject(method = "reloadFromAmmo", at = @At("RETURN"))
    private static void arsThaumaturgia$afterAmmo(CallbackInfoReturnable<Boolean> cir) {
        BasesGuns.dropReload();
    }
}
