package com.arsthaumaturgia.critter;

import com.hollingsworth.arsnouveau.common.entity.familiar.FamiliarEntity;
import net.minecraft.world.entity.LivingEntity;

/** Finds a player's bound familiar. */
final class BoundFamiliar {
    private static final double CLIENT_RANGE = 64.0;

    private BoundFamiliar() {}

    /**
     * True when the player has a living familiar of this kind. The server thread changes Ars Nouveau's own list, so the
     * client looks at the familiars it can see instead.
     */
    static boolean has(LivingEntity player, Class<? extends FamiliarEntity> kind) {
        if (player.level().isClientSide()) return inSight(player, kind);
        for (FamiliarEntity f : FamiliarEntity.FAMILIAR_SET) {
            if (kind.isInstance(f) && !f.isRemoved() && player.getUUID().equals(f.getOwnerID())) return true;
        }
        return false;
    }

    private static boolean inSight(LivingEntity player, Class<? extends FamiliarEntity> kind) {
        return !player.level().getEntitiesOfClass(kind, player.getBoundingBox().inflate(CLIENT_RANGE),
                f -> !f.isRemoved() && player.getUUID().equals(f.getOwnerID())).isEmpty();
    }
}
