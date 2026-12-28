package com.arsthaumaturgia.mixin.serpent;

import com.arsthaumaturgia.boss.serpent.SerpentCall;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.entity.WildenChimera;
import com.hollingsworth.arsnouveau.common.ritual.RitualWildenSummoning;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Summon Wilden ritual only knows its three Wilden parts and its own boss, and has no event for either. This lets it burn four
 * Vis Crystals in their place and brings the Root Serpent for them. Every other offering goes on as Ars Nouveau made it.
 */
@Mixin(value = RitualWildenSummoning.class, remap = false)
abstract class SerpentCallMixin extends AbstractRitual {
    @Inject(method = "canConsumeItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void arsThaumaturgia$takeCrystals(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (SerpentCall.takes(getConsumedItems(), stack)) cir.setReturnValue(true);
        else if (SerpentCall.begun(getConsumedItems())) cir.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void arsThaumaturgia$callSerpent(CallbackInfo ci) {
        Level world = getWorld();
        if (world == null || getPos() == null || !SerpentCall.complete(getConsumedItems())) return;
        ci.cancel();
        WildenChimera.spawnPhaseParticles(getPos().above(), world, 1);
        if (world.getGameTime() % 20 != 0) return;
        incrementProgress();
        // The same wait as for the Wilden Chimera.
        if (!(world instanceof ServerLevel server) || getProgress() < 8) return;
        if (server.getDifficulty() == Difficulty.PEACEFUL) {
            // The crystals are already burnt, so the ritual waits for another difficulty.
            Component wait = Component.translatable("message.ars_thaumaturgia.summoning.peaceful");
            server.getEntitiesOfClass(Player.class, new AABB(getPos()).inflate(8)).forEach(p -> p.displayClientMessage(wait, true));
            return;
        }
        if (SerpentCall.summon(server, getPos(), rand) == null) {
            Component wait = Component.translatable("message.ars_thaumaturgia.serpent_no_room");
            server.getEntitiesOfClass(Player.class, new AABB(getPos()).inflate(8)).forEach(p -> p.displayClientMessage(wait, true));
            return;
        }
        setFinished();
    }
}
