package com.arsthaumaturgia.spell;

import com.arsthaumaturgia.registry.ATRegistry;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.mojang.serialization.MapCodec;

/**
 * Thaumaturge Focus Modifier: marks a focus spell as Mana-Channeled.
 * In SpellCastEvent.Pre, reduces the focus's Vis cost by 40% by drawing from the caster's Ars Mana pool.
 */
public final class ManaChannelBehavior extends AbstractModifierBehavior {
    public static final ManaChannelBehavior INSTANCE = new ManaChannelBehavior();
    public static final MapCodec<ManaChannelBehavior> CODEC = MapCodec.unit(INSTANCE);

    private ManaChannelBehavior() {}

    @Override
    public SpellBehaviorType<?> type() {
        return ATRegistry.BEHAVIOR_MANA_CHANNEL.get();
    }
}
