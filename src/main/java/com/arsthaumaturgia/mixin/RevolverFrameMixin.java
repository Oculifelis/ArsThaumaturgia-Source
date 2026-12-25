package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.bases.BasesGuns;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.thaumaturgicbases.revolver.RevolverItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
        if (level instanceof ServerLevel server && gun.getItem() instanceof RevolverItem && !BasesGuns.beforeShot(server, player, gun)) {
            cir.setReturnValue(InteractionResultHolder.fail(gun));
        }
    }

    @ModifyReturnValue(method = "reloadFromAmmo", at = @At("RETURN"))
    private static boolean arsThaumaturgia$reloadFromMana(boolean loaded, ItemStack gun, Player player) {
        return loaded || player.level() instanceof ServerLevel server && BasesGuns.reloadFromMana(server, player, gun);
    }
}
