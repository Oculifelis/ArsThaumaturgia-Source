package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.block.ArsBlockHooks;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With Thaumic Tinkerer installed, a Containment Jar fed Source yields its mob's Soul Aspects. */
@Mixin(value = MobJarTile.class, remap = false)
abstract class SoulSiphonMixin {
    @Inject(method = "tick", at = @At("TAIL"), require = 0)
    private void arsThaumaturgia$siphon(CallbackInfo ci) {
        ArsBlockHooks.mobJarTick((MobJarTile) (Object) this);
    }
}
