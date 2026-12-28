package com.arsthaumaturgia.summon.moth;

import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import com.arsthaumaturgia.summon.SummonPlace;
import com.hollingsworth.arsnouveau.api.event.FamiliarSummonEvent;
import com.hollingsworth.arsnouveau.api.registry.FamiliarRegistry;
import com.hollingsworth.arsnouveau.common.entity.familiar.FamiliarEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class PageMothContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.summons());

    public static final DeferredHolder<EntityType<?>, EntityType<PageMoth>> FAMILIAR_MOTH =
            REGISTER.living("familiar_manuscript_moth", MobCategory.MISC, PageMoth::new, 1.6F, 2.5F, FamiliarEntity::attributes);

    private PageMothContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        FamiliarRegistry.registerFamiliar(new PageMothHolder());
        gameBus.addListener((FamiliarSummonEvent event) -> SummonPlace.familiar(event, PageMoth.class));
        if (FMLEnvironment.dist.isClient()) PageMothClient.init(modBus, gameBus);
    }
}
