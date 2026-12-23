package com.arsthaumaturgia.block;

import com.arsthaumaturgia.registry.ATRegistry;
import com.hollingsworth.arsnouveau.api.block.IPrismaticBlock;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Thaumium-framed Ars Spell Prism that connects to Essentia Tubes/Jars and injects a data-driven
 * Aspect effect into any Ars Nouveau spell projectile that passes through it.
 */
public class ThaumicSpellPrismBlock extends BaseEntityBlock implements IPrismaticBlock {
    public static final MapCodec<ThaumicSpellPrismBlock> CODEC = simpleCodec(ThaumicSpellPrismBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public ThaumicSpellPrismBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThaumicSpellPrismBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ATRegistry.THAUMIC_SPELL_PRISM_BE.get(), ThaumicSpellPrismBlockEntity::serverTick);
    }

    @Override
    public void onHit(Level world, BlockState state, BlockPos pos, EntityProjectileSpell spell) {
        Direction facing = state.getValue(FACING);
        spell.prismRedirect++;
        spell.setPos(pos.getX() + 0.5 + facing.getStepX() * 0.65,
                pos.getY() + 0.5 + facing.getStepY() * 0.65,
                pos.getZ() + 0.5 + facing.getStepZ() * 0.65);
        double speed = Math.max(0.75, spell.getDeltaMovement().length());
        spell.shoot(facing.getStepX(), facing.getStepY(), facing.getStepZ(), (float) speed, 0.0f);

        if (world instanceof ServerLevel server && server.getBlockEntity(pos) instanceof ThaumicSpellPrismBlockEntity be) {
            be.infuseProjectile(server, spell);
        }
    }
}
