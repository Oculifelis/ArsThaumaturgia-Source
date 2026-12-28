package com.arsthaumaturgia.weapon.spare;

import com.fundamentum.thrown.ThrownWeapon;
import com.fundamentum.thrown.ThrownWeapons;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/** Throws the held weapon, and puts it back as it was when a claim or another mod keeps the thrown one out of the world. */
public final class CheckedThrow {
    private CheckedThrow() {}

    /** What flies now, on the server. Null when nothing does: it was refused, or the weapon broke. */
    @Nullable
    public static ThrownWeapon from(Level level, Player player, InteractionHand hand, BiFunction<Level, ItemStack, ? extends ThrownWeapon> make) {
        ItemStack before = player.getItemInHand(hand).copy();
        ThrownWeapon[] thrown = {null};
        ThrownWeapons.throwFrom(level, player, hand, (world, stack) -> thrown[0] = make.apply(world, stack));
        if (thrown[0] == null || thrown[0].isAddedToLevel()) return thrown[0];
        player.setItemInHand(hand, before);
        // The client has emptied its own hand already, and for the server nothing changed that it would send.
        if (player instanceof ServerPlayer server) server.containerMenu.sendAllDataToRemote();
        return null;
    }
}
