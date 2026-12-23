package com.arsthaumaturgia.wand;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.api.wands.WandAccess;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/**
 * Wand rod update callback that converts the player's Ars Nouveau personal Mana into Primal Vis.
 */
public final class ArchwoodWandUpdate implements IWandRodOnUpdate {
    /** Caps of Source Gem, on a wand and on the casting bracelet, charge for less Mana. */
    private static final Set<ResourceLocation> SOURCE_GEM_CAPS = Set.of(ArsThaumaturgia.id("source_gem"), ArsThaumaturgia.id("bracelet_source_gem"));
    private final List<ResourceKey<IAspect>> aspects;
    private final int intervalTicks;
    private final double baseManaPerVis;

    public ArchwoodWandUpdate(List<ResourceKey<IAspect>> aspects, int intervalTicks, double baseManaPerVis) {
        this.aspects = List.copyOf(aspects);
        this.intervalTicks = Math.max(10, intervalTicks);
        this.baseManaPerVis = baseManaPerVis;
    }

    public static ArchwoodWandUpdate singlePrimal(ResourceKey<IAspect> primal) {
        return new ArchwoodWandUpdate(List.of(primal), 40, 110.0);
    }

    public static ArchwoodWandUpdate allPrimals(int intervalTicks) {
        return new ArchwoodWandUpdate(TTAspects.PRIMALS, intervalTicks, 120.0);
    }

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide || player.tickCount % intervalTicks != 0) return;

        IManaCap mana = CapabilityRegistry.getMana(player);
        if (mana == null || mana.getCurrentMana() < baseManaPerVis * 0.5) return;

        ResourceLocation cap = TTWandParts.caps().getKey(WandVisHelper.getParts(wand).cap());
        boolean hasSourceCaps = SOURCE_GEM_CAPS.contains(cap);
        double manaCost = hasSourceCaps ? baseManaPerVis * 0.625 : baseManaPerVis;

        // The emptiest primal first: a spell needs every one of its primals, so filling them in turn leaves it uncastable.
        ResourceKey<IAspect> lowest = null;
        int max = WandVisHelper.getMaxVis(wand);
        int current = max;
        for (ResourceKey<IAspect> aspect : aspects) {
            int held = WandAccess.getVis(wand, aspect);
            if (held < current) {
                lowest = aspect;
                current = held;
            }
        }
        if (lowest == null) return;
        // One step per interval, so Mana drains smoothly. A Mana bar too small for a whole Vis pays for half of one.
        int step = mana.getMaxMana() < manaCost ? 50 : 100;
        if (mana.getCurrentMana() < manaCost * (step / 100.0)) return;
        int add = Math.min(step, max - current);
        mana.removeMana(manaCost * (add / 100.0));
        ItemStack updated = WandAccess.withVis(wand, lowest, current + add);
        wand.applyComponents(updated.getComponents());
    }
}
