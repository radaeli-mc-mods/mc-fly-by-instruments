package com.radaeli.aeronauticsflybyinstruments.io;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.network.IoPortNetwork;
import com.radaeli.aeronauticsflybyinstruments.wire.AvionicsWireItem;
import com.radaeli.aeronauticsflybyinstruments.wire.WireAttachPoints;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

/**
 * I/O Port: mounted on any catalogued block (or any full face), it reads that block's data and, when its output is
 * enabled, drives redstone into it. It is its own wire connector. {@link #FACING} points away from the block it reads;
 * {@link #DEPTH} and {@link #SHIFT} seat the model on blocks that do not fill their cell. The model is authored mounted
 * on a floor (facing up) and turned by the blockstate.
 */
public final class IoPortBlock extends WireNodeBlock {
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 0, IoMounts.MAX_DEPTH);
    public static final EnumProperty<IoShift> SHIFT = EnumProperty.create("shift", IoShift.class);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** The model's cuboids as {min, max, low, high}: flange, body, cable boot (blockbench/io-port). */
    static final int[][] BOXES = {{4, 12, 0, 1}, {5, 11, 1, 4}, {6, 10, 4, 5}};
    /** Top of the cable boot, where the wires plug in, in pixels above the port's foot. */
    public static final int WIRE_MOUTH = 5;

    public IoPortBlock(Properties properties) {
        super(properties, BOXES);
        registerDefaultState(defaultBlockState().setValue(DEPTH, 0).setValue(SHIFT, IoShift.NONE).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DEPTH, SHIFT, POWERED);
    }

    /** Where the seated port sits, relative to a port flat and centred on its face, in blocks. */
    public static Vec3 seat(BlockState state) {
        Direction facing = state.getValue(FACING);
        Vec3 seat = Vec3.atLowerCornerOf(facing.getNormal()).scale(-state.getValue(DEPTH) / 16.0);
        Direction shift = state.getValue(SHIFT).toWorld(facing);
        return shift == null ? seat : seat.add(Vec3.atLowerCornerOf(shift.getNormal()).scale(IoShift.PIXELS / 16.0));
    }

    @Override
    public boolean endsWires() {
        return true;
    }

    /** The port is the device: wires ending on it join the port, never the block it reads. */
    @Override
    public BlockPos wireHost(BlockState state, BlockPos pos) {
        return pos;
    }

    @Override
    protected Vec3 ownWireOffset(BlockState state) {
        double mouth = (WIRE_MOUTH - WireAttachPoints.CONNECTOR_MOUTH) / 16.0;
        return seat(state).add(Vec3.atLowerCornerOf(state.getValue(FACING).getNormal()).scale(mouth));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 seat = seat(state);
        return baseShape(state).move(seat.x, seat.y, seat.z);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockPos hostPos = pos.relative(face.getOpposite());
        if (IoMounts.find(level, hostPos, level.getBlockState(hostPos), face) == null) {
            Player player = context.getPlayer();
            if (level.isClientSide && player != null) {
                player.displayClientMessage(
                        Component.translatable("message.aeronautics_fly_by_instruments.io_port.no_mount"), true);
            }
            return null;
        }
        BlockState state = defaultBlockState().setValue(FACING, face)
                .setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
        return state.canSurvive(level, pos) ? withHost(state, level, pos) : null;
    }

    /** Tells the player which block the port reads: next to a lever, it is easy to click the floor instead. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("message.aeronautics_fly_by_instruments.io_port.reads",
                    level.getBlockState(host(state, pos)).getBlock().getName()), true);
        }
    }

    /** Unlike other wire nodes, a port holds on to catalogued blocks without collision, such as levers. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos hostPos = host(state, pos);
        BlockState hostState = level.getBlockState(hostPos);
        return !(hostState.getBlock() instanceof WireNodeBlock)
                && IoMounts.holds(level, hostPos, hostState, state.getValue(FACING));
    }

    @Override
    protected BlockState withHost(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos hostPos = host(state, pos);
        IoMounts.Mount mount = IoMounts.find(level, hostPos, level.getBlockState(hostPos), facing);
        // A state the table forbids (an open door) keeps the last seat instead of dropping the port.
        if (mount == null) return state;
        return state.setValue(DEPTH, mount.depth()).setValue(SHIFT, IoShift.towards(facing, mount.shift()));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror::mirror);
    }

    /** Turns the face and the shift together: the shift is stored in the model's frame. */
    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        Direction facing = state.getValue(FACING);
        Direction turnedFacing = turn.apply(facing);
        Direction shift = state.getValue(SHIFT).toWorld(facing);
        return state.setValue(FACING, turnedFacing)
                .setValue(SHIFT, IoShift.towards(turnedFacing, shift == null ? null : turn.apply(shift)));
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** Power goes only into the host, like a lever's: {@code direction} is the way from the asking block. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return direction == state.getValue(FACING) && level.getBlockEntity(pos) instanceof IoPortBlockEntity port
                ? port.outputPower() : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    /** Redstone dust does not point at a port: its output only ever enters the block it is mounted on. */
    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return false;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos,
                                   boolean moving) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, moving);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof IoPortBlockEntity port) port.requestSample();
    }

    /** An Avionics Wire in hand lays wire on the port instead of opening its screen. */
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
                && level.getBlockEntity(pos) instanceof IoPortBlockEntity port) {
            IoPortNetwork.open(serverPlayer, port);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        boolean removed = !state.is(newState.getBlock());
        if (!level.isClientSide && removed && level.getBlockEntity(pos) instanceof IoPortBlockEntity port) port.dismantled();
        super.onRemove(state, level, pos, newState, movedByPiston);
        // The host was powered by the port: its neighbours must hear it is gone.
        if (!level.isClientSide && removed && state.getValue(POWERED)) {
            level.updateNeighborsAt(host(state, pos), this);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IoPortBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlocks.IO_PORT_ENTITY.get()) return null;
        return (tickerLevel, pos, tickerState, entity) -> ((IoPortBlockEntity) entity).serverTick();
    }
}
