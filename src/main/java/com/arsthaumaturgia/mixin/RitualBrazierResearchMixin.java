package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.critter.WispBinding;
import com.arsthaumaturgia.data.ATProgression;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tablets are plain crafting recipes, so the chapter is asked for when a player starts the ritual. */
@Mixin(value = RitualBrazierTile.class, remap = false)
abstract class RitualBrazierResearchMixin {
    @Shadow public AbstractRitual ritual;

    @Inject(method = "startRitual(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$requireResearch(Player player, CallbackInfo info) {
        if (ritual == null || ritual.isRunning()) return;
        RitualBrazierTile brazier = (RitualBrazierTile) (Object) this;
        // The ritual stays in the brazier, so a player who knows Wisps can still start it.
        if (WispBinding.wasted(brazier.getLevel(), brazier.getBlockPos(), ritual.getRegistryName(), player)) {
            if (player != null && !player.level().isClientSide()) ATResearchGate.showRequired(player, WispBinding.RESEARCH);
            info.cancel();
            return;
        }
        // Redstone and a golem with a Ritual Seal have no player and start other rituals as before.
        if (player == null) return;
        var chapter = ATResearchGate.missingChapter(player, ATProgression.RITUALS, ritual.getRegistryName());
        if (chapter.isEmpty()) return;
        // Both sides stop here, or the client would show a ritual that never started.
        if (!player.level().isClientSide()) ATResearchGate.showRequired(player, chapter.get());
        info.cancel();
    }
}
