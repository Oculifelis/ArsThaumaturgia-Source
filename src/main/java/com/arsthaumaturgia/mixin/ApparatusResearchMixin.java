package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.data.ATProgression;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.IEnchantingRecipe;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EnchantingApparatusTile.class, remap = false)
abstract class ApparatusResearchMixin {
    @Inject(method = "craftingPossible", at = @At(value = "INVOKE_ASSIGN", target =
            "Lcom/hollingsworth/arsnouveau/common/block/tile/EnchantingApparatusTile;"
                    + "getRecipe(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)"
                    + "Lcom/hollingsworth/arsnouveau/common/crafting/recipes/IEnchantingRecipe;"), cancellable = true)
    private void arsThaumaturgia$requireResearch(ItemStack stack, Player player, CallbackInfoReturnable<Boolean> info,
            @Local IEnchantingRecipe recipe) {
        if (recipe == null || !(((EnchantingApparatusTile) (Object) this).getLevel() instanceof ServerLevel level)) return;
        ItemStack result = recipe.getResultItem(level.registryAccess());
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(result.getItem());
        ResourceLocation research = ATProgression.chapterFor(ATProgression.APPARATUS, item).orElse(null);
        if (research == null || !ATResearchGate.isEnabled() || !ATResearchGate.exists(level, research)
                || (player != null && ATResearchGate.hasCompletedResearch(player, research))) return;
        if (player != null) ATResearchGate.showRequired(player, research);
        info.setReturnValue(false);
    }
}
