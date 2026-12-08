package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.config.ATConfig;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Checks Thaumonomicon research gating when enabled by server config.
 */
public final class ATResearchGate {
    private ATResearchGate() {}

    public static boolean hasCompletedResearch(Player player, ResourceLocation researchId) {
        if (bypassesResearch(player)) return true;
        var research = PlayerResearchAccess.of(player);
        return research != null && research.hasCompleted(researchId);
    }

    private static boolean bypassesResearch(Player player) {
        return player == null || player.getAbilities().instabuild || !isEnabled();
    }

    public static boolean isEnabled() {
        return !ATConfig.SERVER_SPEC.isLoaded() || ATConfig.REQUIRE_RESEARCH_GATING.get();
    }

    public static void showRequired(Player player, ResourceLocation id) {
        Component title = Component.translatable("research." + id.getNamespace() + "." + id.getPath() + ".title");
        player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.research_chapter_required", title), true);
    }
}
