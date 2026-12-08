package com.arsthaumaturgia.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.UUID;

@Mixin(targets = "com.leclowndu93150.thaumaturge.content.spell.engine.CastRun", remap = false)
public interface CastRunAccessor {
    @Accessor("castId")
    UUID arsThaumaturgia$getCastId();
}
