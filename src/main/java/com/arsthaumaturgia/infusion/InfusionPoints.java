package com.arsthaumaturgia.infusion;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import net.minecraft.world.item.ItemStack;

/** Lets the Infusion Matrix say how many aspect points the running craft uses up, besides its catalyst. */
public interface InfusionPoints {
    int arsThaumaturgia$pointsUsed();

    /** Aspect points in the whole stack. */
    static int of(ItemStack stack) {
        return stack.isEmpty() ? 0 : AspectIndexAccess.of(stack).totalAmount() * stack.getCount();
    }

    /** Aspect points lost when one of these is used up in a craft; a container that comes back does not count. */
    static int used(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int points = of(stack.copyWithCount(1));
        return stack.hasCraftingRemainingItem() ? Math.max(0, points - of(stack.getCraftingRemainingItem())) : points;
    }
}
