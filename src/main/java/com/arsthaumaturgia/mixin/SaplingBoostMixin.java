package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.block.SaplingBoost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Saplings next to boosting soil (Thaumic Tinkerer's Infused Farmland by default) get extra growth chances. */
@Mixin(value = SaplingBlock.class, remap = false)
abstract class SaplingBoostMixin {
    @Shadow
    public abstract void advanceTree(ServerLevel level, BlockPos pos, BlockState state, RandomSource random);

    @Inject(method = "randomTick", at = @At("TAIL"), require = 0)
    private void arsThaumaturgia$boost(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!SaplingBoost.extraGrowth(level, pos, random)) return;
        BlockState now = level.getBlockState(pos);
        if (now.getBlock() == state.getBlock()) advanceTree(level, pos, now, random);
    }
}
