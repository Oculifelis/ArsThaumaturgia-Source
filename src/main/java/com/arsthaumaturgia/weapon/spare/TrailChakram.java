package com.arsthaumaturgia.weapon.spare;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Chakram A in the air. On the way out it leaves a {@link ChakramTrail} about every block. */
public class TrailChakram extends SpellThrown {
    private static final double SPACING = 1.0;

    private @Nullable Vec3 last;

    public TrailChakram(EntityType<? extends TrailChakram> type, Level level) {
        super(type, level);
    }

    @Override
    protected void flightTick(ServerLevel level) {
        super.flightTick(level);
        if (returning() || !(getOwner() instanceof ServerPlayer player)) return;
        if (last != null && last.distanceToSqr(position()) < SPACING * SPACING) return;
        last = position();
        ChakramTrail.leave(level, player, last);
    }
}
