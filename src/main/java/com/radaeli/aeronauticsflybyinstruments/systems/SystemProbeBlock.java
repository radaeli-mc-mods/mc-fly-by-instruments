package com.radaeli.aeronauticsflybyinstruments.systems;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.network.SystemProbeNetwork;
import com.radaeli.aeronauticsflybyinstruments.wire.AvionicsWireItem;
import com.radaeli.aeronauticsflybyinstruments.wire.WireAttachPoints;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * System Probe: a compact sensor mounted on any face of a tank or battery, and its own wire connector: Avionics Wires
 * end on the cap on top, so it needs no Wire Connector. {@link #FACING} points away from the block it reads. The model
 * is authored mounted on a floor (facing up) and turned by the blockstate.
 */
public final class SystemProbeBlock extends WireNodeBlock {
    /** Cuboids of the Blockbench model, authored facing up: flange, body, cap (blockbench/system-probe). */
    static final double[][] BOXES = {{3, 0, 3, 13, 1, 13}, {4, 1, 4, 12, 5, 12}, {6, 5, 6, 10, 6, 10}};
    /** Top of the cap, where the wires plug in, in pixels above the tank face. */
    public static final int WIRE_MOUTH = 6;

    public SystemProbeBlock(Properties properties) {
        super(properties, parts());
    }

    /** {@link #BOXES} as {@link WireNodeBlock} parts: all of them are square in the face plane. */
    private static int[][] parts() {
        int[][] parts = new int[BOXES.length][];
        for (int index = 0; index < BOXES.length; index++) {
            double[] box = BOXES[index];
            parts[index] = new int[]{(int) box[0], (int) box[3], (int) box[1], (int) box[4]};
        }
        return parts;
    }

    /**
     * A point of the model (pixels, authored facing up) where the blockstate puts it for {@code facing}: the same
     * turns as the blockstate's x/y rotations (down x180; north x90; south x90 y180; west x90 y270; east x90 y90).
     */
    public static Vec3 toFacing(Direction facing, double x, double y, double z) {
        return switch (facing) {
            case UP -> new Vec3(x, y, z);
            case DOWN -> new Vec3(x, 16 - y, 16 - z);
            case NORTH -> new Vec3(x, z, 16 - y);
            case SOUTH -> new Vec3(16 - x, z, y);
            case EAST -> new Vec3(y, z, x);
            case WEST -> new Vec3(16 - y, z, 16 - x);
        };
    }

    @Override
    public boolean endsWires() {
        return true;
    }

    /** The probe is the device: wires ending on it join the probe itself, not the tank behind. */
    @Override
    public BlockPos wireHost(BlockState state, BlockPos pos) {
        return pos;
    }

    @Override
    protected Vec3 ownWireOffset(BlockState state) {
        Direction facing = state.getValue(FACING);
        double shift = (WIRE_MOUTH - WireAttachPoints.CONNECTOR_MOUTH) / 16.0;
        return new Vec3(facing.getStepX() * shift, facing.getStepY() * shift, facing.getStepZ() * shift);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return baseShape(state);
    }

    @Override protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof SystemProbeBlockEntity probe ? probe.outputPower() : 0;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos,
                                   boolean moving) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, moving);
        // A tank built or broken behind the probe is read at once, not at the next scan.
        if (!level.isClientSide && neighborPos.equals(pos.relative(state.getValue(FACING).getOpposite()))
                && level.getBlockEntity(pos) instanceof SystemProbeBlockEntity probe) probe.sample();
    }

    /** An Avionics Wire in hand lays wire on the probe instead of opening its settings. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof AvionicsWireItem) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof SystemProbeBlockEntity probe) {
            SystemProbeNetwork.open(serverPlayer, probe);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SystemProbeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlocks.SYSTEM_PROBE_ENTITY.get()) return null;
        return (tickerLevel, pos, tickerState, entity) ->
                SystemProbeBlockEntity.serverTick(tickerLevel, pos, tickerState, (SystemProbeBlockEntity) entity);
    }
}
