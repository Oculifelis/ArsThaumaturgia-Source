package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.weapon.spare.SpellThrownItem;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Third person: a hand whose ring is in the air is drawn as an empty one. No event reaches an item in a third person hand. */
@Mixin(ItemInHandLayer.class)
abstract class ThrownRingBodyMixin {
    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack arsThaumaturgia$ringAway(ItemStack stack, LivingEntity holder) {
        return SpellThrownItem.away(holder, stack) ? ItemStack.EMPTY : stack;
    }
}
