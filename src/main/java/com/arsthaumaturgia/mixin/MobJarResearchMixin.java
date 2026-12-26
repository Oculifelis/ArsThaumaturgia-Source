package com.arsthaumaturgia.mixin;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.data.ATCritterTables;
import com.hollingsworth.arsnouveau.common.items.MobJarItem;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
abstract class MobJarResearchMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void arsThaumaturgia$requireCritterJarResearch(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> info) {
        if (!ATFeatures.CRITTERS.on() || !((Object) this instanceof MobJarItem) || context.getLevel().isClientSide() || !ATResearchGate.isEnabled()) return;
        var data = context.getItemInHand().get(DataComponentRegistry.MOB_JAR.get());
        if (data == null || data.entityTag().isEmpty()) return;
        ResourceLocation entity = ResourceLocation.tryParse(data.entityTag().get().getString("id"));
        if (entity == null || ATCritterTables.mobJar(entity) == null) return;
        ResourceLocation research = ArsThaumaturgia.id("critter_jars");
        Player player = context.getPlayer();
        if (player != null && ATResearchGate.hasCompletedResearch(player, research)) return;
        if (player != null) ATResearchGate.showRequired(player, research);
        info.setReturnValue(InteractionResult.FAIL);
    }
}
