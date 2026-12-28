package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.infusion.InfusionPoints;
import com.arsthaumaturgia.infusion.InfusionSource;
import com.arsthaumaturgia.summon.rings.InfusionRingsTile;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionCraftJob;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionInput;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipeMatcher;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Infusion recipes can cost Ars Nouveau Source (data table {@code ars_thaumaturgia/infusion_source}). The cost is set
 * when the craft starts and drawn from nearby Source Jars a chunk per craft cycle. A cycle that cannot draw its chunk
 * stalls the craft and costs stability, the same as a cycle that cannot find its Essentia.
 */
@Mixin(value = BlockEntityInfusionMatrix.class, remap = false)
abstract class InfusionSourceMixin implements InfusionPoints {
    @Unique private static final String ARS_THAUMATURGIA$TAG = "ArsThaumaturgiaSource";
    @Unique private static final float ARS_THAUMATURGIA$SHORT_PENALTY = 0.25F;

    @Shadow private float stability;
    @Shadow private InfusionCraftJob job;

    @Unique private int arsThaumaturgia$sourceOwed;
    @Unique private int arsThaumaturgia$sourceTotal;
    @Unique private boolean arsThaumaturgia$sourceShort;
    @Unique private ResourceLocation arsThaumaturgia$pendingRecipe;
    @Unique private int arsThaumaturgia$pendingPoints;
    @Unique private int arsThaumaturgia$points;
    @Unique private boolean arsThaumaturgia$failed;

    @Unique
    private BlockEntityInfusionMatrix arsThaumaturgia$self() {
        return (BlockEntityInfusionMatrix) (Object) this;
    }

    @WrapOperation(method = "tryStartCraft", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/infusion/InfusionRecipeMatcher;find(Lnet/minecraft/server/level/ServerLevel;"
                    + "Lnet/minecraft/world/entity/player/Player;Lcom/leclowndu93150/thaumaturge/content/infusion/InfusionInput;)"
                    + "Lcom/leclowndu93150/thaumaturge/content/infusion/InfusionRecipeMatcher$Match;"))
    private InfusionRecipeMatcher.Match arsThaumaturgia$captureRecipe(ServerLevel level, Player player, InfusionInput input,
            Operation<InfusionRecipeMatcher.Match> original) {
        InfusionRecipeMatcher.Match match = original.call(level, player, input);
        arsThaumaturgia$pendingRecipe = match != null && !match.locked() ? match.holder().id() : null;
        arsThaumaturgia$pendingPoints = 0;
        if (arsThaumaturgia$pendingRecipe != null) {
            int points = 0;
            List<ItemStack> components = match.recipe().jobComponents(input);
            if (components != null) {
                for (ItemStack component : components) points += InfusionPoints.used(component);
            }
            arsThaumaturgia$pendingPoints = points;
        }
        return match;
    }

    @Override
    public int arsThaumaturgia$pointsUsed() {
        return arsThaumaturgia$points;
    }

    @Inject(method = "tryStartCraft", at = @At("RETURN"))
    private void arsThaumaturgia$assignSourceCost(ServerLevel level, Player player, CallbackInfoReturnable<Boolean> cir) {
        ResourceLocation recipe = arsThaumaturgia$pendingRecipe;
        arsThaumaturgia$pendingRecipe = null;
        if (!Boolean.TRUE.equals(cir.getReturnValue())) {
            return;
        }
        int cost = recipe == null ? 0 : InfusionSource.costFor(level, arsThaumaturgia$self().getBlockPos(), player, recipe);
        arsThaumaturgia$sourceOwed = cost;
        arsThaumaturgia$sourceTotal = cost;
        arsThaumaturgia$sourceShort = false;
        // the job holds what the altar really charges, less than the recipe asks when the pillars make it cheaper
        arsThaumaturgia$points = arsThaumaturgia$pendingPoints + (job == null ? 0 : job.essentia().totalAmount());
        if (job != null) InfusionRingsTile.started(level, arsThaumaturgia$self().getBlockPos(), player, job.essentia(), cost);
    }

