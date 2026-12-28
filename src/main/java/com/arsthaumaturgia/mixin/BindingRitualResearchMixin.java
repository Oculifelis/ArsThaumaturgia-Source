package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.critter.FamiliarBinding;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.ritual.RitualBinding;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Mixin(value = RitualBinding.class, remap = false)
abstract class BindingRitualResearchMixin extends AbstractRitual {
    @Unique private static final String arsThaumaturgia$WISP_ALLOWED = "ars_thaumaturgia:wisp_binding_allowed";
    @Unique private static final String arsThaumaturgia$PECH_ALLOWED = "ars_thaumaturgia:pech_binding_allowed";
    @Unique private boolean arsThaumaturgia$wispAllowed;
    @Unique private boolean arsThaumaturgia$pechAllowed;

    @Override
    public void onStart(Player player) {
        super.onStart(player);
        arsThaumaturgia$wispAllowed = FamiliarBinding.allowed(getWorld(), player, FamiliarBinding.WISP);
        arsThaumaturgia$pechAllowed = FamiliarBinding.allowed(getWorld(), player, FamiliarBinding.PECH);
    }

    @Override
    public void write(HolderLookup.Provider registries, CompoundTag tag) {
        super.write(registries, tag);
        tag.putBoolean(arsThaumaturgia$WISP_ALLOWED, arsThaumaturgia$wispAllowed);
        tag.putBoolean(arsThaumaturgia$PECH_ALLOWED, arsThaumaturgia$pechAllowed);
    }

    @Override
    public void read(HolderLookup.Provider registries, CompoundTag tag) {
        super.read(registries, tag);
        arsThaumaturgia$wispAllowed = tag.getBoolean(arsThaumaturgia$WISP_ALLOWED);
        arsThaumaturgia$pechAllowed = tag.getBoolean(arsThaumaturgia$PECH_ALLOWED);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"))
    private boolean arsThaumaturgia$requireFamiliarResearch(Predicate<?> predicate, Object entity, Operation<Boolean> original) {
        var chapter = entity instanceof Entity creature ? FamiliarBinding.chapter(creature) : null;
        boolean allowed = chapter == null || !ATResearchGate.isEnabled()
                || (chapter.equals(FamiliarBinding.WISP) ? arsThaumaturgia$wispAllowed : arsThaumaturgia$pechAllowed);
        return allowed && original.call(predicate, entity);
    }
}
