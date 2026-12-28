package com.arsthaumaturgia.weapon.whip;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.weapon.flail.HeldFrames;
import com.arsthaumaturgia.weapon.flail.LinkFrames;
import com.arsthaumaturgia.weapon.flail.LinkModels;
import com.fundamentum.whip.WhipStyle;
import com.fundamentum.whip.WhipVec;
import com.fundamentum.whip.WhipsClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

/** Draws the Loom Whip link by link: along Fundamentum's cord in a swing, looped beside the hand between swings. Also draws the
 * threads between the creatures it tied. */
final class LoomWhipClient {
    private static final ModelResourceLocation LINK_A = ModelResourceLocation.standalone(ArsThaumaturgia.id("item/threadbinder_link"));
    private static final ModelResourceLocation LINK_B = ModelResourceLocation.standalone(ArsThaumaturgia.id("item/threadbinder_link_b"));
    private static final ModelResourceLocation LINK_GOLD = ModelResourceLocation.standalone(ArsThaumaturgia.id("item/threadbinder_link_gold"));
    private static final ModelResourceLocation TIP = ModelResourceLocation.standalone(ArsThaumaturgia.id("item/threadbinder_tip"));
    /** Past this many blocks one link stands in for two. */
    private static final double FAR = 48;
    private static final int GOLD = 0xF2C25A;
    /** The server sends the threads again every second, so ones not heard of for longer are gone. */
    private static final int FORGET = 60;

    /** Where the cord leaves the handle, on the handle's model in model pixels. */
    private static final double[] ROOT = {8, 12, 8};
    /** The points of the looped cord that the hand and the handle hold, from the handle's middle axis. */
    private static final Map<Integer, double[]> HELD = Map.of(1, new double[] {2.4, 12.8, 0}, 3, new double[] {4.5, 11, 1.4},
            4, new double[] {7.4, 11, 1}, 16, new double[] {5.2, 11, -1.6}, 17, new double[] {8, 10.6, -1.8});
    private static final double STIFFNESS = 0.88, KEEP = 0.97;
    /** Ticks for the loop to open into a swing, and to close after one. */
    private static final int OPEN = 3, CLOSE = 8;
    /** In your own view the handle is drawn this much smaller, and so is the loop beside it. */
    private static final float OWN_VIEW = 0.8F;
    private static final double JUMP = 4;
    private static final int UNSEEN = 20;

    /** One player's cord between swings. */
    private static final class Loop {
        final HeldCord cord;
        /** The held points from where the player stands, as last drawn. */
        WhipVec[] pins;
        WhipVec[] swung;
        boolean swinging;
        /** The cord is on its way back from a swing and may still lie on blocks. Beside the hand it ignores them. */
        boolean landed;
        int since = CLOSE, unseen;

        Loop(WhipVec stand, WhipVec[] rest) {
            WhipVec[] at = new WhipVec[rest.length];
            for (int i = 0; i < at.length; i++) at[i] = rest[i].add(stand);
            cord = new HeldCord(at, 3 / 16.0, STIFFNESS, KEEP);
        }
    }

    private static final Map<Integer, Loop> LOOPS = new HashMap<>();

    private record Web(int[] tied, long heard) {}

    private static final Map<Integer, Web> WEBS = new HashMap<>();

    private record Tie(Entity a, Entity b, TieThread thread) {}

    /** The threads in the air right now, by the two creatures' ids with the lower one first. */
    private static Map<Long, Tie> ties = new HashMap<>();

    private LoomWhipClient() {}

