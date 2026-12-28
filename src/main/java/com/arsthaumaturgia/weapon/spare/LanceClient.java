package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.client.gen.LanceThornLayer;
import com.arsthaumaturgia.weapon.thrown.FlyingWeapon;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

final class LanceClient {
    private LanceClient() {}

    static void init(IEventBus modBus) {
        boolean lances = LanceContent.REGISTER.on();
        if (lances) modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) ->
                event.registerLayerDefinition(LanceThornRenderer.LAYER, LanceThornLayer::create));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            if (lances) event.registerEntityRenderer(LanceContent.LANCE_THORN.get(), LanceThornRenderer::new);
            event.registerEntityRenderer(LanceContent.CHAKRAM_TRAIL.get(), NoopRenderer::new);
            event.registerEntityRenderer(LanceContent.OLD_SPEAR_THROWN.get(), context -> new FlyingWeapon<>(context, false, 0, 8));
            event.registerEntityRenderer(LanceContent.CHAKRAM_A_THROWN.get(), context -> new FlyingWeapon<>(context, true, 36, 8));
        });
        modBus.addListener((RegisterClientExtensionsEvent event) -> event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity holder, InteractionHand hand, ItemStack stack) {
                // The arm hangs as an empty one does while the ring is away.
                return SpellThrownItem.away(holder, stack) ? HumanoidModel.ArmPose.EMPTY : null;
            }
        }, LanceContent.CHAKRAM_A.get()));
    }
}
