package com.arsthaumaturgia.compat;

import com.arsthaumaturgia.data.ATProgression;
import com.hollingsworth.arsnouveau.api.imbuement_chamber.IImbuementRecipe;
import com.hollingsworth.arsnouveau.common.block.tile.ImbuementTile;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

/**
 * Imbuement recipes that wait for a chapter. The Imbuement Chamber works on its own, so it remembers which chapters the
 * player who set the item down still misses. Hoppers have no research and fill it as before.
 */
public final class ImbuementResearch {
    private static final String MISSING = "ars_thaumaturgia:missing_chapters";

    private ImbuementResearch() {}

    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof ImbuementTile chamber)) return;
        Player player = event.getEntity();
        if (player.isSpectator() || event.getUseBlock().isFalse() || event.getHand() != InteractionHand.MAIN_HAND) return;
        // A sneaking player with something in hand does not use the chamber.
        if (player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) return;
        ItemStack held = event.getItemStack();
        ListTag missing = held.isEmpty() ? new ListTag() : missing(player);
        if (missing.isEmpty()) {
            if (!event.getLevel().isClientSide()) chamber.getPersistentData().remove(MISSING);
            return;
        }
        // With something inside, the click takes that out first.
        var chapter = !chamber.stack.isEmpty() ? Optional.<ResourceLocation>empty() : recipeFor(chamber, held).flatMap(id -> ATResearchGate.missingChapter(player, ATProgression.IMBUEMENT, id));
        if (chapter.isPresent()) {
            if (!event.getLevel().isClientSide()) ATResearchGate.showRequired(player, chapter.get());
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if (!event.getLevel().isClientSide()) chamber.getPersistentData().put(MISSING, missing);
    }

    /** False while the item in the chamber was set down by a player who has not finished the recipe's chapter. */
    public static boolean allowed(ImbuementTile chamber, ResourceLocation recipe) {
        if (!chamber.getPersistentData().contains(MISSING, Tag.TAG_LIST) || !ATResearchGate.isEnabled()) return true;
        var chapter = ATProgression.chapterFor(ATProgression.IMBUEMENT, recipe);
        return chapter.isEmpty() || !chamber.getPersistentData().getList(MISSING, Tag.TAG_STRING).contains(StringTag.valueOf(chapter.get().toString()));
    }

    /** Once the chamber is empty, the next item can come from a hopper or from someone else. */
    public static void emptied(ImbuementTile chamber) {
        if (chamber.stack.isEmpty()) chamber.getPersistentData().remove(MISSING);
    }

    private static ListTag missing(Player player) {
        ListTag out = new ListTag();
        ATProgression.GATES.entries().forEach((id, gates) -> {
            if (!id.getPath().equals(ATProgression.IMBUEMENT)) return;
            gates.values().stream().distinct().filter(chapter -> !ATResearchGate.hasCompletedResearch(player, chapter))
                    .forEach(chapter -> out.add(StringTag.valueOf(chapter.toString())));
        });
        return out;
    }

    /** What the chamber would make of this item with the pedestals as they are. */
    private static Optional<ResourceLocation> recipeFor(ImbuementTile chamber, ItemStack held) {
        ItemStack inside = chamber.stack;
        chamber.stack = held;
        try {
            var recipe = IImbuementRecipe.getRecipe(chamber.getLevel(), chamber);
            return recipe == null ? Optional.empty() : Optional.of(recipe.id());
        } finally {
            chamber.stack = inside;
        }
    }
}
