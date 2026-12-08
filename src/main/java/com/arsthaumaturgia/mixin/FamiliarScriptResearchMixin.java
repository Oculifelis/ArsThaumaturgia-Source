package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.hollingsworth.arsnouveau.common.items.FamiliarScript;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FamiliarScript.class)
abstract class FamiliarScriptResearchMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$requireWispResearch(Level level, Player player, InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> info) {
        if (level.isClientSide()) return;
        ItemStack script = player.getItemInHand(hand);
        ResourceLocation research = ArsThaumaturgia.id("familiar_wisp");
        if (BuiltInRegistries.ITEM.getKey(script.getItem()).equals(research)
                && !ATResearchGate.hasCompletedResearch(player, research)) {
            ATResearchGate.showRequired(player, research);
            info.setReturnValue(InteractionResultHolder.fail(script));
        }
    }
}
