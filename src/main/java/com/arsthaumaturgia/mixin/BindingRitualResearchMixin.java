package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.ritual.RitualBinding;
import com.leclowndu93150.thaumaturge.content.entity.WispEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Mixin(value = RitualBinding.class, remap = false)
abstract class BindingRitualResearchMixin extends AbstractRitual {
    @Unique private static final String arsThaumaturgia$WISP_ALLOWED = "ars_thaumaturgia:wisp_binding_allowed";
    @Unique private boolean arsThaumaturgia$wispAllowed;

    @Override
    public void onStart(Player player) {
        super.onStart(player);
        ResourceLocation research = ArsThaumaturgia.id("familiar_wisp");
        arsThaumaturgia$wispAllowed = player != null && ATResearchGate.hasCompletedResearch(player, research);
    }

    @Override
    public void write(HolderLookup.Provider registries, CompoundTag tag) {
        super.write(registries, tag);
        tag.putBoolean(arsThaumaturgia$WISP_ALLOWED, arsThaumaturgia$wispAllowed);
    }

    @Override
    public void read(HolderLookup.Provider registries, CompoundTag tag) {
        super.read(registries, tag);
        arsThaumaturgia$wispAllowed = tag.getBoolean(arsThaumaturgia$WISP_ALLOWED);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"))
    private boolean arsThaumaturgia$requireWispResearch(Predicate<?> predicate, Object entity, Operation<Boolean> original) {
        return (!(entity instanceof WispEntity) || arsThaumaturgia$wispAllowed || !ATResearchGate.isEnabled())
                && original.call(predicate, entity);
    }
}
