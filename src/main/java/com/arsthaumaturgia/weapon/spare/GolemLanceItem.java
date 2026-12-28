package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.fx.ATFx;
import com.arsthaumaturgia.piece.PieceData;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.hollingsworth.arsnouveau.client.particle.GlowParticleData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lance C. A full draw fires a straight beam of Source that passes through every creature up to the first block. Sneaking
 * throws the lance instead (Fundamentum's spear throw, {@code fundamentum/spear_throws/golem_lance.json}).
 */
public class GolemLanceItem extends ChargedLanceItem {
    public static final int DRAW_TICKS = 20;

    public GolemLanceItem(Properties properties) {
        super(properties, DRAW_TICKS, "tooltip.ars_thaumaturgia.golem_lance");
    }

    @Override
    protected void release(ServerLevel level, ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        player.getCooldowns().addCooldown(this, PieceData.whole("boss_lances.beam_cooldown"));
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getLookAngle().scale(PieceData.number("boss_lances.beam_range")));
        to = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        beam(level, from, to);
        level.playSound(null, player, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.7F);
        float damage = (float) PieceData.number("boss_lances.beam_damage");
        var move = new WeaponSpells.Move();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1), e -> foe(player, e))) {
            AABB box = target.getBoundingBox().inflate(0.3);
            if ((box.contains(from) || box.clip(from, to).isPresent()) && target.hurt(level.damageSources().indirectMagic(player, player), damage)) {
                WeaponSpells.struck(player, stack, target, move);
            }
        }
        wear(player, hand, stack);
    }

    private static void beam(ServerLevel level, Vec3 from, Vec3 to) {
        if (!ATFx.enabled()) return;
        var glow = GlowParticleData.createData(ATFx.SOURCE_VIOLET, 0.3F, 0.95F, 16);
        Vec3 start = from.add(0, -0.25, 0);
        int steps = Math.max(1, (int) (start.distanceTo(to) * 3));
        for (int i = 2; i <= steps; i++) {
            Vec3 at = start.lerp(to, (double) i / steps);
            level.sendParticles(glow, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }
}
