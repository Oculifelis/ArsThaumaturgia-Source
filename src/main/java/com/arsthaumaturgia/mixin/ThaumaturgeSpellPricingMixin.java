package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATEvents;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellSummary;
import com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SpellCasting.class, remap = false)
abstract class ThaumaturgeSpellPricingMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/spell/casting/SpellCasting;affordable("
                    + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;"
                    + "Lcom/leclowndu93150/thaumaturge/api/spell/SpellSummary;F)Z"))
    private static boolean arsThaumaturgia$deferAdjustedVisPricing(Player player, ItemStack wand, SpellSummary summary,
            float multiplier, Operation<Boolean> original, @Local(argsOnly = true, ordinal = 1) ItemStack focus,
            @Local Spell spell) {
        // This early check uses the raw summary. The server still requires payment after the Pre event.
        return ATEvents.usesAdjustedVisPricing(player, focus, spell) || original.call(player, wand, summary, multiplier);
    }
}
