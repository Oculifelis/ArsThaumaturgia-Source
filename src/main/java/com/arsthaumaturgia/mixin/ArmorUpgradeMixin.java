package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.item.BrassMageRobeItem;
import com.hollingsworth.arsnouveau.common.crafting.recipes.ApparatusRecipeInput;
import com.hollingsworth.arsnouveau.common.crafting.recipes.ArmorUpgradeRecipe;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Brass Mage Robes are the same on every armor tier, so an upgrade would only cost Source and items. */
@Mixin(value = ArmorUpgradeRecipe.class, remap = false)
abstract class ArmorUpgradeMixin {
    @Inject(method = "doesReagentMatch", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$refuseRobes(ApparatusRecipeInput input, Level level, Player player, CallbackInfoReturnable<Boolean> info) {
        if (input.catalyst().getItem() instanceof BrassMageRobeItem) info.setReturnValue(false);
    }
}
