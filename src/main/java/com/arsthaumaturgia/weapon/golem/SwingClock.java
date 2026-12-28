package com.arsthaumaturgia.weapon.golem;

import net.minecraft.server.level.ServerPlayer;

/** When a player last made a swing that counted. Lives on the player and is not saved. */
public final class SwingClock {
    private long last = Long.MIN_VALUE / 2;

    SwingClock() {}

    /** True when enough of the attack delay has passed since the last counted swing, which this then becomes. */
    static boolean take(ServerPlayer player) {
        SwingClock clock = player.getData(GolemWeaponContent.SWING_CLOCK);
        long since = player.level().getGameTime() - clock.last;
        if (since >= 0 && since < player.getCurrentItemAttackStrengthDelay() * 0.9F) return false;
        mark(player);
        return true;
    }

    /** Starts the delay over without counting a swing. Call before a move that swings the arm by itself. */
    public static void mark(ServerPlayer player) {
        player.getData(GolemWeaponContent.SWING_CLOCK).last = player.level().getGameTime();
    }
}
