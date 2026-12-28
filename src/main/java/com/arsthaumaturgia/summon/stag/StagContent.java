package com.arsthaumaturgia.summon.stag;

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

public final class StagContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.summons());

    /** As high as the saddle. The head and antlers reach over the box. */
    public static final DeferredHolder<EntityType<?>, EntityType<Stag>> FAMILIAR_STAG =
            REGISTER.living("familiar_archwood_stag", MobCategory.MISC, Stag::new, 1.4F, 2.9F, FamiliarEntity::attributes);

    private StagContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        FamiliarRegistry.registerFamiliar(new StagHolder());
        gameBus.addListener((FamiliarSummonEvent event) -> SummonPlace.familiar(event, Stag.class));
        if (FMLEnvironment.dist.isClient()) StagClient.init(modBus, gameBus);
    }
}
