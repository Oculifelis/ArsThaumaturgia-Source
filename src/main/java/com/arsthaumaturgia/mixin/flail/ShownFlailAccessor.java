package com.arsthaumaturgia.mixin.flail;

import com.fundamentum.flail.FlailSim;
import com.fundamentum.flail.FlailSpec;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Fundamentum keeps the flails it draws to itself, so this reads which flail one is and how it is being swung. */
@Mixin(targets = "com.fundamentum.flail.FlailsClient$Shown", remap = false)
public interface ShownFlailAccessor {
    @Accessor("item")
    ResourceLocation arsThaumaturgia$item();

    @Accessor("spec")
    FlailSpec arsThaumaturgia$spec();

    @Accessor("sim")
    FlailSim arsThaumaturgia$sim();
}
