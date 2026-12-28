package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.fundamentum.thrown.ThrownWeapon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** A thrown weapon that casts its spell on what it hits. */
public class SpellThrown extends ThrownWeapon {
    private final WeaponSpells.Move move = new WeaponSpells.Move();

    public SpellThrown(EntityType<? extends SpellThrown> type, Level level) {
        super(type, level);
    }

    @Override
    protected void onStrike(ServerLevel level, Entity target, boolean hurt) {
        if (hurt && target instanceof LivingEntity living && getOwner() instanceof ServerPlayer player) {
            WeaponSpells.struck(player, getWeaponItem(), living, move);
        }
    }
}
