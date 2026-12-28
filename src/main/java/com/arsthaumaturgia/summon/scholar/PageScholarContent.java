package com.arsthaumaturgia.summon.scholar;

import com.arsthaumaturgia.config.ATFeatures;
import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class PageScholarContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.summons() && ATFeatures.GLYPHS.on());

    public static final DeferredHolder<EntityType<?>, EntityType<PageScholar>> SUMMONED_SCHOLAR =
            REGISTER.living("summoned_scholar", MobCategory.MISC, PageScholar::new, 1.2F, 2.9F, PageScholar::attributes);

    private PageScholarContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        GlyphRegistry.registerSpell(EffectSummonScholar.INSTANCE);
        ScholarCopies.init(gameBus);
        if (FMLEnvironment.dist.isClient()) PageScholarClient.init(modBus, gameBus);
    }
}
