package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.glyph.ATGlyphs;
import com.hollingsworth.arsnouveau.common.items.AnnotatedCodex;
import com.hollingsworth.arsnouveau.common.items.data.CodexData;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AnnotatedCodex.class, remap = false)
abstract class AnnotatedCodexMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$requireResearch(Level level, Player player, InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> info) {
        if (level.isClientSide()) return;

        ItemStack stack = player.getItemInHand(hand);
        CodexData data = stack.get(DataComponentRegistry.CODEX_DATA);
        if (data == null || !data.wasRecorded() || data.uuid().filter(player.getUUID()::equals).isPresent()) {
            return;
        }

        // A codex is consumed on learning. Keep it intact if some of its glyphs are still locked.
        data.glyphIds().stream().filter(id -> !ATGlyphs.canLearn(player, id)).findFirst().ifPresent(id -> {
            ATGlyphs.showResearchRequired(player, id);
            info.setReturnValue(InteractionResultHolder.fail(stack));
        });
    }
}
