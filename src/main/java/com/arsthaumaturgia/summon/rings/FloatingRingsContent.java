package com.arsthaumaturgia.summon.rings;

import com.arsthaumaturgia.piece.PieceRegister;
import com.arsthaumaturgia.piece.Pieces;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class FloatingRingsContent {
    public static final PieceRegister REGISTER = new PieceRegister(Pieces.summons());

    // Solid to water, so a flood does not wash the rings off, but nothing bumps into them.
    public static final DeferredBlock<InfusionRingsBlock> INFUSION_RINGS = REGISTER.block("infusion_rings",
            () -> new InfusionRingsBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.0F, 6.0F).sound(SoundType.STONE)
                    .noCollission().noOcclusion().forceSolidOn().lightLevel(state -> 7).pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<InfusionRingsItem> INFUSION_RINGS_ITEM = REGISTER.item("infusion_rings",
            () -> new InfusionRingsItem(INFUSION_RINGS.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InfusionRingsTile>> INFUSION_RINGS_TILE = REGISTER.register(
            Registries.BLOCK_ENTITY_TYPE, "infusion_rings", () -> BlockEntityType.Builder.of(InfusionRingsTile::new, INFUSION_RINGS.get()).build(null));

    private FloatingRingsContent() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        REGISTER.init(modBus);
        if (!REGISTER.on()) return;
        if (FMLEnvironment.dist.isClient()) FloatingRingsClient.init(modBus, gameBus);
    }
}
