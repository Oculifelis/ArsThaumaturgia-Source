package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.data.ATCritterTables;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/** The creatures with a job in a Containment Jar go in only for a player with the chapter, whichever way they get there. */
public final class JarResearch {
    public static final ResourceLocation RESEARCH = ArsThaumaturgia.id("critter_jars");

    private JarResearch() {}

    /** Redstone and golems start rituals with no player, so those catch no creature the chapter covers. */
    public static boolean allowed(Level level, @Nullable Player player) {
        if (!ATFeatures.CRITTERS.on() || !ATResearchGate.isEnabled()) return true;
        return player == null ? !ATResearchGate.exists(level, RESEARCH) : ATResearchGate.hasCompletedResearch(player, RESEARCH);
    }

    public static boolean covers(EntityType<?> type) {
        return ATCritterTables.mobJar(BuiltInRegistries.ENTITY_TYPE.getKey(type)) != null;
    }

    /** Whether a Ritual of Containment may catch these creatures. Tells the player when one stands in reach and it may not. */
    public static boolean startCapture(Level level, BlockPos brazier, @Nullable Player player) {
        if (level == null || level.isClientSide() || allowed(level, player)) return true;
        if (player != null && !level.getEntitiesOfClass(Entity.class, new AABB(brazier).inflate(8), e -> covers(e.getType())).isEmpty()) {
            ATResearchGate.showRequired(player, RESEARCH);
        }
        return false;
    }

    /** A spawn egg fills an empty jar in place. */
    public static void onSpawnEgg(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide() || !(event.getItemStack().getItem() instanceof SpawnEggItem egg)
                || !(event.getLevel().getBlockEntity(event.getPos()) instanceof MobJarTile jar) || jar.getEntity() != null
                || !covers(egg.getType(event.getItemStack())) || allowed(event.getLevel(), event.getEntity())) return;
        ATResearchGate.showRequired(event.getEntity(), RESEARCH);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }
}
