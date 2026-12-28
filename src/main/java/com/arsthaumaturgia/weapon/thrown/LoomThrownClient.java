package com.arsthaumaturgia.weapon.thrown;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.weapon.flail.HeldFrames;
import com.arsthaumaturgia.weapon.flail.LinkFrames;
import com.arsthaumaturgia.weapon.flail.LinkModels;
import com.arsthaumaturgia.weapon.whip.CordBlocks;
import com.arsthaumaturgia.weapon.whip.CordRest;
import com.arsthaumaturgia.weapon.whip.HeldCord;
import com.fundamentum.whip.WhipVec;
import com.fundamentum.whip.Whips;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

final class LoomThrownClient {
    private static final ModelResourceLocation THREAD_A = ModelResourceLocation.standalone(ArsThaumaturgia.id("item/weavers_shuttle_thread"));
    private static final ModelResourceLocation THREAD_B = ModelResourceLocation.standalone(ArsThaumaturgia.id("item/weavers_shuttle_thread_b"));
    private static final int SEGMENTS = 24;
    /** How much longer the thread is than the gap it crosses, on the way out and as it is pulled home. */
    private static final double SLACK = 1.1, PULLED = 1.03;
    /** One piece of thread is this long. */
    private static final double PIECE = 3 / 16.0 * FlyingWeapon.SIZE;
    private static final double KEEP = 0.97, STIFFNESS = 0.1, JUMP = 8;
    private static final int UNSEEN = 20;

    private static final class Thread {
        final WeaversShuttle shuttle;
        final HeldCord cord;
        int unseen;

        Thread(WeaversShuttle shuttle, WhipVec hand, WhipVec ring) {
            this.shuttle = shuttle;
            WhipVec[] at = new WhipVec[SEGMENTS + 1];
            for (int i = 0; i <= SEGMENTS; i++) at[i] = hand.lerp(ring, i / (double) SEGMENTS);
            cord = new HeldCord(at, hand.distanceTo(ring) * SLACK / SEGMENTS, STIFFNESS, KEEP);
        }
    }

    private static final Map<Integer, Thread> THREADS = new HashMap<>();
    /** The use button was let go since the last click, so holding it after a throw does not call the shuttle straight back. */
    private static boolean released = true;
    /** The press that called the shuttle is still down. It does nothing more, or it would throw the shuttle straight out again. */
    private static boolean calling;

