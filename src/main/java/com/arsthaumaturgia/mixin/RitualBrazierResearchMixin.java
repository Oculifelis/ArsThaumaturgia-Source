package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.critter.FamiliarBinding;
import com.arsthaumaturgia.ritual.BrazierResearch;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tablets are plain crafting recipes, so the chapter is asked for when the ritual starts, by hand, redstone or a golem. */
@Mixin(value = RitualBrazierTile.class, remap = false)
abstract class RitualBrazierResearchMixin {
    @Shadow public AbstractRitual ritual;

    @Inject(method = "startRitual(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$requireResearch(Player player, CallbackInfo info) {
        if (ritual == null || ritual.isRunning()) return;
        RitualBrazierTile brazier = (RitualBrazierTile) (Object) this;
        // The ritual stays in the brazier, so a player who knows the creature can still start it.
        var unbindable = FamiliarBinding.wasted(brazier.getLevel(), brazier.getBlockPos(), ritual.getRegistryName(), player);
        if (unbindable.isPresent()) {
            if (player != null && !player.level().isClientSide()) ATResearchGate.showRequired(player, unbindable.get());
            info.cancel();
            return;
        }
        if (!BrazierResearch.mayStart(brazier, player)) info.cancel();
    }
}
