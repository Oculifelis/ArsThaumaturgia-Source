package com.arsthaumaturgia.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Infused Grain grows from its block entity without a crop event, so this fires the one an Agronomic Sourcelink needs. */
@Pseudo
@Mixin(targets = "com.thaumaturgictinkerer.crops.InfusedGrainBlockEntity", remap = false)
public abstract class InfusedGrainMixin {
    @Inject(method = "serverTick", at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
            require = 0)
    private static void ars_thaumaturgia$cropGrown(Level level, BlockPos pos, BlockState state, @Coerce BlockEntity grain, CallbackInfo ci) {
        if (!com.arsthaumaturgia.compat.OptionalCompat.active(com.arsthaumaturgia.compat.OptionalCompat.TINKERER)) return;
        // The event takes the state from before the growth and reads the grown one from the level itself.
        if (level.getBlockState(pos) != state) CommonHooks.fireCropGrowPost(level, pos, state);
    }
}
