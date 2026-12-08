package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.registry.ATRegistry;
import com.arsthaumaturgia.spell.SourceFocusAffinity;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Spells.class, remap = false)
abstract class SourceFocusSpellMixin {
    @Inject(method = "spellOf", at = @At("RETURN"), cancellable = true)
    private static void arsThaumaturgia$readLegacyAffinity(ItemStack stack, CallbackInfoReturnable<Spell> result) {
        Spell spell = result.getReturnValue();
        if (spell == null || !stack.has(ATRegistry.BOUND_ARS_SPELL.get())) return;
        var bound = stack.get(ATRegistry.BOUND_ARS_SPELL.get());
        if (bound != null && !bound.isEmpty()) result.setReturnValue(SourceFocusAffinity.withAffinity(spell, bound));
    }
}
