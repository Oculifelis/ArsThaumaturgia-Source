package com.arsthaumaturgia.weapon.flail;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a held weapon's handle was really drawn, for the chains and cords that hang from it. The handle's model notes its
 * place as it is drawn, so a pose from another mod counts too.
 */
public final class HeldFrames {
    /** The game draws the hand with this field of view, whatever the world's is. */
    private static final double HAND_FOV = 70;

    /** A drawn handle. Points on it are in model pixels. */
    public static final class Frame {
        private final Matrix4f model;
        private final double wide;
        private final Quaternionf view;
        public final boolean firstPerson;

        private Frame(Matrix4f model, Quaternionf view, double wide, boolean firstPerson) {
            this.model = model;
            this.view = view;
            this.wide = wide;
            this.firstPerson = firstPerson;
        }

        /** The place of a model point seen from the camera, in the world's directions. */
        public Vec3 at(double x, double y, double z) {
            Vector3f p = model.transformPosition((float) (x / 16 - 0.5), (float) (y / 16 - 0.5), (float) (z / 16 - 0.5), new Vector3f());
            if (firstPerson) {
                p.mul((float) wide, (float) wide, 1);
                view.transform(p);
            }
            return new Vec3(p.x, p.y, p.z);
        }

        /** The unit direction of a model direction. */
        public Vec3 way(double x, double y, double z) {
            Vector3f d = model.transformDirection((float) x, (float) y, (float) z, new Vector3f());
            if (firstPerson) view.transform(d);
            return new Vec3(d.x, d.y, d.z).normalize();
        }
    }

    private static final Map<Integer, Matrix4f> THIRD = new HashMap<>();
    private static @Nullable Matrix4f first;
    private static @Nullable Player drawing;
    private static boolean listening;
    private static double worldFov = HAND_FOV;

    private HeldFrames() {}

    /** Notes the handles of these items. */
    public static void watch(IEventBus modBus, IEventBus gameBus, ResourceLocation... items) {
        init(gameBus);
        modBus.addListener((ModelEvent.ModifyBakingResult event) -> {
            for (ResourceLocation item : items) {
                event.getModels().computeIfPresent(ModelResourceLocation.inventory(item), (id, model) -> new Noted(model));
            }
        });
    }

    private static void init(IEventBus gameBus) {
        if (listening) return;
        listening = true;
        gameBus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            THIRD.clear();
            first = null;
        });
        gameBus.addListener((RenderPlayerEvent.Pre event) -> drawing = event.getEntity());
        gameBus.addListener((RenderPlayerEvent.Post event) -> drawing = null);
        gameBus.addListener((ViewportEvent.ComputeFov event) -> {
            if (event.usedConfiguredFov()) worldFov = event.getFOV();
        });
    }

    public static boolean firstPerson(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    /** The player's main hand handle in this frame, or null when it was not drawn. */
    public static @Nullable Frame of(Player player, Camera camera) {
        boolean own = firstPerson(player);
        Matrix4f model = own ? first : THIRD.get(player.getId());
        if (model == null) return null;
        double wide = Math.tan(Math.toRadians(worldFov / 2)) / Math.tan(Math.toRadians(HAND_FOV / 2));
        return new Frame(model, new Quaternionf(camera.rotation()), wide, own);
    }

    private static void note(ItemDisplayContext context, Matrix4f pose) {
        Minecraft mc = Minecraft.getInstance();
        boolean right = context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        if (context.firstPerson()) {
            if (mc.player == null || right != (mc.player.getMainArm() == HumanoidArm.RIGHT)) return;
            // The hand is drawn after the world, so the next frame uses this one, turned with the view.
            Quaternionf back = mc.gameRenderer.getMainCamera().rotation().conjugate(new Quaternionf());
            first = new Matrix4f().rotation(back).mul(pose);
        } else if (drawing != null && right == (drawing.getMainArm() == HumanoidArm.RIGHT)) {
            THIRD.put(drawing.getId(), new Matrix4f(pose));
        }
    }

    private static final class Noted extends BakedModelWrapper<BakedModel> {
        Noted(BakedModel model) {
            super(model);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            BakedModel out = super.applyTransform(context, pose, leftHand);
            if (context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
                note(context, pose.last().pose());
            }
            return out;
        }
    }
}
