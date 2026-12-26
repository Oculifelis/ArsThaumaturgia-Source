package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.critter.CritterEvents;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A golem picked up while it sits in a Containment Jar gives back the Source or tablet it carried. */
@Mixin(value = EntityThaumaturgeGolem.class, remap = false)
abstract class GolemPickupMixin {
    @Inject(method = "pickUpGolem", at = @At("HEAD"), require = 0)
    private void arsThaumaturgia$giveBack(Player player, InteractionHand hand, CallbackInfo ci) {
        CritterEvents.onGolemPickedUp((IGolemAPI) this);
    }
}
