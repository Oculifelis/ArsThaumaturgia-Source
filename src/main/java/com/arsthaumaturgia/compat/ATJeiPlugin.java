package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class ATJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ArsThaumaturgia.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        if (!com.arsthaumaturgia.config.ATFeatures.COMPAT_JEI.on()) return;
        int rows = ATSummonRitualCategory.recipes().stream().mapToInt(r -> ATSummonRitualCategory.mobs(r).size()).max().orElse(1);
        registration.addRecipeCategories(new ATSummonRitualCategory(registration.getJeiHelpers().getGuiHelper(), rows));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (!com.arsthaumaturgia.config.ATFeatures.COMPAT_JEI.on()) return;
        registration.addRecipes(ATSummonRitualCategory.TYPE, ATSummonRitualCategory.recipes());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (!com.arsthaumaturgia.config.ATFeatures.COMPAT_JEI.on()) return;
        registration.addRecipeCatalyst(BlockRegistry.RITUAL_BLOCK.get(), ATSummonRitualCategory.TYPE);
    }

    @Override
    public void registerIngredientAliases(IIngredientAliasRegistration registration) {
        if (!com.arsthaumaturgia.config.ATFeatures.COMPAT_JEI.on()) return;
        if (ATRegistry.WAND_CAP_SOURCE_GEM.isBound()) {
            registration.addAlias(new ItemStack(ATRegistry.WAND_CAP_SOURCE_GEM.get()), "ars_thaumaturgia.alias.source_wand_cap");
        }
        var wispScript = FamiliarRegistry.getFamiliarScriptMap().get(ArsThaumaturgia.id("familiar_wisp"));
        if (wispScript != null) {
            registration.addAlias(new ItemStack(wispScript), "ars_thaumaturgia.alias.wisp_familiar");
        }
    }
}
