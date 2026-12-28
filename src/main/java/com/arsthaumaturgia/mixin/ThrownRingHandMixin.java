package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.weapon.spare.SpellThrownItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * First person: a hand whose ring is in the air is drawn as an empty one. The hand event can only leave the whole arm out,
 * not draw the bare arm in its place, so the stack is swapped for an empty one here.
 */
@Mixin(ItemInHandRenderer.class)
abstract class ThrownRingHandMixin {
    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack arsThaumaturgia$ringAway(ItemStack stack, AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand) {
        if (!(stack.getItem() instanceof SpellThrownItem)) return stack;
        // The stack drawn runs a few ticks behind the one held, and the ring has to go at once.
        return SpellThrownItem.away(player, stack) || SpellThrownItem.away(player, player.getItemInHand(hand)) ? ItemStack.EMPTY : stack;
    }
}
