package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.glyph.ATGlyphs;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.common.items.Glyph;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Glyph.class, remap = false)
abstract class GlyphMixin {
    @Shadow public AbstractSpellPart spellPart;

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$requireResearch(Level level, Player player, InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> info) {
        if (!level.isClientSide() && !ATGlyphs.canLearn(player, spellPart.getRegistryName())) {
            ATGlyphs.showResearchRequired(player, spellPart.getRegistryName());
            info.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
        }
    }
}
