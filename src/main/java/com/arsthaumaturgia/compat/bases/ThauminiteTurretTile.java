package com.arsthaumaturgia.compat.bases;

import com.arsthaumaturgia.data.ATCrossoverTables;
import com.hollingsworth.arsnouveau.common.block.tile.BasicSpellTurretTile;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * A turret that fires twice per pulse at half the Enchanted Turret's cost. With a Source Focus inside it pays Vis
 * from the chunk aura instead of Source.
 */
public class ThauminiteTurretTile extends BasicSpellTurretTile {
    private ItemStack focus = ItemStack.EMPTY;
    int shotsLeft;
    private boolean paidWithVis;

    public ThauminiteTurretTile(BlockPos pos, BlockState state) {
        super(BasesCompat.THAUMINITE_TURRET_BE.get(), pos, state);
    }

    public ItemStack getFocus() {
        return focus;
    }

    public void setFocus(ItemStack stack) {
        focus = stack;
        setChanged();
        updateBlock();
    }

    @Override
    public int getManaCost() {
        if (paidWithVis) return 0;
        int divisor = Math.max(1, ATCrossoverTables.i("thauminite", "turret_cost_divisor", 2));
        return super.getManaCost() / divisor;
    }

    @Override
    public void shootSpell() {
        if (!focus.isEmpty() && level != null && !level.isClientSide && !spellCaster.getSpell().isEmpty()) {
            int perVis = Math.max(1, ATCrossoverTables.i("thauminite", "mana_per_vis", 25));
            float vis = Math.max(1f, super.getManaCost() / (float) Math.max(1, ATCrossoverTables.i("thauminite", "turret_cost_divisor", 2)) / perVis);
            if (AuraHelper.drainVis(level, worldPosition, vis, true) >= vis) {
                AuraHelper.drainVis(level, worldPosition, vis, false);
                paidWithVis = true;
                try {
                    super.shootSpell();
                } finally {
                    paidWithVis = false;
                }
                return;
            }
        }
        super.shootSpell();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.saveAdditional(tag, regs);
        if (!focus.isEmpty()) tag.put("at_focus", focus.save(regs));
        tag.putInt("at_shots", shotsLeft);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.loadAdditional(tag, regs);
        focus = tag.contains("at_focus") ? ItemStack.parseOptional(regs, tag.getCompound("at_focus")) : ItemStack.EMPTY;
        shotsLeft = tag.getInt("at_shots");
    }

    @Override
    public void getTooltip(List<Component> tooltip) {
        super.getTooltip(tooltip);
        if (!focus.isEmpty()) tooltip.add(Component.translatable("tooltip.ars_thaumaturgia.turret_focus", focus.getHoverName()));
    }
}
