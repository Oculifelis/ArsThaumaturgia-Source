package com.arsthaumaturgia.compat.tinkerer;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.data.ATCrossoverTables;
import com.hollingsworth.arsnouveau.common.block.tile.AgronomicSourcelinkTile;
import com.hollingsworth.arsnouveau.api.source.SourcelinkEventQueue;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.thaumaturgictinkerer.TTKRegistry;
import com.thaumaturgictinkerer.transvector.InterfaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import com.thaumaturgictinkerer.enchant.EnchanterBlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Thaumic Tinkerer crossover, only loaded with that mod. The Transvector Interface passes Source to the block it is
 * linked to. Crops in {@code ars_thaumaturgia:infused_crops} give an Agronomic Sourcelink extra Source when they grow.
 * Source Gem lamps and sconces crown Osmotic Enchanter pillars through Tinkerer's own pillar-top tag. Items in
 * {@code ars_thaumaturgia:osmotic_enchantable} (Ars Spell Books, Mage armor) can sit on the Osmotic Enchanter; it still
 * charges Vis as usual.
 */
public final class TinkererCompat {
    public static final TagKey<Item> OSMOTIC_ENCHANTABLE = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("osmotic_enchantable"));
    public static final TagKey<Block> INFUSED_CROPS = TagKey.create(Registries.BLOCK, ArsThaumaturgia.id("infused_crops"));

    private TinkererCompat() {}

    public static void init(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener(TinkererCompat::capabilities);
        gameBus.addListener(TinkererCompat::onCropGrow);
        gameBus.addListener(TinkererCompat::onEnchanterUse);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, TTKRegistry.INTERFACE_BE.get(),
                (be, side) -> be.proxy(CapabilityRegistry.SOURCE_CAPABILITY, side));
    }

    /** The block at the far end of the interfaces that start there, or null when they lead nowhere. Any other block is its own end. */
    @Nullable
    public static BlockPos end(Level level, BlockPos pos) {
        for (int step = 0; step < 16 && pos != null && level.isLoaded(pos); step++) {
            if (!(level.getBlockEntity(pos) instanceof InterfaceBlockEntity face)) return pos;
            pos = face.target();
        }
        return null;
    }

    static void onEnchanterUse(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (event.getEntity().isSpectator() || stack.isEmpty() || !stack.is(OSMOTIC_ENCHANTABLE)) return;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof EnchanterBlockEntity enchanter)) return;
        if (!placeOnEnchanter(enchanter, stack, event.getEntity().hasInfiniteMaterials())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    /** Puts one item from the stack on an empty enchanter when Tinkerer itself would refuse it. */
    public static boolean placeOnEnchanter(EnchanterBlockEntity enchanter, ItemStack stack, boolean keep) {
        if (!enchanter.held().isEmpty() || enchanter.accepts(stack) || !stack.is(OSMOTIC_ENCHANTABLE)) return false;
        if (enchanter.getLevel() != null && !enchanter.getLevel().isClientSide) {
            enchanter.setHeld(stack.copyWithCount(1));
            if (!keep) stack.shrink(1);
        }
        return true;
    }

    static void onCropGrow(CropGrowEvent.Post event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide) return;
        if (!event.getState().is(INFUSED_CROPS)) return;
        int extra = ATCrossoverTables.i("tinkerer", "infused_crop_source", 30);
        if (extra > 0) SourcelinkEventQueue.addManaEvent(level, AgronomicSourcelinkTile.class, extra, event, event.getPos());
    }
}
