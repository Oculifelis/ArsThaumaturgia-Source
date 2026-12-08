package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.spell.ArsSpellBridgeBehavior;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellAnalyzer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SpellAnalyzer.class, remap = false)
abstract class SourceFocusValidationMixin {
    // Binding writes this part into the focus. It stays hidden in the focus editor.
    @WrapOperation(method = "visit", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/api/spell/part/SpellPart;hidden()Z"))
    private boolean arsThaumaturgia$allowBoundBridge(SpellPart part, Operation<Boolean> original) {
        return original.call(part) && !(part.behavior() instanceof ArsSpellBridgeBehavior);
    }
}
