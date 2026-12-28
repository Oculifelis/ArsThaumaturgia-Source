package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ImbuementResearch;
import com.hollingsworth.arsnouveau.common.block.tile.ImbuementTile;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A gem a player set down without the chapter also waits when the pedestals are filled afterwards. */
@Mixin(value = ImbuementTile.class, remap = false)
abstract class ImbuementResearchMixin {
    @ModifyReturnValue(method = "getRecipeNow", at = @At("RETURN"))
    private RecipeHolder<?> arsThaumaturgia$requireResearch(RecipeHolder<?> recipe) {
        return recipe == null || ImbuementResearch.allowed((ImbuementTile) (Object) this, recipe.id()) ? recipe : null;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void arsThaumaturgia$forgetPlayer(CallbackInfo info) {
        ImbuementResearch.emptied((ImbuementTile) (Object) this);
    }
}