    private LoomThrownClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(LoomThrownContent.SHUTTLE_ENTITY.get(), ShuttleRenderer::new));
        modBus.addListener((ModelEvent.RegisterAdditional event) -> {
            event.register(THREAD_A);
            event.register(THREAD_B);
        });
        gameBus.addListener(LoomThrownClient::tick);
        gameBus.addListener(LoomThrownClient::use);
    }

    /** A new press of the use button with an empty hand calls the shuttle back. */
    private static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (calling) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        boolean pressed = released;
        released = false;
        Player player = Minecraft.getInstance().player;
        var connection = Minecraft.getInstance().getConnection();
        if (!pressed || player == null || connection == null || !player.getMainHandItem().isEmpty()) return;
        if (!connection.hasChannel(ShuttleCallPayload.TYPE)) return;
        // The server looks for the shuttle, because a client may not know one that lies far off.
        PacketDistributor.sendToServer(new ShuttleCallPayload());
        calling = !player.level().getEntitiesOfClass(WeaversShuttle.class, player.getBoundingBox().inflate(WeaversShuttle.LEASH), shuttle -> shuttle.answers(player)).isEmpty();
    }

    private static WhipVec vec(Vec3 v) {
        return new WhipVec(v.x, v.y, v.z);
    }

    private static Vec3 hand(Player owner, float partial) {
        if (!HeldFrames.firstPerson(owner)) return Whips.hand(owner, partial);
        // Just below the lower corner of the view, where the hand is.
        float turn = owner.getViewYRot(partial) * Mth.DEG_TO_RAD;
        Vec3 look = owner.getViewVector(partial), right = new Vec3(-Mth.cos(turn), 0, -Mth.sin(turn));
        return owner.getEyePosition(partial).add(look.scale(0.7)).add(right.scale(0.4)).add(look.cross(right).scale(0.45));
    }

    /** The ring the thread is tied to, behind the shuttle's middle. */
    private static Vec3 ring(WeaversShuttle shuttle, float partial) {
        Vec3 way = FlyingWeapon.way(shuttle);
        if (way == Vec3.ZERO) {
            float turn = shuttle.getViewYRot(partial) * Mth.DEG_TO_RAD, climb = shuttle.getViewXRot(partial) * Mth.DEG_TO_RAD;
            way = new Vec3(Mth.sin(turn) * Mth.cos(climb), Mth.sin(climb), Mth.cos(turn) * Mth.cos(climb));
        }
        return shuttle.getPosition(partial).add(way.normalize().scale((ShuttleRenderer.RING - ShuttleRenderer.MIDDLE) / 16 * FlyingWeapon.SIZE));
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyUse.isDown()) {
            released = true;
            calling = false;
        }
        if (mc.level == null) {
            THREADS.clear();
            return;
        }
        if (THREADS.isEmpty() || mc.isPaused()) return;
        CordBlocks blocks = new CordBlocks(mc.level);
        THREADS.values().removeIf(thread -> {
            WeaversShuttle shuttle = thread.shuttle;
            if (++thread.unseen > UNSEEN || shuttle.isRemoved() || shuttle.level() != mc.level || !(shuttle.getOwner() instanceof Player owner)) return true;
            WhipVec[] pins = new WhipVec[SEGMENTS + 1];
            pins[0] = vec(hand(owner, 1));
            pins[SEGMENTS] = vec(ring(shuttle, 1));
            HeldCord cord = thread.cord;
            if (pins[0].distanceTo(cord.points[0]) > JUMP || pins[SEGMENTS].distanceTo(cord.points[SEGMENTS]) > JUMP) return true;
            cord.span(pins[0].distanceTo(pins[SEGMENTS]), shuttle.returning() ? PULLED : SLACK);
            cord.tick(pins, 1, blocks);
            return false;
        });
    }

    /** The shuttle in flight, point first and turning about its own length, on a sagging thread back to the thrower. */
    private static final class ShuttleRenderer extends FlyingWeapon<WeaversShuttle> {
        /** Heights on the shuttle's model. */
        static final float RING = -5, MIDDLE = 8;

        ShuttleRenderer(EntityRendererProvider.Context context) {
            super(context, false, 24, MIDDLE);
        }

        @Override
        public void render(WeaversShuttle shuttle, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            super.render(shuttle, yaw, partial, pose, buffers, light);
            if (!(shuttle.getOwner() instanceof Player owner) || owner.isInvisible()) return;
            Vec3 at = shuttle.getPosition(partial);
            WhipVec hand = vec(hand(owner, partial)), ring = vec(ring(shuttle, partial)), from = vec(at);
            Thread thread = THREADS.get(shuttle.getId());
            if (thread == null || thread.shuttle != shuttle) {
                thread = new Thread(shuttle, hand, ring);
                THREADS.put(shuttle.getId(), thread);
            }
            thread.unseen = 0;
            WhipVec[] p = thread.cord.drawn(hand, ring, partial, from);
            WhipVec first = p[1].sub(p[0]).normalize(new WhipVec(0, 1, 0));
            WhipVec[] sides = LinkFrames.sides(p, first, LinkFrames.square(first), false);
            VertexConsumer out = buffers.getBuffer(LinkModels.sheet());
            int count = 0;
            for (int i = 0; i < SEGMENTS; i++) {
                WhipVec d = p[i + 1].sub(p[i]);
                double length = d.length();
                if (length < 1.0E-6) continue;
                // Short pieces in a row, so the thread's pixels keep their size over any gap.
                int pieces = Math.max(1, (int) Math.round(length / PIECE));
                for (int k = 0; k < pieces; k++) {
                    WhipVec middle = p[i].lerp(p[i + 1], (k + 0.5) / pieces);
                    int lit = CordRest.light(shuttle.level(), BlockPos.containing(at.add(middle.x(), middle.y(), middle.z())));
                    LinkModels.draw(pose, out, count++ % 2 == 0 ? THREAD_A : THREAD_B, middle, d.scale(1 / length), sides[i], SIZE,
                            (float) (length / pieces * 16 / 3), lit);
                }
            }
        }
    }
}
