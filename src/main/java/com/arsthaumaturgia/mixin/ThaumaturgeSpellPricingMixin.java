package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATEvents;
import com.arsthaumaturgia.critter.CritterEvents;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellSummary;
import com.leclowndu93150.thaumaturge.api.wands.WandAccess;
import com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting;
import com.leclowndu93150.thaumaturge.content.wands.WandEconomy;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(value = SpellCasting.class, remap = false)
abstract class ThaumaturgeSpellPricingMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/spell/casting/SpellCasting;affordable("
                    + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;"
                    + "Lcom/leclowndu93150/thaumaturge/api/spell/SpellSummary;F)Z"))
    private static boolean arsThaumaturgia$deferAdjustedVisPricing(Player player, ItemStack wand, SpellSummary summary,
            float multiplier, Operation<Boolean> original, @Local(argsOnly = true, ordinal = 1) ItemStack focus,
            @Local Spell spell) {
        // This early check uses the raw summary. The server still requires payment after the Pre event.
        return ATEvents.usesAdjustedVisPricing(player, focus, spell) || original.call(player, wand, summary, multiplier);
    }

    // Thaumaturge 1.1 pays inside cast. Since 1.2 cast calls pay instead, so only one of these two hooks ever applies.
    @WrapOperation(method = "cast", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/wands/WandVisHelper;payCosts("
                    + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;"
                    + "Ljava/util/Map;ZZ)Z"))
    private static boolean arsThaumaturgia$noteVisPaid(ItemStack wand, Player player, Map<ResourceKey<IAspect>, Integer> costs,
            boolean doit, boolean crafting, Operation<Boolean> original,
            @Local(argsOnly = true, ordinal = 1) ItemStack focus, @Local(argsOnly = true) Spell spell) {
        costs = ATEvents.siphonFloor(player, wand, focus, spell, costs);
        int before = arsThaumaturgia$stored(wand);
        return arsThaumaturgia$record(player, wand, before, original.call(wand, player, costs, doit, crafting));
    }

    @WrapOperation(method = "cast", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/spell/casting/SpellCasting;pay("
                    + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Ljava/util/Map;Z)Z"))
    private static boolean arsThaumaturgia$noteVisPaidSince12(Player player, ItemStack wand, Map<ResourceKey<IAspect>, Integer> costs,
            boolean doit, Operation<Boolean> original,
            @Local(argsOnly = true, ordinal = 1) ItemStack focus, @Local(argsOnly = true) Spell spell) {
        costs = ATEvents.siphonFloor(player, wand, focus, spell, costs);
        int before = arsThaumaturgia$stored(wand);
        return arsThaumaturgia$record(player, wand, before, original.call(player, wand, costs, doit));
    }

    private static boolean arsThaumaturgia$record(Player player, ItemStack wand, int before, boolean paid) {
        if (paid) {
            int spent = before - arsThaumaturgia$stored(wand);
            ATEvents.noteVisPaid(player, spent);
            CritterEvents.onThaumVisPaid(player, spent / (float) WandEconomy.CENTIVIS_PER_VIS);
        }
        return paid;
    }

    private static int arsThaumaturgia$stored(ItemStack wand) {
        return WandAccess.getAllVis(wand).centivis().values().stream().mapToInt(Integer::intValue).sum();
    }
}
