package com.arsthaumaturgia.mixin.flail;

import com.arsthaumaturgia.weapon.flail.LoomFlailClient;
import com.fundamentum.flail.FlailsClient;
import com.llamalad7.mixinextras.injector.ModifyReceiver;
import java.util.Map;
import java.util.function.BiConsumer;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The oldest Fundamentum this runs on has no event or switch to leave a flail's strip out, so the Prism Flail is taken off the list here. */
@Mixin(value = FlailsClient.class, remap = false)
abstract class FlailChainMixin {
    @ModifyReceiver(method = "draw", at = @At(value = "INVOKE", target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"), require = 0)
    private static Map<Integer, ?> arsThaumaturgia$ownChain(Map<Integer, ?> shown, BiConsumer<?, ?> each, RenderLevelStageEvent event) {
        return LoomFlailClient.take(shown, event);
    }
}
