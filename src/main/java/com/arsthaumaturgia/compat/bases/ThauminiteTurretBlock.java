package com.arsthaumaturgia.compat.bases;

import com.arsthaumaturgia.data.ATCrossoverTables;
import com.arsthaumaturgia.item.SourceFocusItem;
import com.hollingsworth.arsnouveau.common.block.BasicSpellTurret;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;

public class ThauminiteTurretBlock extends BasicSpellTurret {
    public ThauminiteTurretBlock(Properties props) {
        super(props);
    }

    @Override
    public void tick(@NotNull BlockState state, ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource rand) {
        if (!(level.getBlockEntity(pos) instanceof ThauminiteTurretTile tile)) return;
        boolean firstShot = tile.shotsLeft <= 0;
        if (firstShot) tile.shotsLeft = Math.max(1, ATCrossoverTables.i("thauminite", "turret_shots", 2));
        tile.shootSpell();
        tile.shotsLeft--;
        if (tile.shotsLeft > 0) level.scheduleTick(pos, this, Math.max(1, ATCrossoverTables.i("thauminite", "turret_delay", 11)));
        tile.setChanged();
    }

    @Override
    protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level,
                                                        @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand,
                                                        @NotNull BlockHitResult hit) {
        if (hand == InteractionHand.MAIN_HAND && stack.getItem() instanceof SourceFocusItem
                && level.getBlockEntity(pos) instanceof ThauminiteTurretTile tile && tile.getFocus().isEmpty()) {
            if (!level.isClientSide) {
                tile.setFocus(stack.copyWithCount(1));
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.sendBlockUpdated(pos, state, state, 2);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                                        @NotNull Player player, @NotNull BlockHitResult hit) {
        if (player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof ThauminiteTurretTile tile && !tile.getFocus().isEmpty()) {
            if (!level.isClientSide) {
                ItemStack out = tile.getFocus();
                tile.setFocus(ItemStack.EMPTY);
                if (!player.addItem(out)) player.drop(out, false);
                level.sendBlockUpdated(pos, state, state, 2);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ThauminiteTurretTile tile && !tile.getFocus().isEmpty()) {
            net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), tile.getFocus());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new ThauminiteTurretTile(pos, state);
    }
}
