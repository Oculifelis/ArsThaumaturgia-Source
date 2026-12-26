package com.arsthaumaturgia.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The damage of the last hit, which the hurt cooldown takes off the next one. */
@Mixin(LivingEntity.class)
public interface LastHurtAccessor {
    @Accessor("lastHurt")
    float arsThaumaturgia$getLastHurt();

    @Accessor("lastHurt")
    void arsThaumaturgia$setLastHurt(float amount);
}
