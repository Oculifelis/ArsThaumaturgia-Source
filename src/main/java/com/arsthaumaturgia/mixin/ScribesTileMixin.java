package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.glyph.ATGlyphs;
import com.hollingsworth.arsnouveau.common.block.tile.ScribesTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.GlyphRecipe;
import com.hollingsworth.arsnouveau.common.items.Glyph;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ScribesTile.class, remap = false)
abstract class ScribesTileMixin {
    @Inject(method = "setRecipe", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$requireResearch(RecipeHolder<GlyphRecipe> recipe, Player player, CallbackInfo info) {
        if (recipe.value().output.getItem() instanceof Glyph glyph
                && !ATGlyphs.canScribe(player, glyph.spellPart.getRegistryName())) {
            ATGlyphs.showResearchRequired(player, glyph.spellPart.getRegistryName());
            info.cancel();
        }
    }
}
