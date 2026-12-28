package com.arsthaumaturgia.ritual;

import com.arsthaumaturgia.boss.golem.EmptyGolemBodyBlock;
import com.arsthaumaturgia.boss.serpent.SerpentCall;
import com.arsthaumaturgia.compat.ATResearchGate;
import com.arsthaumaturgia.data.ATProgression;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The chapters a Ritual Brazier waits for. Redstone and a golem with a Ritual Seal have no research of their own, so the brazier
 * goes by the player who placed it or used it last. It also keeps the chapters that player had finished, for when they are offline.
 */
public final class BrazierResearch {
    private static final String USER = "ars_thaumaturgia:user";
    private static final String NAME = "ars_thaumaturgia:user_name";
    private static final String FINISHED = "ars_thaumaturgia:user_chapters";

    private BrazierResearch() {}

    // --- whose research counts ---

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel().getBlockEntity(event.getPos()) instanceof RitualBrazierTile brazier) {
            remember(brazier, player);
        }
    }

    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || event.getUseBlock() == TriState.FALSE) return;
        // A sneaking player with something in hand puts it against the brazier and does not use it.
        if (player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) return;
        if (event.getLevel().getBlockEntity(event.getPos()) instanceof RitualBrazierTile brazier) remember(brazier, player);
    }

    private static void remember(RitualBrazierTile brazier, ServerPlayer player) {
        if (player instanceof FakePlayer) return;
        CompoundTag data = brazier.getPersistentData();
        data.putUUID(USER, player.getUUID());
        data.putString(NAME, player.getGameProfile().getName());
        ListTag finished = new ListTag();
        var research = PlayerResearchAccess.of(player);
        if (research != null) {
            ATProgression.GATES.entries().forEach((id, gates) -> {
                if (!id.getPath().equals(ATProgression.RITUALS) && !id.getPath().equals(ATProgression.SUMMONING)) return;
                gates.values().stream().distinct().filter(research::hasCompleted).forEach(chapter -> finished.add(StringTag.valueOf(chapter.toString())));
            });
        }
        data.put(FINISHED, finished);
        brazier.setChanged();
    }

    // --- the check ---

    /** The chapters for the ritual in the brazier, its offering and the boss it would bring. */
    private static List<ResourceLocation> needed(RitualBrazierTile brazier) {
        List<ResourceLocation> out = new ArrayList<>();
        ATProgression.chapterFor(ATProgression.RITUALS, brazier.ritual.getRegistryName()).ifPresent(out::add);
        SummonResearch.chapter(brazier.getLevel(), brazier.ritual).ifPresent(out::add);
        SerpentCall.chapter(brazier.ritual).ifPresent(out::add);
        EmptyGolemBodyBlock.chapter(brazier).ifPresent(out::add);
        return out;
    }

    /** True if the ritual may start. Without a player, or with another mod's stand-in for one, the brazier's last user counts. */
    public static boolean mayStart(RitualBrazierTile brazier, @Nullable Player player) {
        if (brazier.ritual == null || brazier.getLevel() == null) return true;
        for (ResourceLocation chapter : needed(brazier)) {
            if (player == null || player instanceof FakePlayer) {
                if (!userKnows(brazier, chapter)) return false;
            } else if (!ATResearchGate.hasCompletedResearch(player, chapter)) {
                // Both sides stop here, or the client would show a ritual that never started.
                if (!player.level().isClientSide()) ATResearchGate.showRequired(player, chapter);
                return false;
            }
        }
        return true;
    }

    /** Whether the brazier's last user has finished this chapter. Players close by see why not. */
    public static boolean userKnows(RitualBrazierTile brazier, ResourceLocation chapter) {
        Level level = brazier.getLevel();
        if (!(level instanceof ServerLevel server) || !ATResearchGate.isEnabled() || !ATResearchGate.exists(level, chapter)) return true;
        CompoundTag data = brazier.getPersistentData();
        if (!data.hasUUID(USER)) {
            refuse(server, brazier, Component.translatable("message.ars_thaumaturgia.brazier_unused", ATResearchGate.title(chapter)));
            return false;
        }
        ServerPlayer user = server.getServer().getPlayerList().getPlayer(data.getUUID(USER));
        if (user != null) remember(brazier, user);
        boolean knows = user != null ? ATResearchGate.hasCompletedResearch(user, chapter)
                : data.getList(FINISHED, Tag.TAG_STRING).contains(StringTag.valueOf(chapter.toString()));
        if (!knows) refuse(server, brazier, Component.translatable("message.ars_thaumaturgia.brazier_user_research", data.getString(NAME), ATResearchGate.title(chapter)));
        return knows;
    }

    private static void refuse(ServerLevel level, RitualBrazierTile brazier, Component why) {
        var pos = brazier.getBlockPos();
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 12, 0.15, 0.1, 0.15, 0.02);
        level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(16)).forEach(p -> p.displayClientMessage(why, true));
    }
}
