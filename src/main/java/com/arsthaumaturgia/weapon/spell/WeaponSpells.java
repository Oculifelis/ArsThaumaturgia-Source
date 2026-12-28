package com.arsthaumaturgia.weapon.spell;

import com.arsthaumaturgia.item.SpellboundGear;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.HashSet;
import java.util.Set;

/**
 * The spell a weapon carries. A weapon in {@code ars_thaumaturgia:spellbound_gear} is given its spell at the
 * Scribe's Table (see {@link SpellboundGear}), which also sets the price in Vis and the time between two casts.
 * A weapon with no spell only does its own damage.
 */
public final class WeaponSpells {
    private static final String NEXT_CAST = "ars_thaumaturgia:next_weapon_cast/";

    private WeaponSpells() {}

    /**
     * One swing, throw or beam that can strike several creatures. To the cooldown it is one cast, so once its first spell
     * went off it casts on every other creature too, each time for the full price. A Self spell always lands
     * on the holder, so it waits for the cooldown.
     */
    public static final class Move {
        private final Set<Integer> reached = new HashSet<>();

        /** Whether a running cooldown keeps this move from casting on the creature. */
        public boolean waits(Entity receiver) {
            return reached.isEmpty() || reached.contains(receiver.getId());
        }

        public void reached(Entity receiver) {
            reached.add(receiver.getId());
        }
    }

    /** Casts the weapon's spell on a creature it just struck. True when a spell was paid for and cast. */
    public static boolean struck(ServerPlayer player, ItemStack weapon, LivingEntity target) {
        return struck(player, weapon, target, new Move());
    }

    /** The same for one of the creatures that a single move strikes. */
    public static boolean struck(ServerPlayer player, ItemStack weapon, LivingEntity target, Move move) {
        Spell spell = SpellboundGear.spell(weapon);
        if (spell == null) return false;
        LivingEntity receiver = receiver(player, spell, target);
        boolean[] cast = {false};
        onReceiver(receiver, target, () -> cast[0] = castOwn(player, weapon, new EntityHitResult(receiver), move.waits(receiver)));
        if (cast[0]) move.reached(receiver);
        return cast[0];
    }

    /** Casts the weapon's spell on the spot it hit. For a creature the weapon just hurt, use {@link #struck}. */
    public static boolean cast(ServerPlayer player, ItemStack weapon, HitResult hit) {
        return SpellboundGear.spell(weapon) != null && castOwn(player, weapon, hit, true);
    }

    private static boolean castOwn(ServerPlayer player, ItemStack weapon, HitResult hit, boolean waits) {
        // An item cooldown would also hold back the weapon's own swing or throw, so the time is kept on the player.
        String key = NEXT_CAST + BuiltInRegistries.ITEM.getKey(weapon.getItem());
        var data = player.getPersistentData();
        long now = player.serverLevel().getGameTime();
        long before = data.getLong(key);
        if (waits && before > now) return false;
        // Set before the cast: the spell's own damage can come back here through a damage event.
        data.putLong(key, now + SpellboundGear.cooldown());
        Spell spell = SpellboundGear.spell(weapon);
        if (SpellboundGear.release(player, weapon, spell, aim(player, spell, hit))) return true;
        data.putLong(key, before);
        return false;
    }

    /** Who the spell lands on: the creature the weapon struck, or for a Self spell the one who holds the weapon. */
    public static LivingEntity receiver(ServerPlayer player, Spell spell, LivingEntity target) {
        return spell.getCastMethod() instanceof MethodSelf ? player : target;
    }

    /** Runs a spell on its receiver. Only the creature that was just struck has a hurt cooldown to look past. */
    public static void onReceiver(LivingEntity receiver, LivingEntity struck, Runnable spell) {
        if (receiver == struck) SpellboundGear.resolveOnStruck(struck, spell);
        else spell.run();
    }

    /** A Self spell belongs on the one who holds the weapon. */
    private static HitResult aim(ServerPlayer player, Spell spell, HitResult hit) {
        return spell.getCastMethod() instanceof MethodSelf ? new EntityHitResult(player) : hit;
    }
}