    /** Draws this cycle's Source. False when the craft must stall this cycle. */
    @Unique
    private boolean arsThaumaturgia$paySource(ServerLevel level) {
        if (arsThaumaturgia$sourceOwed <= 0 || !InfusionSource.enabled()) {
            arsThaumaturgia$sourceOwed = 0;
            arsThaumaturgia$sourceShort = false;
            return true;
        }
        int chunk = InfusionSource.chunk(arsThaumaturgia$sourceTotal, arsThaumaturgia$sourceOwed);
        if (InfusionSource.take(level, arsThaumaturgia$self().getBlockPos(), chunk)) {
            arsThaumaturgia$sourceOwed -= chunk;
            arsThaumaturgia$sourceShort = false;
            return true;
        }
        arsThaumaturgia$sourceShort = true;
        stability -= ARS_THAUMATURGIA$SHORT_PENALTY;
        return false;
    }

    @WrapOperation(method = "craftCycle", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/infusion/BlockEntityInfusionMatrix;drainEssentiaCycle(Lnet/minecraft/server/level/ServerLevel;I)V"))
    private void arsThaumaturgia$sourceBeforeEssentia(BlockEntityInfusionMatrix self, ServerLevel level, int countDelay, Operation<Void> original) {
        if (arsThaumaturgia$paySource(level)) {
            original.call(self, level, countDelay);
        }
    }

    @WrapOperation(method = "craftCycle", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/infusion/BlockEntityInfusionMatrix;pullIngredientCycle(Lnet/minecraft/server/level/ServerLevel;"
                    + "Lcom/leclowndu93150/thaumaturge/content/infusion/MatrixEnvironment;)V"))
    private void arsThaumaturgia$sourceBeforeIngredients(BlockEntityInfusionMatrix self, ServerLevel level, MatrixEnvironment env, Operation<Void> original) {
        if (arsThaumaturgia$paySource(level)) {
            original.call(self, level, env);
        }
    }

    @WrapOperation(method = "craftCycle", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/infusion/BlockEntityInfusionMatrix;finishCraft(Lnet/minecraft/server/level/ServerLevel;)V"))
    private void arsThaumaturgia$sourceBeforeFinish(BlockEntityInfusionMatrix self, ServerLevel level, Operation<Void> original) {
        if (arsThaumaturgia$paySource(level) && arsThaumaturgia$sourceOwed <= 0) {
            arsThaumaturgia$failed = false;
            original.call(self, level);
            if (!arsThaumaturgia$failed) InfusionRingsTile.finished(level, self.getBlockPos());
        }
    }

    @Inject(method = "failCraft", at = @At("HEAD"))
    private void arsThaumaturgia$clearOnFail(ServerLevel level, CallbackInfo ci) {
        arsThaumaturgia$sourceOwed = 0;
        arsThaumaturgia$sourceTotal = 0;
        arsThaumaturgia$sourceShort = false;
        arsThaumaturgia$failed = true;
        InfusionRingsTile.failed(level, arsThaumaturgia$self().getBlockPos());
    }

    @Inject(method = "readout", at = @At("RETURN"), cancellable = true)
    private void arsThaumaturgia$sourceReadout(CallbackInfoReturnable<List<Component>> cir) {
        if (!arsThaumaturgia$self().isCrafting() || arsThaumaturgia$sourceOwed <= 0) {
            return;
        }
        List<Component> lines = new ArrayList<>(cir.getReturnValue());
        lines.add(Component.translatable("gui.ars_thaumaturgia.infusion.source_owed",
                arsThaumaturgia$sourceTotal - arsThaumaturgia$sourceOwed, arsThaumaturgia$sourceTotal)
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        if (arsThaumaturgia$sourceShort) {
            lines.add(Component.translatable("gui.ars_thaumaturgia.infusion.source_short")
                    .withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        }
        cir.setReturnValue(lines);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void arsThaumaturgia$saveSource(CompoundTag output, HolderLookup.Provider registries, CallbackInfo ci) {
        if (arsThaumaturgia$sourceTotal > 0 || arsThaumaturgia$points > 0) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Owed", arsThaumaturgia$sourceOwed);
            tag.putInt("Total", arsThaumaturgia$sourceTotal);
            tag.putBoolean("Short", arsThaumaturgia$sourceShort);
            tag.putInt("Points", arsThaumaturgia$points);
            output.put(ARS_THAUMATURGIA$TAG, tag);
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void arsThaumaturgia$loadSource(CompoundTag input, HolderLookup.Provider registries, CallbackInfo ci) {
        CompoundTag tag = input.getCompound(ARS_THAUMATURGIA$TAG);
        arsThaumaturgia$sourceOwed = tag.getInt("Owed");
        arsThaumaturgia$sourceTotal = tag.getInt("Total");
        arsThaumaturgia$sourceShort = tag.getBoolean("Short");
        arsThaumaturgia$points = tag.getInt("Points");
    }
}