    static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener((ModelEvent.RegisterAdditional event) -> {
            event.register(LINK_A);
            event.register(LINK_B);
            event.register(LINK_GOLD);
            event.register(TIP);
        });
        HeldFrames.watch(modBus, gameBus, LoomWhipContent.LOOM_WHIP.getId());
        gameBus.addListener(LoomWhipClient::tick);
        WhipsClient.style(LoomWhipContent.LOOM_WHIP.getId(), new WhipStyle() {
            @Override
            public boolean ribbon() {
                return false;
            }

            @Override
            public void draw(Cord cord, PoseStack pose, MultiBufferSource buffers) {
                cord(cord, pose, buffers);
            }
        });
        gameBus.addListener(LoomWhipClient::threads);
    }

    static void tied(LoomTiesPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || payload.tied().length < 2) WEBS.remove(payload.owner());
        else WEBS.put(payload.owner(), new Web(payload.tied(), level.getGameTime()));
    }

    private static WhipVec vec(Vec3 v) {
        return new WhipVec(v.x, v.y, v.z);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            LOOPS.clear();
            WEBS.clear();
            ties.clear();
            return;
        }
        if (mc.isPaused()) return;
        tie(mc.level);
        if (LOOPS.isEmpty()) return;
        LOOPS.entrySet().removeIf(entry -> {
            Loop loop = entry.getValue();
            if (++loop.unseen > UNSEEN || !(mc.level.getEntity(entry.getKey()) instanceof Player player)) return true;
            loop.since++;
            WhipVec stand = vec(player.position());
            WhipVec[] pins = new WhipVec[loop.pins.length];
            for (int i = 0; i < pins.length; i++) if (loop.pins[i] != null) pins[i] = loop.pins[i].add(stand);
            WhipVec jump = pins[0].sub(loop.cord.points[0]);
            if (jump.length() > JUMP) loop.cord.shift(jump);
            if (!loop.swinging) {
                CordBlocks blocks = loop.landed ? new CordBlocks(mc.level) : null;
                // A hand inside a wall would have the rest of the loop pushed out of it.
                if (blocks != null) for (WhipVec pin : pins) if (pin != null && CordRest.touches(pin, 0, blocks)) loop.landed = false;
                loop.cord.tick(pins, Math.min(1, loop.since / (double) CLOSE), loop.landed ? blocks : null);
                if (loop.landed && loop.since > CLOSE) loop.landed = CordRest.lies(loop.cord.points, blocks);
            }
            return false;
        });
    }

    /** The looped cord as it lies before gravity settles it, from the handle's root in model pixels. */
    private static double[] laid(int i) {
        if (i < 4) return new double[] {i * 2, 11 + i * 0.4, i * 0.4};
        if (i < 18) {
            double a = (i - 4) / 12.0 * Math.PI * 2;
            return new double[] {6.2 + 5.7 * Math.sin(a), 11 - 5.7 * (1 - Math.cos(a)), 1 - 2.6 * (i - 4) / 12};
        }
        return new double[] {8 + (i - 17) * 0.5, 10.6 - (i - 17) * 2.9, 2.6};
    }

    /** A place beside the handle at full size, from the drawn root. */
    private static WhipVec beside(HeldFrames.Frame held, double[] at) {
        double x = at[0], y = at[1] - (ROOT[1] - 1), z = at[2];
        Vec3 v = held.way(1, 0, 0).scale(x).add(held.way(0, 1, 0).scale(y)).add(held.way(0, 0, 1).scale(z));
        return vec(v.scale(1 / 16.0));
    }

    private static void cord(WhipStyle.Cord cord, PoseStack pose, MultiBufferSource buffers) {
        Player player = cord.player();
        Minecraft mc = Minecraft.getInstance();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(false);
        HeldFrames.Frame held = HeldFrames.of(player, mc.gameRenderer.getMainCamera());
        WhipVec[] flown = new WhipVec[cord.points().length];
        for (int i = 0; i < flown.length; i++) flown[i] = vec(cord.points()[i]);
        if (held == null || cord.strand() != 0) {
            if (!cord.swinging()) return;
            CordBlocks blocks = new CordBlocks(mc.level);
            CordRest.lift(flown, vec(cord.camera()), blocks);
            links(flown, LinkFrames.square(new WhipVec(0, 1, 0)), null, 1, pose, buffers, cord, blocks);
            return;
        }
        WhipVec cam = vec(cord.camera()), root = vec(held.at(ROOT[0], ROOT[1], ROOT[2]));
        WhipVec stand = vec(player.getPosition(pt)), from = root.add(cam).sub(stand);
        WhipVec[] pins = new WhipVec[LoomWhipContent.LINKS + 1];
        pins[0] = from;
        HELD.forEach((i, at) -> pins[i] = from.add(beside(held, at)));
        Loop loop = LOOPS.get(player.getId());
        if (loop == null) {
            WhipVec[] rest = new WhipVec[pins.length];
            for (int i = 0; i < rest.length; i++) rest[i] = from.add(beside(held, i == 0 ? new double[] {0, 11, 0} : laid(i)));
            loop = new Loop(vec(player.position()), rest);
            loop.pins = pins;
            LOOPS.put(player.getId(), loop);
            // It settles before it is first seen.
            WhipVec[] world = new WhipVec[pins.length];
            for (int i = 0; i < pins.length; i++) if (pins[i] != null) world[i] = pins[i].add(vec(player.position()));
            for (int i = 0; i < 60; i++) loop.cord.tick(world, 1);
        }
        loop.unseen = 0;
        loop.pins = pins;
        if (loop.swinging != cord.swinging()) {
            loop.swinging = cord.swinging();
            loop.since = 0;
            loop.landed = !loop.swinging && loop.swung != null;
            if (!loop.swinging && loop.swung != null) {
                // The cord comes back into the loop from where the swing left it.
                loop.cord.rest = 3 / 16.0;
                for (int i = 0; i < pins.length; i++) loop.cord.set(i, loop.swung[i].add(stand));
            }
        }
        float size = held.firstPerson ? OWN_VIEW : 1;
        WhipVec[] looped = new WhipVec[pins.length];
        WhipVec start = loop.cord.before[0].lerp(loop.cord.points[0], pt);
        for (int i = 0; i < looped.length; i++) looped[i] = root.addScaled(loop.cord.before[i].lerp(loop.cord.points[i], pt).sub(start), size);
        WhipVec side = vec(held.way(0, 0, 1)), front = vec(held.way(1, 0, 0));
        if (!loop.swinging) {
            float ease = Mth.clamp((loop.since + pt) / CLOSE, 0, 1);
            CordBlocks blocks = loop.landed ? new CordBlocks(mc.level) : null;
            if (blocks != null) CordRest.lift(looped, cam, blocks);
            links(looped, side, front, Mth.lerp(ease, 1, size), pose, buffers, cord, blocks);
            return;
        }
        // The drawn handle is where the cord starts. What is left over fades out along it.
        WhipVec[] shown = CordRest.along(flown, pins.length, root);
        CordBlocks blocks = new CordBlocks(mc.level);
        CordRest.lift(shown, cam, blocks);
        double open = Mth.clamp((loop.since + pt) / OPEN, 0, 1);
        for (int i = 0; i < shown.length; i++) shown[i] = looped[i].lerp(shown[i], open);
        loop.swung = new WhipVec[shown.length];
        for (int i = 0; i < shown.length; i++) loop.swung[i] = shown[i].add(cam).sub(stand);
        links(shown, side, null, Mth.lerp((float) open, size, 1), pose, buffers, cord, blocks);
    }

    /**
     * @param p     the cord seen from the camera
     * @param side  the handle's side, carried down the cord
     * @param front which way the end piece faces at rest, or null in a swing
     * @param blocks what the end piece lies on, or null when it hangs free
     */
    private static void links(WhipVec[] p, WhipVec side, @Nullable WhipVec front, float size, PoseStack pose, MultiBufferSource buffers, WhipStyle.Cord cord,
            @Nullable CordBlocks blocks) {
        int links = p.length - 1;
        boolean far = p[0].lengthSqr() > FAR * FAR;
        WhipVec along = p[1].sub(p[0]).normalize(new WhipVec(0, -1, 0));
        side = side.addScaled(along, -side.dot(along)).normalize(LinkFrames.square(along));
        WhipVec[] sides = LinkFrames.sides(p, along, side, false);
        VertexConsumer buffer = buffers.getBuffer(LinkModels.sheet());
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < links; i += far ? 2 : 1) {
            WhipVec to = p[Math.min(links, far ? i + 2 : i + 1)], d = to.sub(p[i]);
            double length = d.length();
            if (length < 1.0E-6) continue;
            along = d.scale(1 / length);
            WhipVec middle = p[i].lerp(to, 0.5), turned = sides[i].addScaled(along, -sides[i].dot(along)).normalize(LinkFrames.square(along));
            LinkModels.draw(pose, buffer, i % 5 == 4 ? LINK_GOLD : i % 2 == 0 ? LINK_A : LINK_B, middle, along, i % 2 == 0 ? turned : along.cross(turned),
                    size, (float) (length * 16 / 3), light(mc, cord, middle));
        }
        WhipVec end = sides[links - 1];
        if (front != null) {
            WhipVec facing = front.addScaled(along, -front.dot(along)).normalize(end);
            end = facing;
        }
        if (blocks != null) {
            WhipVec lying = CordRest.tip(p[links].add(vec(cord.camera())), along, end, CordRest.TIP_REACH * size, blocks);
            end = LinkFrames.turn(end, along, lying);
            along = lying;
        }
        LinkModels.draw(pose, buffer, TIP, p[links], along, end, size, size, light(mc, cord, p[links]));
    }

    private static int light(Minecraft mc, WhipStyle.Cord cord, WhipVec at) {
        return CordRest.light(mc.level, BlockPos.containing(cord.camera().add(at.x(), at.y(), at.z())));
    }

    private static WhipVec chest(Entity e, float partial) {
        return vec(e.getPosition(partial).add(0, e.getBbHeight() * 0.6, 0));
    }

    /** Moves the threads along with the creatures they tie. */
    private static void tie(ClientLevel level) {
        long now = level.getGameTime();
        WEBS.values().removeIf(web -> now - web.heard > FORGET || now < web.heard);
        if (WEBS.isEmpty()) {
            ties.clear();
            return;
        }
        CordBlocks blocks = new CordBlocks(level);
        Map<Long, Tie> tied = new HashMap<>();
        for (Web web : WEBS.values()) {
            Entity last = null;
            for (int id : web.tied) {
                Entity e = level.getEntity(id);
                if (e == null || e.isInvisible() && !(e instanceof Player)) continue;
                if (last != null) {
                    // A new hit changes the order of the creatures, but the thread between two of them stays the same one.
                    Entity a = last.getId() < id ? last : e, b = a == e ? last : e;
                    tied.computeIfAbsent((long) a.getId() << 32 | b.getId(), key -> pull(ties.get(key), a, b, blocks));
                }
                last = e;
            }
        }
        ties = tied;
    }

    private static Tie pull(@Nullable Tie tie, Entity a, Entity b, CordBlocks blocks) {
        WhipVec from = chest(a, 1), to = chest(b, 1);
        if (tie == null || tie.a != a || tie.b != b || tie.thread.lost(from, to)) {
            tie = new Tie(a, b, new TieThread(from, to, Math.min(a.getBbHeight(), b.getBbHeight()) * 0.6, blocks));
        }
        tie.thread.tick(from, to, blocks);
        return tie;
    }

    private static void threads(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || ties.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(false);
        WhipVec cam = vec(event.getCamera().getPosition());
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        for (Tie tie : ties.values()) {
            thread(out, event.getPoseStack().last(), tie.thread.cord.drawn(chest(tie.a, pt), chest(tie.b, pt), pt, cam), now + pt);
        }
        buffers.endBatch(RenderType.lightning());
    }

    /** A thread seen from the camera. Light runs along it. */
    private static void thread(VertexConsumer out, PoseStack.Pose pose, WhipVec[] p, float time) {
        Vec3 a = new Vec3(p[0].x(), p[0].y(), p[0].z());
        for (int i = 1; i < p.length; i++) {
            Vec3 b = new Vec3(p[i].x(), p[i].y(), p[i].z());
            float glow = 0.6F + 0.4F * Mth.sin(i * 8F / (p.length - 1) - time * 0.3F);
            ribbon(out, pose, a, b, 0.04, GOLD, 0.45F * glow);
            ribbon(out, pose, a, b, 0.013, 0xFFFFFF, 0.9F * glow);
            a = b;
        }
    }

    /** A flat strip that faces the camera, drawn from both sides. */
    private static void ribbon(VertexConsumer out, PoseStack.Pose pose, Vec3 a, Vec3 b, double half, int rgb, float alpha) {
        Vec3 side = b.subtract(a).cross(a).normalize().scale(half);
        Vec3[] corners = {a.add(side), b.add(side), b.subtract(side), a.subtract(side)};
        int color = (int) (alpha * 255) << 24 | rgb;
        for (int i = 0; i < 8; i++) {
            Vec3 v = corners[i < 4 ? i : 7 - i];
            out.addVertex(pose, (float) v.x, (float) v.y, (float) v.z).setColor(color);
        }
    }
}
