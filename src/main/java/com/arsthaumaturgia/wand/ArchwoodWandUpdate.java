package com.arsthaumaturgia.wand;

import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.api.wands.WandAccess;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Wand rod update callback that converts the player's Ars Nouveau personal Mana into Primal Vis.
 */
public final class ArchwoodWandUpdate implements IWandRodOnUpdate {
    private final List<ResourceKey<IAspect>> aspects;
    private final int maxCentivis;
    private final int intervalTicks;
    private final double baseManaPerVis;

    public ArchwoodWandUpdate(List<ResourceKey<IAspect>> aspects, int capacityVis, int intervalTicks, double baseManaPerVis) {
        this.aspects = List.copyOf(aspects);
        this.maxCentivis = capacityVis * 100;
        this.intervalTicks = Math.max(10, intervalTicks);
        this.baseManaPerVis = baseManaPerVis;
    }

    public static ArchwoodWandUpdate singlePrimal(ResourceKey<IAspect> primal, int capacityVis) {
        return new ArchwoodWandUpdate(List.of(primal), capacityVis, 40, 110.0);
    }

    public static ArchwoodWandUpdate allPrimals(int capacityVis, int intervalTicks) {
        return new ArchwoodWandUpdate(TTAspects.PRIMALS, capacityVis, intervalTicks, 120.0);
    }

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide || player.tickCount % intervalTicks != 0) return;

        IManaCap mana = CapabilityRegistry.getMana(player);
        if (mana == null || mana.getCurrentMana() < baseManaPerVis * 0.5) return;

        boolean hasSourceCaps = WandVisHelper.getParts(wand).cap() == ATRegistry.CAP_SOURCE_GEM.get();
        double manaCost = hasSourceCaps ? baseManaPerVis * 0.625 : baseManaPerVis;

        for (ResourceKey<IAspect> aspect : aspects) {
            int current = WandAccess.getVis(wand, aspect);
            if (current < maxCentivis && mana.getCurrentMana() >= manaCost) {
                int add = Math.min(100, maxCentivis - current);
                double scaledCost = manaCost * (add / 100.0);
                if (mana.getCurrentMana() >= scaledCost) {
                    mana.removeMana(scaledCost);
                    ItemStack updated = WandAccess.withVis(wand, aspect, current + add);
                    wand.applyComponents(updated.getComponents());
                    return; // Recharge one primal step per interval so Mana drains smoothly.
                }
            }
        }
    }
}
