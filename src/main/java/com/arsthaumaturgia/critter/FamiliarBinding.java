package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.leclowndu93150.thaumaturge.content.entity.EntityPech;
import com.leclowndu93150.thaumaturge.content.entity.WispEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** A Wisp or a Pech is only bound for a player with its chapter. Redstone and golems start rituals with no player. */
public final class FamiliarBinding {
    public static final ResourceLocation RITUAL = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "ritual_binding");
    public static final ResourceLocation WISP = ArsThaumaturgia.id("familiar_wisp");
    public static final ResourceLocation PECH = ArsThaumaturgia.id("familiar_pech");

    private FamiliarBinding() {}

    /** The chapter this creature waits for, if it waits for one. */
    public static @Nullable ResourceLocation chapter(Entity entity) {
        return entity instanceof WispEntity ? WISP : entity instanceof EntityPech ? PECH : null;
    }

    public static boolean allowed(Level level, @Nullable Player player, ResourceLocation chapter) {
        if (!ATResearchGate.isEnabled()) return true;
        return player == null ? !ATResearchGate.exists(level, chapter) : ATResearchGate.hasCompletedResearch(player, chapter);
    }

    /** The missing chapter when a Ritual of Binding would burn its tablet for nothing, because nothing near may be bound. */
    public static Optional<ResourceLocation> wasted(Level level, BlockPos brazier, @Nullable ResourceLocation ritual, @Nullable Player player) {
        if (!RITUAL.equals(ritual)) return Optional.empty();
        ResourceLocation missing = null;
        for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(brazier).inflate(5))) {
            if (FamiliarRegistry.getFamiliarHolderMap().values().stream().noneMatch(holder -> holder.isEntity.test(entity))) continue;
            ResourceLocation chapter = chapter(entity);
            if (chapter == null || allowed(level, player, chapter)) return Optional.empty();
            missing = chapter;
        }
        return Optional.ofNullable(missing);
    }
}
