package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.leclowndu93150.thaumaturge.content.entity.WispEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** A Wisp is only bound for a player with its chapter. Redstone and golems start rituals with no player. */
public final class WispBinding {
    public static final ResourceLocation RITUAL = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "ritual_binding");
    public static final ResourceLocation RESEARCH = ArsThaumaturgia.id("familiar_wisp");

    private WispBinding() {}

    public static boolean allowed(Level level, @Nullable Player player) {
        if (!ATResearchGate.isEnabled()) return true;
        return player == null ? !ATResearchGate.exists(level, RESEARCH) : ATResearchGate.hasCompletedResearch(player, RESEARCH);
    }

    /** True when a Ritual of Binding would burn its tablet for nothing, because only Wisps are near and they may not be bound. */
    public static boolean wasted(Level level, BlockPos brazier, @Nullable ResourceLocation ritual, @Nullable Player player) {
        if (!RITUAL.equals(ritual) || allowed(level, player)) return false;
        boolean wisp = false;
        for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(brazier).inflate(5))) {
            if (entity instanceof WispEntity) wisp = true;
            else if (FamiliarRegistry.getFamiliarHolderMap().values().stream().anyMatch(holder -> holder.isEntity.test(entity))) return false;
        }
        return wisp;
    }
}
