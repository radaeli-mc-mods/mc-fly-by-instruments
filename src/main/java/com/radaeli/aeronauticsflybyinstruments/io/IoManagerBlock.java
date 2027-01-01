package com.radaeli.aeronauticsflybyinstruments.io;

import com.mojang.serialization.MapCodec;
import com.radaeli.aeronauticsflybyinstruments.block.AvionicsWrenchable;
import com.radaeli.aeronauticsflybyinstruments.network.FlowNetwork;
import com.radaeli.aeronauticsflybyinstruments.wire.AvionicsWireItem;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * I/O Manager: lists every I/O Port on its network, with their labels, values and outputs, and gives computers one
 * place to reach them by label. Its flows read and command the devices of the network.
 */
public final class IoManagerBlock extends HorizontalDirectionalBlock implements EntityBlock, AvionicsWrenchable {
    public static final MapCodec<IoManagerBlock> CODEC = simpleCodec(IoManagerBlock::new);

    public IoManagerBlock(Properties properties) {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** The screen faces the player who places it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** Wires, connectors and ports in hand are placed on the block instead of opening its screen. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof AvionicsWireItem
                || stack.getItem() instanceof BlockItem item && item.getBlock() instanceof WireNodeBlock) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof IoManagerBlockEntity manager) {
            FlowNetwork.open(serverPlayer, manager);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlocks.IO_MANAGER_ENTITY.get()) return null;
        return (tickerLevel, pos, tickerState, entity) ->
                IoManagerBlockEntity.serverTick(tickerLevel, pos, tickerState, (IoManagerBlockEntity) entity);
    }

    /** What the item carries, so a Manager with flows is told from an empty one. */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        var cargo = stack.get(ModBlocks.FLOWS.get());
        if (cargo == null) return;
        var shown = cargo.applied().isEmpty() ? cargo.draft() : cargo.applied();
        for (var flow : shown.flows()) {
            if (flow.isEmpty()) continue;
            tooltip.add(Component.translatable("tooltip.aeronautics_fly_by_instruments.io_manager.flow", flow.name(),
                    flow.nodes().size()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IoManagerBlockEntity(pos, state);
    }
}
