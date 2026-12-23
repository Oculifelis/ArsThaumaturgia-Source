package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.glyph.CastTap;
import com.hollingsworth.arsnouveau.common.items.SpellCrossbow;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A loaded Spell Crossbow keeps the Vis its own spell drew, whatever is loaded or shot before it. */
@Mixin(value = SpellCrossbow.class, remap = false)
abstract class SpellCrossbowMixin {
    @Inject(method = "tryLoadProjectiles", require = 0, at = @At("RETURN"))
    private void arsThaumaturgia$keepVis(LivingEntity shooter, ItemStack crossbow, CallbackInfoReturnable<Boolean> loaded) {
        CastTap.onLoaded(shooter, crossbow);
    }
}
