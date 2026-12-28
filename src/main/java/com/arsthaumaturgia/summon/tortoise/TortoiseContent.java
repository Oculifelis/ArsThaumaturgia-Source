package com.arsthaumaturgia.summon.tortoise;

import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class TortoiseContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.summons() && ATFeatures.GLYPHS.on());

    public static final DeferredHolder<EntityType<?>, EntityType<Tortoise>> SUMMONED_TORTOISE =
            REGISTER.living("summoned_archwood_tortoise", MobCategory.MISC, Tortoise::new, 2.75F, 2.0F, Tortoise::attributes);

    private TortoiseContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        GlyphRegistry.registerSpell(EffectSummonTortoise.INSTANCE);
        gameBus.addListener(TortoiseShell::onDamage);
        if (FMLEnvironment.dist.isClient()) TortoiseClient.init(modBus, gameBus);
    }
}
