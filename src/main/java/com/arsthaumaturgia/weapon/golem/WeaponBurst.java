package com.arsthaumaturgia.weapon.golem;

import com.arsthaumaturgia.item.SpellboundGear;
import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Moves that strike several creatures at once. */
public final class WeaponBurst {
    private WeaponBurst() {}

    /** Whether a weapon's own move may hurt this creature: never its owner, their pets, summons or team, nor players when that is off. */
    public static boolean foe(ServerPlayer player, LivingEntity target) {
        if (target == player || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand || player.isAlliedTo(target)) return false;
        if (target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) return false;
        return !(target instanceof Player other) || player.canHarmPlayer(other);
    }

    public static List<LivingEntity> foes(ServerPlayer player, AABB box) {
        return player.level().getEntitiesOfClass(LivingEntity.class, box, e -> foe(player, e));
    }

    /** Hurts a creature even while the cooldown of the last hit still runs. */
    public static boolean hurt(LivingEntity target, DamageSource source, float amount) {
        if (amount <= 0) return false;
        var window = SpellboundGear.HurtWindow.lift(target);
        boolean hurt = target.hurt(source, amount);
        window.restore();
        return hurt;
    }

    /**
     * Casts the weapon's spell on each of them and returns how many times it went off. Every cast is paid for.
     */
    public static int cast(ServerPlayer player, ItemStack weapon, List<LivingEntity> targets) {
        return cast(player, weapon, targets, new WeaponSpells.Move());
    }

    /** The same for a move that strikes over several ticks. */
    public static int cast(ServerPlayer player, ItemStack weapon, List<LivingEntity> targets, WeaponSpells.Move move) {
        int reached = 0;
        for (LivingEntity target : targets) {
            if (!target.isAlive()) continue;
            if (!WeaponSpells.struck(player, weapon, target, move)) break;
            reached++;
        }
        return reached;
    }
}
