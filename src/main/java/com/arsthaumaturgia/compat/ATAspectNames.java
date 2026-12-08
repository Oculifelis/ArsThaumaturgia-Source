package com.arsthaumaturgia.compat;

import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.research.pool.AspectPools;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class ATAspectNames {
    private ATAspectNames() {}

    public static Component unknown() {
        return Component.translatable("tooltip.thaumaturge.aspect.unknown");
    }

    public static Component forPlayer(Player viewer, Holder<IAspect> aspect) {
        return AspectPools.isDiscovered(viewer, aspect)
                ? AspectComponents.trueName(aspect).withColor(aspect.value().color()) : unknown();
    }

    public static Component localName(Level level, ResourceLocation id) {
        if (level == null) return unknown();
        return level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY).getHolder(id)
                .<Component>map(AspectComponents::name).orElseGet(ATAspectNames::unknown);
    }
}
