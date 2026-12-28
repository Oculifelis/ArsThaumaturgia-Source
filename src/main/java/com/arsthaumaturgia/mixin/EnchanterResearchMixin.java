package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.data.ATProgression;
import com.thaumaturgictinkerer.enchant.EnchanterBlockEntity;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The enchantment is picked inside the Osmotic Enchanter and no event names it, so its chapter is asked for at the start. */
@Mixin(value = EnchanterBlockEntity.class, remap = false)
abstract class EnchanterResearchMixin {
    @Shadow
    abstract Holder.Reference<Enchantment> choice();

    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$requireResearch(Player player, ItemStack wand, CallbackInfo info) {
        var choice = choice();
        if (choice == null || player == null) return;
        var chapter = ATResearchGate.missingChapter(player, ATProgression.ENCHANTMENTS, choice.key().location());
        if (chapter.isEmpty()) return;
        if (!player.level().isClientSide()) ATResearchGate.showRequired(player, chapter.get());
        info.cancel();
    }
}
