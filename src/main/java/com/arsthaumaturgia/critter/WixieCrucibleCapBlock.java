package com.arsthaumaturgia.critter;

import com.arsthaumaturgia.registry.ATCritters;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Sits on top of a Thaumaturge crucible. A nearby Wixie brews the chosen crucible recipe from jars and chests.
 */
public class WixieCrucibleCapBlock extends BaseEntityBlock {
    public static final MapCodec<WixieCrucibleCapBlock> CODEC = simpleCodec(WixieCrucibleCapBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 4, 15);

    public WixieCrucibleCapBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WixieCrucibleCapBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ATCritters.WIXIE_CRUCIBLE_CAP_BE.get(), WixieCrucibleCapBlockEntity::serverTick);
    }

    /**
     * Items with their own first-use step (seal placers) would act before the cap sees them, so a seal could never be
     * chosen as the target. Right-clicking the cap without sneaking always goes to the cap.
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isShiftKeyDown()) return;
        if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof WixieCrucibleCapBlock) {
            event.setUseItem(TriState.FALSE);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level.getBlockEntity(pos) instanceof WixieCrucibleCapBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            be.setTarget(ItemStack.EMPTY);
            player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.wixie_cap.cleared"), true);
            return ItemInteractionResult.SUCCESS;
        }
        WixieCrucibleCapBlockEntity.SetResult result = be.trySetTarget(stack, player);
        player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.wixie_cap." + result.key(), stack.getHoverName()), true);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof WixieCrucibleCapBlockEntity be) {
            be.setTarget(ItemStack.EMPTY);
            player.displayClientMessage(Component.translatable("message.ars_thaumaturgia.wixie_cap.cleared"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
