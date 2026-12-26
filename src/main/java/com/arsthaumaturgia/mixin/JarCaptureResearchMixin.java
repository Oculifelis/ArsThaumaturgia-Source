package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.critter.JarResearch;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.ritual.RitualMobCapture;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RitualMobCapture.class, remap = false)
abstract class JarCaptureResearchMixin extends AbstractRitual {
    @Unique private static final String arsThaumaturgia$REFUSED = "ars_thaumaturgia:critter_capture_refused";
    @Unique private boolean arsThaumaturgia$refused;

    @Override
    public void onStart(Player player) {
        super.onStart(player);
        arsThaumaturgia$refused = !JarResearch.startCapture(getWorld(), getPos(), player);
    }

    @Override
    public void write(HolderLookup.Provider registries, CompoundTag tag) {
        super.write(registries, tag);
        tag.putBoolean(arsThaumaturgia$REFUSED, arsThaumaturgia$refused);
    }

    @Override
    public void read(HolderLookup.Provider registries, CompoundTag tag) {
        super.read(registries, tag);
        arsThaumaturgia$refused = tag.getBoolean(arsThaumaturgia$REFUSED);
    }

    @Inject(method = "canJar", at = @At("HEAD"), cancellable = true, require = 0)
    private void arsThaumaturgia$requireCritterJarResearch(Entity entity, CallbackInfoReturnable<Boolean> info) {
        if (arsThaumaturgia$refused && JarResearch.covers(entity.getType())) info.setReturnValue(false);
    }
}
