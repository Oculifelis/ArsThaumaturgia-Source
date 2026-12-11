package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.block.ArsBlockHooks;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Candles around a Ritual Brazier lower the ritual's Source cost and widen how far it pulls Source from jars. */
@Mixin(value = RitualBrazierTile.class, remap = false)
abstract class RitualCandleMixin {
    @ModifyExpressionValue(method = {"takeSource", "tick"}, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/hollingsworth/arsnouveau/api/ritual/AbstractRitual;getSourceCost()I"))
    private int arsThaumaturgia$candleCost(int cost) {
        RitualBrazierTile self = (RitualBrazierTile) (Object) this;
        return ArsBlockHooks.ritualCost(self.getLevel(), self.getBlockPos(), cost);
    }

    @ModifyArg(method = {"takeSource", "tick"}, index = 2, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/hollingsworth/arsnouveau/api/util/SourceUtil;takeSourceMultipleWithParticles(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Level;II)Ljava/util/List;"))
    private int arsThaumaturgia$candleRange(int range) {
        RitualBrazierTile self = (RitualBrazierTile) (Object) this;
        return ArsBlockHooks.ritualRange(self.getLevel(), self.getBlockPos(), range);
    }
}
