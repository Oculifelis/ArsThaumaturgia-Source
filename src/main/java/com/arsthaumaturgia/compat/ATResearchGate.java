package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.config.ATConfig;
import com.arsthaumaturgia.data.ATProgression;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Checks Thaumonomicon research gating when enabled by server config.
 */
public final class ATResearchGate {
    private static final Set<ResourceLocation> UNKNOWN = ConcurrentHashMap.newKeySet();

    private ATResearchGate() {}

    public static boolean hasCompletedResearch(Player player, ResourceLocation researchId) {
        if (bypassesResearch(player) || !exists(player, researchId)) return true;
        var research = PlayerResearchAccess.of(player);
        return research != null && research.hasCompleted(researchId);
    }

    /** The chapter that still keeps this player from using the thing, from the {@code research_gates} files. */
    public static Optional<ResourceLocation> missingChapter(Player player, String kind, ResourceLocation thing) {
        return ATProgression.chapterFor(kind, thing).filter(chapter -> !hasCompletedResearch(player, chapter));
    }

    /** A chapter that is not in the book, because its feature is off or a pack removed it, can not lock anything. */
    public static boolean exists(Level level, ResourceLocation researchId) {
        boolean exists = level.registryAccess().registry(IResearchEntry.REGISTRY_KEY)
                .map(entries -> entries.containsKey(researchId)).orElse(false);
        if (!exists && UNKNOWN.add(researchId)) {
            ArsThaumaturgia.LOGGER.warn("Research {} is not loaded, so nothing waits for it", researchId);
        }
        return exists;
    }

    private static boolean exists(Player player, ResourceLocation researchId) {
        return exists(player.level(), researchId);
    }

    private static boolean bypassesResearch(Player player) {
        return player == null || player.getAbilities().instabuild || !isEnabled();
    }

    public static boolean isEnabled() {
        return !ATConfig.SERVER_SPEC.isLoaded() || ATConfig.REQUIRE_RESEARCH_GATING.get();
    }

    public static void showRequired(Player player, ResourceLocation id) {
        player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.research_chapter_required", title(id)), true);
    }

    public static Component title(ResourceLocation id) {
        return Component.translatable("research." + id.getNamespace() + "." + id.getPath() + ".title");
    }
}
