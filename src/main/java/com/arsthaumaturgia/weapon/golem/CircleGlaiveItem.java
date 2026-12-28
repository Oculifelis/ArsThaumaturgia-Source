package com.arsthaumaturgia.weapon.golem;

import com.arsthaumaturgia.piece.PieceData;
import com.fundamentum.damage.Elements;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Circle Glaive. Each swing draws a quarter of a spell circle: fire, water, earth, then air. The fourth closes it on the
 * creature it hit, or on the one ahead, with all four elements and the held spell. With nobody there the last quarter waits.
 */
public class CircleGlaiveItem extends BossWeaponItem {
    private static final int[] COLORS = {0xF0642D, 0x4696F0, 0x6EBE46, 0xF0E6A0};

    /** The quarters drawn so far, and the game time of the last one. */
    public record Circle(int quarters, long drawnAt) {
        public static final Codec<Circle> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 3).fieldOf("quarters").forGetter(Circle::quarters),
                Codec.LONG.fieldOf("drawn_at").forGetter(Circle::drawnAt)).apply(i, Circle::new));
        public static final StreamCodec<ByteBuf, Circle> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Circle::quarters, ByteBufCodecs.VAR_LONG, Circle::drawnAt, Circle::new);
    }

    public CircleGlaiveItem(Properties properties) {
        super(properties);
    }

    /** Quarters that have not faded yet, 0 to 3. */
    public static int quarters(ItemStack stack, long now) {
        Circle circle = stack.get(GolemWeaponContent.CIRCLE.get());
        if (circle == null) return 0;
        long age = now - circle.drawnAt();
        return age < 0 || age > PieceData.whole("fourfold_glaive.fade_ticks") ? 0 : circle.quarters();
    }

    @Override
    protected void swung(ServerPlayer player, ItemStack stack, @Nullable LivingEntity struck) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        int quarter = quarters(stack, now);
        draw(level, player, quarter);
        if (quarter < 3) {
            stack.set(GolemWeaponContent.CIRCLE.get(), new Circle(quarter + 1, now));
            return;
        }
        LivingEntity target = struck != null && struck.isAlive() ? struck : ahead(player);
        if (target == null) {
            stack.set(GolemWeaponContent.CIRCLE.get(), new Circle(3, now));
            return;
        }
        stack.remove(GolemWeaponContent.CIRCLE.get());
        close(player, stack, target);
    }

    private static void close(ServerPlayer player, ItemStack stack, LivingEntity target) {
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < 4; i++) draw(level, player, i);
        level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        WeaponBurst.hurt(target, new CircleSource(level.damageSources().indirectMagic(player, player)), 4 * (float) PieceData.number("fourfold_glaive.element_damage"));
        if (target.isAlive()) {
            target.igniteForSeconds(4);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), player);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80), player);
            target.push(0, 0.5, 0);
            target.hurtMarked = true;
        }
        WeaponBurst.cast(player, stack, List.of(target));
    }

    /** The closed circle's magic, told apart so that it can count as its four elements and start reactions. */
    private static final class CircleSource extends DamageSource {
        private CircleSource(DamageSource magic) {
            super(magic.typeHolder(), magic.getDirectEntity(), magic.getEntity());
        }
    }

    static boolean strikesWith(Elements.Element element, DamageSource source) {
        return source instanceof CircleSource
                && (element == Elements.FIRE || element == Elements.WATER || element == Elements.EARTH || element == Elements.AIR);
    }

    @Nullable
    private static LivingEntity ahead(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(PieceData.number("fourfold_glaive.range")));
        end = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.5),
                e -> e instanceof LivingEntity living && WeaponBurst.foe(player, living), 0.5F);
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    /** One quarter of the circle in front of the player, in its element's colour. */
    static void draw(ServerLevel level, ServerPlayer player, int quarter) {
        Vec3 look = player.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
        Vec3 up = right.cross(look);
        Vec3 middle = player.getEyePosition().add(look.scale(1.8));
        var dust = new DustParticleOptions(Vec3.fromRGB24(COLORS[quarter]).toVector3f(), 1.0F);
        for (int i = 0; i <= 8; i++) {
            double turn = Math.PI / 2 * (quarter + i / 8.0);
            Vec3 at = middle.add(right.scale(Math.sin(turn) * 1.2)).add(up.scale(Math.cos(turn) * 1.2));
            level.sendParticles(dust, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }
}
