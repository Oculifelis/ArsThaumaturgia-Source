package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.registry.ATCritters;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * Side-neutral table of the textures our golem accessories render with. The client renderer reads it,
 * and the server self-test checks every accessory has an entry whose texture ships in the jar.
 */
public final class GolemAccessoryLooks {
    private GolemAccessoryLooks() {}

    public static final ResourceLocation MAGE_HAT_TEXTURE = ArsThaumaturgia.id("textures/entity/golem_accessory/mage_hat.png");
    public static final ResourceLocation DRYGMY_MASK_TEXTURE = ArsThaumaturgia.id("textures/entity/golem_accessory/drygmy_mask.png");

    /** Accessory id to texture, one entry per accessory the client renderer registers. */
    public static final Map<ResourceLocation, ResourceLocation> TEXTURES = Map.of(
            ATCritters.MAGE_HAT_ID, MAGE_HAT_TEXTURE,
            ATCritters.DRYGMY_MASK_ID, DRYGMY_MASK_TEXTURE);
}
