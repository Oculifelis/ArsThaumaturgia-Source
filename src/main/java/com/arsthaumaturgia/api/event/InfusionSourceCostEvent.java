package com.arsthaumaturgia.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.Nullable;

/**
 * Posted on {@code NeoForge.EVENT_BUS} when a Thaumaturge Infusion Matrix starts a craft, after the Source cost has
 * been read from the {@code ars_thaumaturgia/infusion_source} data table and scaled by the config multiplier.
 * Listeners may change the cost with {@link #setCost(int)}; zero removes the Source cost for this craft.
 * The event fires even when the table has no entry for the recipe (base cost zero), so other mods can add a cost.
 * It does not fire when infusion Source costs are switched off in the server config.
 */
public class InfusionSourceCostEvent extends Event {
    private final ServerLevel level;
    private final BlockPos matrixPos;
    private final @Nullable Player player;
    private final ResourceLocation recipeId;
    private final int baseCost;
    private int cost;

    public InfusionSourceCostEvent(ServerLevel level, BlockPos matrixPos, @Nullable Player player, ResourceLocation recipeId, int baseCost, int cost) {
        this.level = level;
        this.matrixPos = matrixPos;
        this.player = player;
        this.recipeId = recipeId;
        this.baseCost = baseCost;
        this.cost = cost;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public BlockPos getMatrixPos() {
        return matrixPos;
    }

    /** The player who started the craft, if any. */
    public @Nullable Player getPlayer() {
        return player;
    }

    public ResourceLocation getRecipeId() {
        return recipeId;
    }

    /** Cost from the data table before the config multiplier. */
    public int getBaseCost() {
        return baseCost;
    }

    /** Cost that will be charged: the data table value times the config multiplier, or what a listener set. */
    public int getCost() {
        return cost;
    }

    public void setCost(int cost) {
        this.cost = Math.max(0, cost);
    }
}
