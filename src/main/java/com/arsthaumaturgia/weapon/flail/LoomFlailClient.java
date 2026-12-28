package com.arsthaumaturgia.weapon.flail;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.mixin.flail.ShownFlailAccessor;
import com.arsthaumaturgia.weapon.whip.CordRest;
import com.fundamentum.flail.FlailSim;
import com.fundamentum.flail.FlailSpec;
import com.fundamentum.flail.Flails;
import com.fundamentum.whip.WhipCord;
import com.fundamentum.whip.WhipVec;
import com.fundamentum.whip.Whips;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws the Prism Flail's chain link by link in place of Fundamentum's flat strip. Without the hook in
 * {@code FlailChainMixin} the strip shows instead.
 */
public final class LoomFlailClient {
    private static final ModelResourceLocation LINK = ModelResourceLocation.standalone(ArsThaumaturgia.id("item/prism_flail_link"));
    private static final ModelResourceLocation HEAD = ModelResourceLocation.standalone(ArsThaumaturgia.id("item/prism_flail_head"));
    private static final float SCALE = (float) (LinkChain.PIXEL * 16);
    /** The staple's middle on the haft's model, in model pixels. */
    private static final double STAPLE = 27;
    /** In your own view the haft is drawn this much smaller than others see it, and so is a hanging chain. */
    private static final float OWN_VIEW = 0.8F;
    /** Past this many blocks the chain moves in half as many steps. */
    private static final double NEAR = 12;
    /** A chain nobody has drawn for this many ticks is dropped. */
    private static final int UNSEEN = 20;

    private static final class Rig {
        final Player player;
        final FlailSim sim;
        final FlailSpec spec;
        final LinkChain chain;
        int unseen;
        /** The staple from where the player stands, and the haft's direction, as last drawn. */
        Vec3 staple;
        WhipVec haft;
        float size, sizeBefore;

        Rig(Player player, FlailSim sim, FlailSpec spec, Vec3 staple, WhipVec haft, boolean own) {
            this.player = player;
            this.sim = sim;
            this.spec = spec;
            this.staple = staple;
            this.haft = haft;
            size = sizeBefore = own ? OWN_VIEW : 1;
            chain = new LinkChain(vec(player.position().add(staple)), haft);
        }
    }

    private static final Map<Integer, Rig> RIGS = new HashMap<>();

    private LoomFlailClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((ModelEvent.RegisterAdditional event) -> {
            event.register(LINK);
            event.register(HEAD);
        });
        HeldFrames.watch(modBus, gameBus, LoomFlailContent.PRISM_FLAIL.getId());
        gameBus.addListener(LoomFlailClient::tick);
    }

    private static WhipVec vec(Vec3 v) {
        return new WhipVec(v.x, v.y, v.z);
    }

    /** The way the haft points when it was not drawn, as {@link Flails#grip} leans it. */
    private static WhipVec haft(Player player, float pt) {
        return vec(player.getViewVector(pt).scale(0.55).add(0, 0.85, 0)).normalize(WhipVec.UP);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            RIGS.clear();
            return;
        }
        if (RIGS.isEmpty() || mc.isPaused()) return;
        RIGS.values().removeIf(rig -> ++rig.unseen > UNSEEN || rig.player.isRemoved() || rig.player.level() != mc.level);
        WhipCord.Solids solids = Whips.solids(mc.level);
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        for (Rig rig : RIGS.values()) {
            // A swing leads the head along the path the hits are worked out on. The links only follow it.
            WhipVec lead = rig.sim.mode == FlailSim.Mode.IDLE ? null : rig.sim.head(0);
            boolean near = rig.player.distanceToSqr(eye) < NEAR * NEAR;
            rig.sizeBefore = rig.size;
            // A swing's head lands where the hit does, so then the chain has its full length.
            float size = HeldFrames.firstPerson(rig.player) && lead == null ? OWN_VIEW : 1;
            rig.size = Mth.approach(rig.size, size, 0.07F);
            rig.chain.tick(vec(rig.player.position().add(rig.staple)), rig.haft, lead, solids, near ? LinkChain.STEPS : LinkChain.STEPS / 2);
        }
    }

    /** Draws every Prism Flail out of the flails about to be drawn, and hands back the others. */
    public static Map<Integer, ?> take(Map<Integer, ?> shown, RenderLevelStageEvent event) {
        Map<Integer, Object> rest = null;
        ClientLevel level = Minecraft.getInstance().level;
        for (Map.Entry<Integer, ?> entry : shown.entrySet()) {
            if (level == null || !(entry.getValue() instanceof ShownFlailAccessor flail)
                    || !LoomFlailContent.PRISM_FLAIL.getId().equals(flail.arsThaumaturgia$item())) continue;
            if (rest == null) rest = new HashMap<>(shown);
            rest.remove(entry.getKey());
            if (level.getEntity(entry.getKey()) instanceof Player player && !player.isInvisible()) draw(player, flail, level, event);
        }
        return rest == null ? shown : rest;
    }

    private static void draw(Player player, ShownFlailAccessor flail, ClientLevel level, RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(false);
        Vec3 eye = event.getCamera().getPosition();
        HeldFrames.Frame held = HeldFrames.of(player, event.getCamera());
        Vec3 at = held == null ? Flails.grip(player, pt, flail.arsThaumaturgia$spec()) : held.at(8, STAPLE, 8).add(eye);
        WhipVec haft = held == null ? haft(player, pt) : vec(held.way(0, 1, 0));
        Vec3 staple = at.subtract(player.getPosition(pt));
        Rig rig = RIGS.get(player.getId());
        if (rig == null || rig.player != player || rig.sim != flail.arsThaumaturgia$sim()) {
            rig = new Rig(player, flail.arsThaumaturgia$sim(), flail.arsThaumaturgia$spec(), staple, haft, HeldFrames.firstPerson(player));
            RIGS.put(player.getId(), rig);
        }
        rig.unseen = 0;
        rig.staple = staple;
        rig.haft = haft;
        WhipVec cam = vec(eye), root = vec(at);
        LinkChain chain = rig.chain;
        float size = Mth.lerp(pt, rig.sizeBefore, rig.size);
        // The whole chain is set on the drawn staple, so no link stretches between two ticks.
        WhipVec from = chain.before[0].lerp(chain.joints[0], pt);
        WhipVec[] p = new WhipVec[chain.joints.length];
        for (int i = 0; i < p.length; i++) p[i] = root.addScaled(chain.before[i].lerp(chain.joints[i], pt).sub(from), size);
        WhipVec side = held == null ? LinkFrames.square(haft) : vec(held.way(1, 0, 0));
        WhipVec[] sides = LinkFrames.sides(p, haft, side);
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer buffer = buffers.getBuffer(LinkModels.sheet());
        for (int i = 0; i < sides.length; i++) {
            boolean head = i == LinkChain.LINKS;
            WhipVec along = p[i + 1].sub(p[i]).normalize(new WhipVec(0, -1, 0));
            WhipVec middle = head ? p[i + 1] : p[i].lerp(p[i + 1], 0.5);
            int light = CordRest.light(level, BlockPos.containing(middle.x(), middle.y(), middle.z()));
            LinkModels.draw(pose, buffer, head ? HEAD : LINK, middle.sub(cam), along, sides[i], SCALE * size, SCALE * size, light);
        }
        buffers.endBatch(LinkModels.sheet());
    }
}
