package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.block.ArsBlockHooks;
import com.hollingsworth.arsnouveau.common.block.tile.VolcanicSourcelinkTile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lava sources such as an Everburn Urn next to a Volcanic Sourcelink feed it Source, also on ticks when the link burns an item. */
@Mixin(value = VolcanicSourcelinkTile.class, remap = false)
abstract class VolcanicFeederMixin {
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void arsThaumaturgia$feed(CallbackInfo ci) {
        VolcanicSourcelinkTile self = (VolcanicSourcelinkTile) (Object) this;
        int add = ArsBlockHooks.volcanicFeed(self.getLevel(), self.getBlockPos(), self.getMaxSource() - self.getSource());
        if (add > 0) self.addSource(add);
    }
}
