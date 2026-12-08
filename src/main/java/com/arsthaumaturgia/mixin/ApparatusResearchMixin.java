package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.item.SourceFocusItem;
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
        if (!item.getNamespace().equals(ArsThaumaturgia.MODID)) return;
        ResourceLocation research = switch (item.getPath()) {
            case "source_focus_adept" -> SourceFocusItem.RESEARCH_SOURCE_FOCI;
            case "wand_cap_source_gem" -> ArsThaumaturgia.id("archwood_wands");
            case "ring_dual_resonance", "thread_revealing", "thread_runic_warding", "thread_warp_warding",
                    "thread_aura_siphoning" -> ArsThaumaturgia.id("thaumic_threads");
            default -> null;
        };
        if (research == null || !ATResearchGate.isEnabled()
                || (player != null && ATResearchGate.hasCompletedResearch(player, research))) return;
        if (player != null) ATResearchGate.showRequired(player, research);
        info.setReturnValue(false);
    }
}
