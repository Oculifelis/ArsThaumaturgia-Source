package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.compat.ATEvents;
import com.arsthaumaturgia.spell.SourceBloomBehavior;
import com.arsthaumaturgia.spell.SourceFocusCasts;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellEngine;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.List;

@Mixin(value = SpellEngine.class, remap = false)
abstract class ThaumaturgeSpellEngineMixin {
    private static final String EXECUTE_ARGS = "execute(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lnet/minecraft/world/item/ItemStack;Lcom/leclowndu93150/thaumaturge/api/spell/Spell;Ljava/util/List;F";

    @WrapOperation(method = { EXECUTE_ARGS + ")V", EXECUTE_ARGS + "Lnet/minecraft/world/InteractionHand;)V" },
            at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/spell/engine/SpellEngine;runNode("
                    + "Lcom/leclowndu93150/thaumaturge/content/spell/engine/CastRun;"
                    + "Lcom/leclowndu93150/thaumaturge/api/spell/SpellNode;Ljava/util/List;"
                    + "Lcom/leclowndu93150/thaumaturge/api/spell/cast/SpellState;)V"))
    private static void arsThaumaturgia$captureCast(@Coerce Object run, SpellNode node, List<SpellTarget> targets,
            SpellState state, Operation<Void> original, @Local(argsOnly = true) LivingEntity caster,
            @Local(argsOnly = true) ItemStack focus, @Local(argsOnly = true) Spell spell) {
        if (caster.level() instanceof ServerLevel level) {
            ATEvents.commitThaumCast(caster, focus, spell);
            int paid = ATEvents.takeVisPaid(caster);
            if (SourceBloomBehavior.has(spell) || ATEvents.hasSiphon(focus)) {
                SourceFocusCasts.fundReturn(level, ((CastRunAccessor) run).arsThaumaturgia$getCastId(), SourceBloomBehavior.sourceFor(paid));
            }
            SourceFocusCasts.capture(level, ((CastRunAccessor) run).arsThaumaturgia$getCastId(), focus, spell);
            if (com.arsthaumaturgia.spell.GlyphEchoBehavior.has(spell)) {
                com.arsthaumaturgia.spell.GlyphEchoBehavior.markCast(level, ((CastRunAccessor) run).arsThaumaturgia$getCastId());
            }
        }
        original.call(run, node, targets, state);
    }
}
