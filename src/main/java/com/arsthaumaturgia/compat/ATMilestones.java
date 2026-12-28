package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.hooks.FeatureHooks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATProgression;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.capability.ResearchFlag;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Turns Ars Nouveau advancements into hidden research, so chapters can ask for them. Research reaches the client by
 * itself, advancements that were never shown to a player do not.
 */
public final class ATMilestones {
    /** Milestones already logged as met for everyone since the last datapack load. */
    private static final Set<ResourceLocation> LOGGED = new HashSet<>();

    private ATMilestones() {}

    public static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation id = event.getAdvancement().id();
        for (var milestone : ATProgression.MILESTONES.entries().values()) {
            if (milestone.advancements().contains(id) && exists(player, milestone.research())) grant(player, milestone.research());
        }
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        check(player);
        if (!FeatureHooks.missingGates().isEmpty() && player.server.getPlayerList().isOp(player.getGameProfile())) {
            player.sendSystemMessage(Component.translatable("message.ars_thaumaturgia.features_off", String.join(", ", FeatureHooks.missingGates()))
                    .withStyle(ChatFormatting.RED));
        }
    }

    /** After {@code /reload}. A joining player also fires this event and is handled at login. */
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) return;
        LOGGED.clear();
        event.getPlayerList().getPlayers().forEach(ATMilestones::check);
    }

    /** Grants every milestone this player has reached. Milestones are never taken back. */
    public static void check(ServerPlayer player) {
        for (var entry : ATProgression.MILESTONES.entries().entrySet()) {
            if (!exists(player, entry.getValue().research())) continue;
            if (reached(player, entry.getKey(), entry.getValue())) grant(player, entry.getValue().research());
        }
    }

    /** Thaumaturge would complete an id that has no entry, and a milestone is never taken back. */
    private static boolean exists(ServerPlayer player, ResourceLocation research) {
        return player.registryAccess().registry(IResearchEntry.REGISTRY_KEY).map(r -> r.containsKey(research)).orElse(false);
    }

    private static boolean reached(ServerPlayer player, ResourceLocation id, ATProgression.Milestone milestone) {
        boolean exists = false;
        for (ResourceLocation advancement : milestone.advancements()) {
            var holder = player.server.getAdvancements().get(advancement);
            if (holder == null) continue;
            exists = true;
            if (player.getAdvancements().getOrStartProgress(holder).isDone()) return true;
        }
        if (exists) return false;
        if (LOGGED.add(id)) {
            ArsThaumaturgia.LOGGER.info("None of the advancements for milestone {} exist, so it counts as met: {}", id, milestone.advancements());
        }
        return true;
    }

    private static void grant(ServerPlayer player, ResourceLocation research) {
        var known = PlayerResearchAccess.of(player);
        if (known == null || known.hasCompleted(research)) return;
        if (!ResearchManager.complete(player, research)) return;
        // The advancement has its own toast, so the book stays quiet about it.
        known.removeFlag(research, ResearchFlag.POPUP);
        known.removeFlag(research, ResearchFlag.RESEARCH);
        known.queueSync(player);
    }
}
