package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.data.ATGolemTables;
import com.arsthaumaturgia.data.ATGolemTables.ReagentConfig;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.ritual.RitualScrying;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.parts.IGolemPartAbility;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Reagent Core golem addon. Every pulse the golem looks for Ars Ritual Braziers in range that hold a ritual which has
 * not started yet, and gives each one an item it will take as an augment or reagent, pulled from chests within
 * {@code store_range} of that brazier. Only items in the configured tag are offered, each kind once per ritual. Range, pace and the cap per ritual
 * come from {@code ars_thaumaturgia/golem_reagent/defaults.json}.
 */
public final class ReagentCoreAbility implements IGolemPartAbility {
    public static final ReagentCoreAbility INSTANCE = new ReagentCoreAbility();

    private ReagentCoreAbility() {}

    @Override
    public void tick(IGolemAPI golem) {
        LivingEntity body = golem.asEntity();
        if (!(body.level() instanceof ServerLevel level)) return;
        ReagentConfig cfg = ATGolemTables.reagent();
        if (body.tickCount % cfg.pulseTicks() != 0) return;
        pulse(level, body.blockPosition(), cfg);
    }

    /** One pulse around a point. Returns how many items were given. Public for the self-test. */
    public static int pulse(ServerLevel level, BlockPos center, ReagentConfig cfg) {
        TagKey<Item> allowed = TagKey.create(Registries.ITEM, cfg.items());
        int given = 0;
        int r = cfg.brazierRange();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -3, -r), center.offset(r, 3, r))) {
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof RitualBrazierTile tile)) continue;
            if (tile.ritual == null || tile.ritual.isRunning()) continue;
            if (tile.ritual.getConsumedItems().size() >= cfg.maxPerRitual()) continue;
            if (offer(level, pos.immutable(), tile, allowed, cfg.storeRange())) given++;
        }
        return given;
    }

    /** One of each kind is all a ritual makes use of. A Scrying ritual is left alone: any block given to it is what it looks for. */
    private static boolean stillWants(RitualBrazierTile tile, ItemStack stack) {
        return !(tile.ritual instanceof RitualScrying) && !tile.ritual.didConsumeItem(stack.getItem()) && tile.ritual.canConsumeItem(stack);
    }

    static boolean offer(ServerLevel level, BlockPos brazier, RitualBrazierTile tile, TagKey<Item> allowed, int range) {
        for (BlockPos store : BlockPos.betweenClosed(brazier.offset(-range, -2, -range), brazier.offset(range, 2, range))) {
            if (store.equals(brazier) || !level.isLoaded(store)) continue;
            IItemHandler inv = level.getCapability(Capabilities.ItemHandler.BLOCK, store, null);
            if (inv == null) continue;
            for (int i = 0; i < inv.getSlots(); i++) {
                ItemStack stack = inv.getStackInSlot(i);
                if (stack.isEmpty() || !stack.is(allowed) || !stillWants(tile, stack)) continue;
                ItemStack one = inv.extractItem(i, 1, false);
                if (one.isEmpty()) continue;
                if (tile.tryBurnStack(one.copy())) {
                    level.sendParticles(ParticleTypes.WITCH, brazier.getX() + 0.5, brazier.getY() + 1.1, brazier.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
                    return true;
                }
                KilnKeeperWork.returnItem(level, store.immutable(), inv, i, one);
            }
        }
        return false;
    }
}
