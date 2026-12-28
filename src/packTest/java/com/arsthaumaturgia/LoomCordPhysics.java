package com.arsthaumaturgia;

import com.arsthaumaturgia.weapon.flail.LinkChain;
import com.arsthaumaturgia.weapon.flail.LinkFrames;
import com.arsthaumaturgia.weapon.whip.CordRest;
import com.arsthaumaturgia.weapon.whip.HeldCord;
import com.arsthaumaturgia.weapon.whip.LoomWhipContent;
import com.fundamentum.flail.FlailSim;
import com.fundamentum.flail.FlailSpec;
import com.fundamentum.whip.WhipCord;
import com.fundamentum.whip.WhipSwing;
import com.fundamentum.whip.WhipTuning;
import com.fundamentum.whip.WhipVec;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/** How the Prism Flail's chain and the Loom Whip's cord move. Nothing here needs a world. */
final class LoomCordPhysics {
    private static final WhipVec HAND = new WhipVec(0.35, 1.1, 0.3);
    private static final double PX = LinkChain.PIXEL;

    private final List<String> failures;
    /** The worst value seen of each thing measured. */
    private double stretch, overbend, haftGap = 9, headGap = 9;

    private LoomCordPhysics(List<String> failures) {
        this.failures = failures;
    }

    static void run(List<String> failures, FlailSpec flail, WhipTuning whip) {
        LoomCordPhysics test = new LoomCordPhysics(failures);
        test.staple();
        test.swing(flail);
        test.wild();
        test.limits();
        test.rings();
        test.steps();
        test.overhead();
        test.still();
        test.whip(whip);
        test.landing(whip);
    }

    private void check(boolean ok, String text, Object... args) {
        if (!ok) failures.add("chain: " + String.format(Locale.ROOT, text, args));
    }

    private static WhipVec haft(WhipVec look) {
        return look.scale(0.55).add(new WhipVec(0, 0.85, 0)).normalize(WhipVec.UP);
    }

