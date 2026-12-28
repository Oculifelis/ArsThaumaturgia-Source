package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.block.SourceStabilizerPylonBlockEntity;
import com.arsthaumaturgia.config.ATFeatures;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = BlockEntityInfusionMatrix.class, remap = false)
abstract class InfusionSurgeMixin {
    @WrapOperation(method = "craftCycle", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/infusion/InstabilityEvents;"
                    + "trigger(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Ljava/util/List;F)V"))
    private void arsThaumaturgia$absorbSurge(ServerLevel level, BlockPos matrix, List<BlockPos> pedestals, float stability,
            Operation<Void> original, @Local boolean catalystPresent) {
        if (!ATFeatures.MACHINES.on() || !catalystPresent || !SourceStabilizerPylonBlockEntity.absorbSurge(level, matrix)) {
            original.call(level, matrix, pedestals, stability);
        }
    }
}
