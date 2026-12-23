package com.arsthaumaturgia.ritual;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.fx.ATFx;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.util.PortUtil;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Clears all temporary Warp and removes half of the normal Warp, up to 5, for every player beside the brazier. Permanent Warp stays.
 * Needs Bath Salts or Sanity Soap as the offering and a large Source payment.
 */
public class RitualWarpSoothing extends AbstractRitual {
    public static final ResourceLocation ID = ArsThaumaturgia.id("ritual_warp_soothing");
    public static final int SOURCE_COST = 6000;
    public static final double RADIUS = 5.0;
    /** Most normal Warp one ritual takes from a player. */
    public static final int MAX_NORMAL_WARP = 5;

    static Item bathSalts() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:bath_salts"));
    }

    static Item sanitySoap() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:sanity_soap"));
    }

    @Override
    public boolean canConsumeItem(ItemStack stack) {
        return getConsumedItems().isEmpty() && (stack.is(bathSalts()) || stack.is(sanitySoap()));
    }

    @Override
    public boolean canStart(Player player) {
        if (didConsumeItem(bathSalts()) || didConsumeItem(sanitySoap())) return true;
        // The brazier's tooltip asks this on the client every frame, so only the click on the server answers in chat.
        if (player instanceof ServerPlayer) PortUtil.sendMessage(player, Component.translatable("ars_thaumaturgia.ritual.warp_soothing.offering"));
        return false;
    }

    @Override
    public void onStart(Player player) {
        super.onStart(player);
        setNeedsSource(true);
    }

    @Override
    protected void tick() {
        if (!(getWorld() instanceof ServerLevel level) || needsSourceNow()) return;
        BlockPos pos = getPos();
        List<ServerPlayer> beside = level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(RADIUS));
        // The offering and the Source are already paid, so it burns on until someone is there to be soothed.
        if (beside.isEmpty()) return;
        for (ServerPlayer p : beside) {
            soothe(p);
            ATFx.spawnAuraRing(level, p.blockPosition(), new ParticleColor(120, 196, 190), 16, 0.8, 1.0);
        }
        ATFx.spawnAuraRing(level, pos, new ParticleColor(58, 136, 138), 20, 1.5, 1.0);
        setFinished();
    }

    /** Clears temporary Warp and removes half of the normal Warp up to the limit; returns the Warp removed. */
    public static int soothe(ServerPlayer player) {
        var warp = WarpHelper.getWarp(player);
        if (warp == null) return 0;
        int temp = warp.get(WarpType.TEMPORARY);
        int normal = Math.min(MAX_NORMAL_WARP, warp.get(WarpType.NORMAL) / 2);
        if (temp > 0) WarpHelper.addWarp(player, -temp, WarpType.TEMPORARY);
        if (normal > 0) WarpHelper.addWarp(player, -normal, WarpType.NORMAL);
        return temp + normal;
    }

    @Override
    public int getSourceCost() {
        return SOURCE_COST;
    }

    @Override
    public ResourceLocation getRegistryName() {
        return ID;
    }

    @Override
    public ParticleColor getCenterColor() {
        return new ParticleColor(120, 196, 190);
    }

    @Override
    public ParticleColor getOuterColor() {
        return new ParticleColor(36, 92, 96);
    }

    @Override
    public String getLangName() {
        return "Warp Soothing";
    }

    @Override
    public String getLangDescription() {
        return "Clears all temporary Warp and removes half of the normal Warp, up to 5, from every player standing beside the brazier. Permanent Warp is untouched. Needs Bath Salts or Sanity Soap as the offering.";
    }
}
