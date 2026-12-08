package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATEvents;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpellResolver.class, remap = false)
abstract class ArsSpellPaymentMixin {
    @Shadow public SpellContext spellContext;

    @Inject(method = "expendMana", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lcom/hollingsworth/arsnouveau/api/spell/wrapped_caster/IWrappedCaster;expendMana(I)V"))
    private void arsThaumaturgia$commitPaidCast(CallbackInfo info) {
        ATEvents.onArsManaPaid(spellContext);
    }
}
