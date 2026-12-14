package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class ATJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ArsThaumaturgia.id("jei");
    }

    @Override
    public void registerIngredientAliases(IIngredientAliasRegistration registration) {
        if (!com.arsthaumaturgia.config.ATFeatures.COMPAT_JEI.on()) return;
        registration.addAlias(new ItemStack(ATRegistry.WAND_CAP_SOURCE_GEM.get()),
                "ars_thaumaturgia.alias.source_wand_cap");
        var wispScript = FamiliarRegistry.getFamiliarScriptMap().get(ArsThaumaturgia.id("familiar_wisp"));
        if (wispScript != null) {
            registration.addAlias(new ItemStack(wispScript), "ars_thaumaturgia.alias.wisp_familiar");
        }
    }
}
