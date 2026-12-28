package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.piece.PieceData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The look of a {@link FeatherPenLine}: one brush stroke thrown along the swing, which runs thin within a second and leaves
 * a strand where the line still hurts, with a few drips, thrown drops and splats. Each texture is a sheet with one frame
 * per tick, drawn by {@code tools/art/hierophants_quill_ink.py} in the Ink Giant's colours.
 */
final class FeatherPenInk {
    private static final double PIXEL = 1 / 16.0;
    /** Ticks between two drips, while the stroke is wet and after that. */
    private static final int WET_DRIP = 4, STRAND_DRIP = 18;

    /** Counts the resource loads, because each one takes every particle away. */
    private static int loads;

    private FeatherPenInk() {}

    static void reloads(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> loads++);
    }

    static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(GiantWeaponContent.INK_STROKE.get(), sprites -> (type, level, x, y, z, xd, yd, zd) -> new Stroke(level, sprites, x, y, z));
        // A drip that is given a speed is a loose drop from the start.
        event.registerSpriteSet(GiantWeaponContent.INK_DRIP.get(), sprites -> (type, level, x, y, z, xd, yd, zd) ->
                xd == 0 && yd == 0 && zd == 0 ? new Drip(level, sprites, x, y, z) : new Drop(level, sprites, x, y, z, new Vec3(xd, yd, zd), true));
        event.registerSpriteSet(GiantWeaponContent.INK_SPLAT.get(), sprites -> (type, level, x, y, z, xd, yd, zd) -> new Splat(level, sprites, x, y, z));
    }

    /** One client tick of a line. The stroke does the rest by itself. */
    static void show(FeatherPenLine line) {
        if (line.drawn == loads) return;
        line.drawn = loads;
        Vec3 at = line.position();
        if (Minecraft.getInstance().particleEngine.createParticle(GiantWeaponContent.INK_STROKE.get(), at.x, at.y, at.z, 0, 0, 0) instanceof Stroke stroke) {
            stroke.partOf(line);
        }
    }

    /**
     * The stroke is a strip that turns its flat side to the viewer all along its length. It starts as an arc around the
     * player, high on the side of the pen and low on the other, and then sinks into the straight line that hurts.
     */
    private static final class Stroke extends TextureSheetParticle {
        private static final int WRITE = 4, WET = 4, THIN = 12, STRAND = 16, BREAK = 6;
        private static final int FRAMES = WRITE + WET + THIN + STRAND + BREAK;
        /** The sheet's height in pixels, and the middle of the stroke in it. */
        private static final float HIGH = 12, MIDDLE = 5.5F;
        private static final int PARTS = 40;
        /** Blocks the ends are nearer to the player than the middle, blocks they are higher and lower, and the strand's sag. */
        private static final double BOW = 0.8, TILT = 0.45, SAG = 0.1;
        /** The smallest part of its width that the strip keeps when it is seen from its end. */
        private static final double NARROWEST = 0.6;
        private static final int SETTLE_FROM = 7, SETTLE = 14;

        @Nullable
        private FeatherPenLine line;
        /** From the end at the pen's side to the other end. */
        private Vec3 reach = new Vec3(4, 0, 0);
        private Vec3 ahead = new Vec3(0, 0, 1);
        private Vec3 start;
        private int breaks = WRITE + WET + THIN;

        Stroke(ClientLevel level, SpriteSet sprites, double x, double y, double z) {
            super(level, x, y, z);
            hasPhysics = false;
            start = new Vec3(x, y, z);
            lifetime = breaks + BREAK;
            pickSprite(sprites);
            bounds();
        }

        void partOf(FeatherPenLine line) {
            this.line = line;
            // A stroke drawn again goes on where the last one was.
            age = line.tickCount - 1;
            Vec3 right = line.reach();
            ahead = new Vec3(0, 1, 0).cross(right).normalize();
            boolean left = line.ownerId().map(level::getPlayerByUUID).map(p -> p.getMainArm() == HumanoidArm.LEFT).orElse(false);
            start = left ? line.position() : line.position().add(right);
            reach = left ? right : right.reverse();
            // The line's end is what stops it. This is only for a line that is never taken away.
            breaks = PieceData.whole("hierophants_quill.line_ticks") + 20;
            lifetime = breaks + BREAK;
            bounds();
        }

        private void bounds() {
            Vec3 middle = start.add(reach.scale(0.5));
            x = xo = middle.x;
            y = yo = middle.y;
            z = zo = middle.z;
            setBoundingBox(new AABB(start, start.add(reach)).inflate(BOW + 0.5));
        }

        /** A point of the stroke, {@code along} from 0 to 1. {@code age} may lie between two ticks. */
        private Vec3 on(double along, float age) {
            double side = 2 * along - 1, settled = Mth.smoothstep(Mth.clamp((age - SETTLE_FROM) / SETTLE, 0, 1)), arc = 1 - settled;
            return start.add(reach.scale(along)).add(ahead.scale(-BOW * side * side * arc)).add(0, -TILT * side * arc - SAG * (1 - side * side) * settled, 0);
        }

        Vec3 now(double along) {
            return on(along, age);
        }

        @Override
        public void tick() {
            if (age++ >= lifetime) {
                remove();
                return;
            }
            if (line != null && line.isRemoved() && age < breaks) {
                breaks = age;
                lifetime = age + BREAK - 1;
            }
            if (line == null || age >= breaks) return;
            if (age <= WRITE) {
                // The nib throws a drop ahead of itself, and a handful when it stops.
                Vec3 way = on(age / (double) WRITE, age).subtract(on((age - 0.5) / WRITE, age)).normalize();
                for (int i = age == WRITE ? 4 : 1; i > 0; i--) toss(age / (double) WRITE, way.scale(0.08 + random.nextDouble() * 0.16));
            } else if (age < WRITE + WET + THIN ? age % WET_DRIP == 0 : age % STRAND_DRIP == 0) {
                double along = 0.12 + 0.7 * random.nextDouble();
                Vec3 at = on(along, age);
                if (Minecraft.getInstance().particleEngine.createParticle(GiantWeaponContent.INK_DRIP.get(), at.x, at.y, at.z, 0, 0, 0) instanceof Drip drip) {
                    drip.stroke = this;
                    drip.along = along;
                }
            }
        }

        private void toss(double along, Vec3 speed) {
            Vec3 at = on(along, age);
            level.addParticle(GiantWeaponContent.INK_DRIP.get(), at.x, at.y, at.z, speed.x + random.triangle(0, 0.03),
                    speed.y + 0.04 + random.nextDouble() * 0.1, speed.z + random.triangle(0, 0.03));
        }

        private int frame() {
            if (age >= breaks) return FRAMES - BREAK + Math.min(BREAK - 1, age - breaks);
            return age < WRITE + WET + THIN ? age : WRITE + WET + THIN + (age - WRITE - WET - THIN) % STRAND;
        }

        @Override
        public void render(VertexConsumer out, Camera camera, float partialTick) {
            float now = age + partialTick;
            Vec3 eye = camera.getPosition();
            Vec3[] at = new Vec3[PARTS + 1], across = new Vec3[PARTS + 1];
            for (int i = 0; i <= PARTS; i++) at[i] = on(i / (double) PARTS, now).subtract(eye);
            // The ink is spread over the length that the viewer sees, and the strip is as much narrower as that length is
            // shorter. So its pixels stay square when it is seen from the side.
            double[] seen = new double[PARTS + 1];
            double length = 0;
            for (int i = 0; i < PARTS; i++) {
                Vec3 way = at[i + 1].subtract(at[i]);
                seen[i + 1] = seen[i] + way.cross(at[i].add(at[i + 1]).normalize()).length();
                length += way.length();
            }
            double whole = Math.max(seen[PARTS], 1.0E-4), wide = PIXEL * Math.max(NARROWEST, whole / length);
            for (int i = 0; i <= PARTS; i++) {
                Vec3 way = at[Math.min(PARTS, i + 1)].subtract(at[Math.max(0, i - 1)]);
                across[i] = way.cross(at[i]).normalize().scale(wide);
            }
            // The lit edge of the sheet stays on top, from whichever side the stroke is seen.
            boolean upright = across[PARTS / 2].dot(new Vec3(camera.getUpVector())) >= 0;
            int light = getLightColor(partialTick), frame = frame();
            float left = upright ? HIGH - MIDDLE : MIDDLE;
            float low = sprite.getV((frame + (upright ? 1 : 0)) / (float) FRAMES), high = sprite.getV((frame + (upright ? 0 : 1)) / (float) FRAMES);
            for (int i = 0; i < PARTS; i++) {
                float u0 = sprite.getU((float) (seen[i] / whole)), u1 = sprite.getU((float) (seen[i + 1] / whole));
                corner(out, at[i].subtract(across[i].scale(left)), u0, low, light);
                corner(out, at[i + 1].subtract(across[i + 1].scale(left)), u1, low, light);
                corner(out, at[i + 1].add(across[i + 1].scale(HIGH - left)), u1, high, light);
                corner(out, at[i].add(across[i].scale(HIGH - left)), u0, high, light);
            }
        }

        private void corner(VertexConsumer out, Vec3 at, float u, float v, int light) {
            out.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, v).setColor(rCol, gCol, bCol, alpha).setLight(light);
        }

        @Override
        public AABB getRenderBoundingBox(float partialTick) {
            return getBoundingBox();
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** A square particle that shows one cell of a sheet, at one sixteenth of a block per pixel. */
    private abstract static class Sheet extends TextureSheetParticle {
        private static final int CELL = 16;
        private final int columns, rows;
        int column, row;

        Sheet(ClientLevel level, SpriteSet sprites, double x, double y, double z, int columns, int rows) {
            super(level, x, y, z);
            this.columns = columns;
            this.rows = rows;
            quadSize = CELL / 32F;
            hasPhysics = false;
            pickSprite(sprites);
        }

        @Override
        protected float getU0() {
            return sprite.getU(column / (float) columns);
        }

        @Override
        protected float getU1() {
            return sprite.getU((column + 1) / (float) columns);
        }

        @Override
        protected float getV0() {
            return sprite.getV(row / (float) rows);
        }

        @Override
        protected float getV1() {
            return sprite.getV((row + 1) / (float) rows);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        /** Starts a tick. False when the particle's time is up. */
        boolean older() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ < lifetime) return true;
            remove();
            return false;
        }
    }

    /** A thread that grows out of the stroke until its bead lets go. */
    private static final class Drip extends Sheet {
        private static final int HANGING = 14, LONGEST = 12, SPRING = 4;
        private static final double ROOT = 7 * PIXEL;
        private final SpriteSet sprites;
        /** What it hangs from, and where. */
        @Nullable
        private Stroke stroke;
        private double along;

        Drip(ClientLevel level, SpriteSet sprites, double x, double y, double z) {
            super(level, sprites, x, y - ROOT, z, Drop.CELLS, 1);
            this.sprites = sprites;
            lifetime = HANGING + SPRING - 1;
        }

        @Override
        public void tick() {
            if (!older()) return;
            if (stroke != null) {
                Vec3 at = stroke.now(along);
                setPos(at.x, at.y - ROOT, at.z);
            }
            // Slow at first, then the weight of the bead pulls it out.
            float pulled = Math.min(1, age / (float) HANGING);
            column = age < HANGING ? Math.min(LONGEST - 1, (int) (pulled * (0.6F + 0.5F * pulled) * LONGEST)) : LONGEST + age - HANGING;
            if (age == HANGING) Minecraft.getInstance().particleEngine.add(new Drop(level, sprites, x, y - 4.5 * PIXEL, z, new Vec3(0, -0.03, 0), false));
        }
    }

    /** Ink in the air. It ends as a splat, or fades when it finds no ground. */
    private static final class Drop extends Sheet {
        static final int CELLS = 22;
        private static final int ROUND = 16, LONG = 17, LONGER = 18, FLECK = 19, FADE = 10;
        private final boolean fleck;

        Drop(ClientLevel level, SpriteSet sprites, double x, double y, double z, Vec3 speed, boolean fleck) {
            super(level, sprites, x, y, z, CELLS, 1);
            setSize(0.1F, 0.1F);
            setPos(x, y, z);
            xd = speed.x;
            yd = speed.y;
            zd = speed.z;
            hasPhysics = true;
            this.fleck = fleck;
            column = fleck ? FLECK + random.nextInt(3) : ROUND;
            lifetime = 40;
        }

        @Override
        public void tick() {
            if (!older()) return;
            yd -= 0.035;
            move(xd, yd, zd);
            xd *= 0.96;
            yd *= 0.98;
            zd *= 0.96;
            if (!fleck) column = yd > -0.12 ? ROUND : yd > -0.24 ? LONG : LONGER;
            alpha = Math.min(1, (lifetime - age) / (float) FADE);
            if (onGround) {
                level.addParticle(GiantWeaponContent.INK_SPLAT.get(), x, y + 0.015 + random.nextFloat() * 0.01, z, 0, 0, 0);
                remove();
            } else if (!level.getFluidState(BlockPos.containing(x, y, z)).isEmpty()) remove();
        }
    }

    /** Ink on the ground. It lies flat like the giant's own pools, sends out one ripple and dries from the edge in. */
    private static final class Splat extends Sheet {
        private static final int FRAMES = 20, SHAPES = 3;

        Splat(ClientLevel level, SpriteSet sprites, double x, double y, double z) {
            super(level, sprites, x, y, z, FRAMES, SHAPES);
            row = random.nextInt(SHAPES);
            lifetime = FRAMES - 1;
        }

        @Override
        public void tick() {
            if (!older()) return;
            column = Math.min(FRAMES - 1, age);
            alpha = Math.min(1, (FRAMES - age) / 6F);
        }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            return (turn, camera, partialTick) -> turn.rotationX(-Mth.HALF_PI);
        }
    }
}
