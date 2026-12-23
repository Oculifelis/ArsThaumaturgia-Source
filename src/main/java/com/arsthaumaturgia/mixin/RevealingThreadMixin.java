package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.perk.ATPerks;
import com.leclowndu93150.thaumaturge.api.items.GogglesAccess;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Thread of Revealing counts as worn Goggles of Revealing everywhere Thaumaturge asks. */
@Mixin(value = GogglesAccess.class, remap = false)
abstract class RevealingThreadMixin {
    @ModifyReturnValue(method = "wearsRevealingGear", at = @At("RETURN"))
    private static boolean arsThaumaturgia$revealingThread(boolean wears, LivingEntity entity) {
        return wears || entity != null && ATPerks.bestTierFor(entity, ATPerks.THREAD_REVEALING) > 0;
    }
}
