package com.arsthaumaturgia.weapon.flail;

import com.arsthaumaturgia.weapon.spell.WeaponSpells;
import com.fundamentum.flail.FlailHit;
import com.fundamentum.flail.FlailHooks;
import com.fundamentum.flail.FlailSpec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** What a Prism Flail hit does on top of its damage. Damage already grows with the head's speed in Fundamentum. */
final class PrismFlailHooks implements FlailHooks {
    /** The hit being dealt. {@link #landed} follows at once when it hurts, and does not know the speed itself. */
    private FlailHit blow;

    @Override
    public void hit(FlailHit hit) {
        blow = hit;
    }

    @Override
    public void landed(ServerPlayer player, ItemStack stack, FlailSpec spec, LivingEntity target, float dealt) {
        FlailHit hit = blow;
        blow = null;
        if (hit != null && hit.player == player && hit.target == target && !hit.chain && PrismBeams.fast(spec, hit.speed)) {
            PrismBeams.split(player, target, hit.contact, dealt);
        }
        WeaponSpells.struck(player, stack, target);
    }
}