    private static WhipVec look(double yaw, double pitch) {
        return new WhipVec(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }

    private static double degrees(WhipVec a, WhipVec b) {
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a.dot(b)))));
    }

    /** Notes how far the chain is from its limits right now. */
    private void measure(LinkChain c, WhipVec haft) {
        int last = c.joints.length - 1;
        for (int i = 1; i <= last; i++) {
            stretch = Math.max(stretch, Math.abs(c.joints[i].distanceTo(c.joints[i - 1]) / LinkChain.length(i) - 1));
            if (i < last) overbend = Math.max(overbend, c.bend(i) - (i == last - 1 ? LinkChain.HEAD_BEND : LinkChain.BEND));
            if (i > 1) {
                WhipVec off = c.joints[i].sub(c.joints[0]);
                double along = Math.max(-LinkChain.HAFT, Math.min(0, off.dot(haft)));
                haftGap = Math.min(haftGap, off.addScaled(haft, -along).length() - LinkChain.HAFT_RADIUS - (i == last ? LinkChain.HEAD_RADIUS : 0));
            }
            if (i < last) headGap = Math.min(headGap, c.joints[i].distanceTo(c.joints[last]) - LinkChain.HEAD_RADIUS);
        }
    }

    /** The staple goes half way around a circle in 0.3 seconds. */
    private void staple() {
        WhipVec haft = haft(look(0, 0));
        LinkChain c = new LinkChain(HAND.add(new WhipVec(0.8, 0, 0)), haft);
        for (int i = 1; i <= 30; i++) {
            double a = Math.PI * Math.min(i, 6) / 6;
            c.tick(HAND.add(new WhipVec(0.8 * Math.cos(a), 0, 0.8 * Math.sin(a))), haft, null, null, LinkChain.STEPS);
            measure(c, haft);
        }
    }

    private void swing(FlailSpec spec) {
        WhipVec look = look(0, 0), haft = haft(look);
        double curl = 0, trail = 0;
        for (int side = -1; side <= 1; side += 2) {
            FlailSim sim = new FlailSim(spec, HAND);
            LinkChain c = new LinkChain(HAND, haft);
            for (int i = 0; i < 40; i++) sim.step(HAND, look, null);
            sim.swing(side);
            for (int i = 0; i < 60; i++) {
                sim.step(HAND, look, null);
                boolean led = sim.mode != FlailSim.Mode.IDLE;
                c.tick(HAND, haft, led ? sim.head(0) : null, null, LinkChain.STEPS);
                measure(c, haft);
                if (!led) continue;
                double sum = 0;
                for (int j = 1; j < c.joints.length - 1; j++) sum += c.bend(j);
                curl = Math.max(curl, Math.toDegrees(sum));
                trail = Math.max(trail, degrees(c.joints[c.joints.length - 1].sub(HAND).normalize(), haft));
            }
        }
        check(curl > 40, "the chain bends only %.1f degrees in a swing", curl);
        check(trail > 40, "the head stays within %.1f degrees of the haft in a swing", trail);
    }

    /** A player who walks, turns and swings with no order to it. */
    private void wild() {
        Random random = new Random(71);
        for (int run = 0; run < 30; run++) {
            WhipVec at = HAND, pull = null;
            double yaw = 0, pitch = 0;
            LinkChain c = new LinkChain(at, haft(look(yaw, pitch)));
            for (int i = 0; i < 120; i++) {
                at = at.add(new WhipVec(random.nextGaussian() * 0.1, random.nextGaussian() * 0.06, random.nextGaussian() * 0.1));
                yaw += random.nextGaussian() * 0.3;
                pitch = Math.max(-1.5, Math.min(1.5, pitch + random.nextGaussian() * 0.2));
                if (i % 10 == 0) pull = random.nextBoolean() ? null : at.add(look(random.nextDouble() * 7, random.nextDouble() * 3 - 1.5).scale(LinkChain.LENGTH));
                WhipVec haft = haft(look(yaw, pitch));
                c.tick(at, haft, pull, null, i % 2 == 0 ? LinkChain.STEPS : LinkChain.STEPS / 2);
                measure(c, haft);
            }
        }
    }

    private void limits() {
        check(stretch <= 0.02, "a link is %.2f%% off its length", stretch * 100);
        check(Math.toDegrees(overbend) <= 3, "a joint bends %.1f degrees past its limit", Math.toDegrees(overbend));
        check(haftGap >= -0.01 * PX, "a joint is %.3f pixels inside the haft", -haftGap / PX);
        check(headGap >= 0, "a joint is %.2f pixels inside the head", -headGap / PX);
    }

    /** Next to each other in a chain, two rings are a quarter turn apart once the bend between them is taken out. */
    private void rings() {
        Random random = new Random(5);
        double worst = 0;
        for (int run = 0; run < 200; run++) {
            WhipVec[] p = new WhipVec[LinkChain.LINKS + 2];
            p[0] = HAND;
            for (int i = 1; i < p.length; i++) p[i] = p[i - 1].add(look(random.nextDouble() * 7, random.nextDouble() * 2.8 - 1.4).scale(0.2));
            WhipVec axis = look(random.nextDouble() * 7, 0.4);
            WhipVec[] sides = LinkFrames.sides(p, axis, LinkFrames.square(axis));
            for (int i = 1; i < sides.length; i++) {
                WhipVec a = p[i].sub(p[i - 1]).normalize(), b = p[i + 1].sub(p[i]).normalize();
                if (a.dot(b) < -0.99) continue;
                worst = Math.max(worst, Math.abs(degrees(LinkFrames.turn(sides[i - 1], a, b), sides[i]) - 90));
            }
        }
        check(worst <= 1, "two rings are %.1f degrees away from a quarter turn", worst);
    }

    /** The game steps the chain by ticks, so 30, 60 and 144 frames a second end in the same place one second after the swing. */
    private void steps() {
        WhipVec at30 = swing(LinkChain.STEPS, 30, 20);
        for (int frames : new int[] {60, 144}) {
            double off = at30.distanceTo(swing(LinkChain.STEPS, frames, 20)) / PX;
            check(off <= 1, "%s frames a second leave the head %.1f pixels from where 30 do", frames, off);
        }
        double off = stepGap(300);
        check(off <= 1, "with half the steps the head comes to rest %.1f pixels away", off);
    }

    /** How far apart full and half the steps leave the head, in pixels, this many ticks after a swing. */
    static double stepGap(int after) {
        return swing(LinkChain.STEPS, 60, after).distanceTo(swing(LinkChain.STEPS / 2, 60, after)) / PX;
    }

    private static WhipVec swing(int steps, int frames, int after) {
        WhipVec haft = haft(look(0, 0));
        LinkChain c = new LinkChain(HAND, haft);
        int tick = 0;
        for (int frame = 1; tick < 8 + after; frame++) {
            for (; tick < 8 + after && tick < frame * 20L / frames; tick++) {
                double a = Math.PI * tick / 8;
                WhipVec pull = tick >= 8 ? null : HAND.add(new WhipVec(Math.sin(a), Math.cos(a), 0.4).normalize().scale(LinkChain.LENGTH));
                c.tick(HAND, haft, pull, null, steps);
            }
        }
        return c.joints[c.joints.length - 1];
    }

    /** A straight chain goes right over the hand. No ring may flip there. */
    private void overhead() {
        WhipVec[] before = null;
        double worst = 0;
        for (int i = 0; i <= 90; i++) {
            double a = Math.toRadians(2 * i);
            WhipVec out = new WhipVec(0.002, Math.sin(a), Math.cos(a)).normalize();
            WhipVec[] p = new WhipVec[LinkChain.LINKS + 2];
            for (int j = 0; j < p.length; j++) p[j] = HAND.addScaled(out, j * LinkChain.LINK);
            WhipVec[] sides = LinkFrames.sides(p, haft(look(0, 0)), new WhipVec(1, 0, 0));
            for (int j = 0; before != null && j < sides.length; j++) worst = Math.max(worst, degrees(before[j], sides[j]));
            before = sides;
        }
        check(worst <= 30, "a ring turns %.1f degrees in one step overhead", worst);
    }

    private void still() {
        WhipVec haft = haft(look(0, 0));
        LinkChain c = new LinkChain(HAND, haft);
        double shake = 0;
        for (int i = 0; i < 300; i++) {
            c.tick(HAND, haft, null, null, LinkChain.STEPS);
            for (int j = 0; i >= 200 && j < c.joints.length; j++) shake = Math.max(shake, c.joints[j].distanceTo(c.before[j]) / PX);
        }
        check(shake <= 0.05, "a chain at rest moves %.3f pixels a tick", shake);
    }

    private void whip(WhipTuning tuning) {
        Random random = new Random(9);
        double longest = 0, fewest = 9, most = 0, leastBow = 9;
        boolean finite = true;
        for (int run = 0; run < 200; run++) {
            WhipSwing swing = new WhipSwing(tuning, look(random.nextDouble() * 7, random.nextDouble() * 2 - 1), run % 2 == 0 ? 1 : -1);
            WhipVec hand = HAND, step = new WhipVec(random.nextGaussian() * 0.08, 0, random.nextGaussian() * 0.08);
            swing.start(hand);
            double[] seen = {0, 0, 0};
            boolean[] ok = {true};
            for (boolean going = true; going; hand = hand.add(step)) {
                going = swing.tick(hand, hand.add(step), (k, cord, tick, dt) -> {
                    for (WhipVec p : cord.points) ok[0] &= p.finite();
                    for (int i = 1; i <= cord.segments; i++) seen[0] = Math.max(seen[0], cord.points[i].distanceTo(cord.points[i - 1]) / cord.rest);
                    if (swing.crack(k, cord, tick, dt)) seen[1]++;
                    if (tick > tuning.windupTicks() && tick <= tuning.windupTicks() + tuning.strokeTicks()) seen[2] = Math.max(seen[2], bow(cord));
                });
            }
            finite &= ok[0];
            longest = Math.max(longest, seen[0]);
            fewest = Math.min(fewest, seen[1]);
            most = Math.max(most, seen[1]);
            leastBow = Math.min(leastBow, seen[2]);
        }
        check(finite, "the whip's cord broke");
        check(longest <= 1.0201, "a link of the whip is %.3f times its length", longest);
        check(fewest == 1 && most == 1, "a swing of the whip cracks %.0f to %.0f times", fewest, most);
        check(leastBow >= 0.2, "a stroke of the whip bows out only %.2f of its length", leastBow);
    }

    /** The drawn cord over blocks, in a swing and on its way back beside the hand. */
    private void landing(WhipTuning tuning) {
        double[][] none = {};
        lands("flat ground", tuning, 0, (x, y, z) -> y < 0 ? new double[][] {{x, y, z, x + 1, y + 1, z + 1}} : none);
        lands("slabs", tuning, 0.02, (x, y, z) -> y < 0 ? new double[][] {{x, y, z, x + 1, y < -1 || (x + z & 1) == 0 ? y + 1 : y + 0.5, z + 1}} : none);
        lands("a wall", tuning, 0.02, (x, y, z) -> y < 0 || z == 2 && y < 5 ? new double[][] {{x, y, z, x + 1, y + 1, z + 1}} : none);
        lands("a step", tuning, 0.02, (x, y, z) -> y < (z >= 2 ? 1 : 0) ? new double[][] {{x, y, z, x + 1, y + 1, z + 1}} : none);
    }

    /** @param share how much of the cord may run inside the blocks, over all swings */
    private void lands(String name, WhipTuning tuning, double share, HeldCord.Blocks blocks) {
        WhipCord.Solids solids = (x, y, z) -> {
            double[][] boxes = blocks.boxes(x, y, z);
            return boxes.length == 0 ? null : boxes[0];
        };
        Random random = new Random(4);
        // The places looked at on the cord and those of them that are sunk, in the swing and after it.
        int[] seen = {0, 0}, sunk = {0, 0};
        int links = LoomWhipContent.LINKS, left = 0;
        for (int run = 0; run < 60; run++) {
            WhipSwing swing = new WhipSwing(tuning, look(random.nextDouble() - 0.5, random.nextDouble() * 1.4 - 1), run % 2 == 0 ? 1 : -1);
            WhipVec root = HAND.add(new WhipVec(0.05, 0.1, 0.05));
            swing.start(HAND, solids);
            WhipVec[][] shown = {null};
            for (boolean going = true; going; ) {
                going = swing.tick(HAND, HAND, solids, (k, cord, tick, dt) -> {
                    WhipVec[] p = CordRest.along(cord.points, links + 1, root);
                    CordRest.lift(p, WhipVec.ZERO, blocks);
                    sink(p, blocks, seen, sunk, 0);
                    shown[0] = p;
                });
            }
            HeldCord back = new HeldCord(shown[0], 3 / 16.0, 0.88, 0.97);
            WhipVec[] pins = new WhipVec[links + 1];
            pins[0] = root;
            // Where the hand and the handle hold the loop, in model pixels from the root.
            double[][] held = {{1, 2.4, 1.8, 0}, {3, 4.5, 0, 1.4}, {4, 7.4, 0, 1}, {16, 5.2, 0, -1.6}, {17, 8, -0.4, -1.8}};
            for (double[] h : held) pins[(int) h[0]] = root.addScaled(new WhipVec(h[1], h[2], h[3]), 1 / 16.0);
            for (int tick = 1; tick <= 40; tick++) {
                back.tick(pins, Math.min(1, tick / 8.0), blocks);
                for (int part = 1; part <= 4; part++) {
                    WhipVec[] p = new WhipVec[links + 1];
                    for (int i = 0; i <= links; i++) p[i] = back.before[i].lerp(back.points[i], part / 4.0);
                    CordRest.lift(p, WhipVec.ZERO, blocks);
                    sink(p, blocks, seen, sunk, 1);
                }
            }
            if (CordRest.lies(back.points, blocks)) left++;
        }
        check(left == 0, "the whip over %s still lies on it two seconds after %d of 60 swings", name, left);
        for (int k = 0; k < 2; k++) {
            check(sunk[k] <= share * seen[k], "the whip over %s: %.2f%% of it is in the ground %s a swing", name, 100.0 * sunk[k] / seen[k], k == 0 ? "in" : "after");
        }
    }

    /** Looks at the middle line of the links and of the end piece's body. */
    private static void sink(WhipVec[] p, HeldCord.Blocks blocks, int[] seen, int[] sunk, int at) {
        int links = p.length - 1;
        for (int i = 2; i < links; i++) for (int k = 0; k <= 4; k++) {
            seen[at]++;
            if (ShuttleThreadPhysics.depth(p[i].lerp(p[i + 1], k / 4.0), blocks) > 0.02) sunk[at]++;
        }
        WhipVec along = p[links].sub(p[links - 1]).normalize(new WhipVec(0, -1, 0));
        WhipVec tip = CordRest.tip(p[links], along, LinkFrames.square(along), CordRest.TIP_REACH, blocks);
        for (int k = 0; k <= 4; k++) {
            seen[at]++;
            if (ShuttleThreadPhysics.depth(p[links].addScaled(tip, CordRest.TIP_REACH * k / 4), blocks) > 0.02) sunk[at]++;
        }
    }

    /** How far the cord gets from the straight line between its ends, as a share of its length. */
    private static double bow(WhipCord cord) {
        WhipVec from = cord.points[0], line = cord.tip().sub(from).normalize();
        double far = 0;
        for (WhipVec p : cord.points) {
            WhipVec off = p.sub(from);
            far = Math.max(far, off.addScaled(line, -off.dot(line)).length());
        }
        return far / (cord.rest * cord.segments);
    }
}
