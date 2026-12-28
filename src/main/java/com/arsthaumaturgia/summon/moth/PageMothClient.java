package com.arsthaumaturgia.summon.moth;

import com.arsthaumaturgia.summon.SummonRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;

final class PageMothClient {
    private PageMothClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(PageMothContent.FAMILIAR_MOTH.get(), context ->
                        new SummonRenderer<>(context, new MothModel(), 1, 1.1F)));
    }

    /** Leans into climbs and turns, and holds its back still under a rider. */
    private static class MothModel extends SummonRenderer.Model<PageMoth> {
        /** The height of the body, in pixels, at which the saddle meets the seat. */
        private static final float SADDLE = 21;

        MothModel() {
            super("familiar_manuscript_moth", 30);
        }

        @Override
        public void setCustomAnimations(PageMoth moth, long id, AnimationState<PageMoth> state) {
            super.setCustomAnimations(moth, id, state);
            hideFeelers(moth);
            var root = getAnimationProcessor().getBone("root");
            var body = getAnimationProcessor().getBone("body");
            if (root == null || body == null || moth.deathTime > 0) return;
            if (moth.isVehicle()) root.setPosY(SADDLE);
            body.setRotX(body.getRotX() + moth.nose(state.getPartialTick()) * Mth.DEG_TO_RAD);
            body.setRotZ(body.getRotZ() - moth.bank(state.getPartialTick()) * Mth.DEG_TO_RAD);
        }

        /** The feelers would stand across the view of a rider in first person. Set every frame, since all moths share the bones. */
        private void hideFeelers(PageMoth moth) {
            var mc = Minecraft.getInstance();
            boolean hide = mc.player != null && moth.hasPassenger(mc.player) && mc.options.getCameraType().isFirstPerson();
            for (String name : new String[] {"antL", "antR"}) {
                var bone = getAnimationProcessor().getBone(name);
                if (bone != null) bone.setHidden(hide);
            }
        }
    }

    /** The jump key lifts the moth. */
    static boolean wantsUp(Player rider) {
        return rider instanceof LocalPlayer local && local.input.jumping;
    }
}
