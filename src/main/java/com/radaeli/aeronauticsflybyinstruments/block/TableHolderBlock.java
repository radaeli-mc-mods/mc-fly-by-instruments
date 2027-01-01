package com.radaeli.aeronauticsflybyinstruments.block;

import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Structural mount of a Modular Table (and the cantilever root of a joined panel). {@code FACING} points at the
 * table it holds: {@code UP} holds a table with {@code FACING = UP} on top. It is placed freely in any orientation, is
 * not a network device (it relays the table it holds to a Wire Connector seated on its sockets) and is authored
 * facing UP; the blockstate turns it like an end rod. Contract: {@code blockbench/table-holder/README.md}.
 */
public final class TableHolderBlock extends Block implements AvionicsWrenchable, CableSocketProvider {
    public static final MapCodec<TableHolderBlock> CODEC = simpleCodec(TableHolderBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /**
     * The panel it carries is tilted: the block model keeps only the foot, and the table's renderer draws the ball
     * joint (sleeve, ball, socket collar and flange) where the tilt puts it.
     */
    public static final BooleanProperty TILTED = BooleanProperty.create("tilted");
    /**
     * Pedestal parts {inPlaneMin, inPlaneMax, heightMin, heightMax} in pixels, facing UP: foot, sleeve, ball (below
     * the socket cup), socket cup (collar) and flange. The ball's centre, the joint's pivot, is 12 px above the base.
     */
    public static final int[][] PARTS = {{0, 16, 0, 8}, {6, 10, 8, 10}, {5, 11, 10, 12}, {4, 12, 12, 15}, {2, 14, 15, 16}};
    /** Side sockets sit this many pixels above the foot's base, centred in the face plane. */
    public static final int SOCKET_HEIGHT = 4;

    private static final Map<Direction, VoxelShape> SHAPES = shapes();

    public TableHolderBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(TILTED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TILTED);
    }

    // --- Placement -------------------------------------------------------------------------

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var clickedPos = context.getClickedPos().relative(context.getClickedFace().getOpposite());
        return defaultBlockState().setValue(FACING, placementFacing(context.getClickedFace(),
                context.getLevel().getBlockState(clickedPos), context.isSecondaryUseActive(), context.getHorizontalDirection()));
    }

    /**
     * {@link #placementFacing(Direction, BlockState)}, or sideways when the player sneaks: the table then faces the
     * player ({@code looking} turned around), as on a wall, whatever surface was clicked. Under a table the holder still
     * points at that table.
     */
    public static Direction placementFacing(Direction clickedFace, BlockState clicked, boolean sneaking, Direction looking) {
        if (!sneaking || isBackOfTable(clickedFace, clicked)) return placementFacing(clickedFace, clicked);
        return looking.getOpposite();
    }

    private static boolean isBackOfTable(Direction clickedFace, BlockState clicked) {
        return clicked.getBlock() instanceof ModularTableBaseBlock
                && clicked.getValue(ModularTableBaseBlock.FACING).getOpposite() == clickedFace;
    }

    /**
     * The mounting direction for a holder placed against {@code clicked} through {@code clickedFace}. On any block the
     * foot lands on the clicked face and the table goes out from it ({@code FACING = clickedFace}: floor, wall and
     * ceiling pedestals). Against the back of a table (the face opposite to its own) the holder goes under it and
     * points at it, so that table is held.
     */
    public static Direction placementFacing(Direction clickedFace, BlockState clicked) {
        if (isBackOfTable(clickedFace, clicked)) {
            return clicked.getValue(ModularTableBaseBlock.FACING);
        }
        return clickedFace;
    }

    // --- Mounted table ---------------------------------------------------------------------

    /** Where the held table sits (it may be absent). */
    public static BlockPos mountedTablePos(BlockState holderState, BlockPos holderPos) {
        return holderPos.relative(holderState.getValue(FACING));
    }

    /**
     * The table held by the holder at {@code holderPos}: a table in front of it whose support is this holder, or null.
     * Only for loaded positions.
     */
    @Nullable
    public static BlockPos resolveMountedTable(BlockGetter level, BlockPos holderPos) {
        BlockState holder = level.getBlockState(holderPos);
        if (!(holder.getBlock() instanceof TableHolderBlock)) return null;
        BlockPos tablePos = mountedTablePos(holder, holderPos);
        BlockState table = level.getBlockState(tablePos);
        return table.getBlock() instanceof ModularTableBaseBlock
                && ModularTableBaseBlock.support(table, tablePos).equals(holderPos) ? tablePos : null;
    }

    /**
     * The device a wire host stands for: the table when {@code host} is a holder with a table on it, otherwise the host
     * itself. A table position in an unloaded chunk comes back unresolved so callers see it as not loaded.
     */
    public static BlockPos resolveHost(BlockGetter level, BlockPos host, Predicate<BlockPos> loaded) {
        if (!loaded.test(host) || !(level.getBlockState(host).getBlock() instanceof TableHolderBlock)) return host;
        BlockPos tablePos = mountedTablePos(level.getBlockState(host), host);
        if (!loaded.test(tablePos)) return tablePos;
        BlockPos table = resolveMountedTable(level, host);
        return table == null ? host : table;
    }

    /**
     * Where the connectors of a table may also seat: the holder under it (a table held by a Table Holder), as a
     * one-element list, or nothing. A holder in a chunk that is not loaded is not asked about.
     */
    public static java.util.List<BlockPos> holderMounts(BlockGetter level, BlockPos tablePos, Predicate<BlockPos> loaded) {
        if (!loaded.test(tablePos)) return java.util.List.of();
        BlockState table = level.getBlockState(tablePos);
        if (!(table.getBlock() instanceof ModularTableBaseBlock)) return java.util.List.of();
        BlockPos support = ModularTableBaseBlock.support(table, tablePos);
        return loaded.test(support) && TableSupport.heldByHolder(table, level.getBlockState(support))
                ? java.util.List.of(support) : java.util.List.of();
    }

    // --- Shape -----------------------------------------------------------------------------

    private static final Map<Direction, VoxelShape> FEET = feet();

    private static Map<Direction, VoxelShape> feet() {
        var feet = new EnumMap<Direction, VoxelShape>(Direction.class);
        for (Direction facing : Direction.values()) feet.put(facing, box(facing, PARTS[0][0], PARTS[0][1], PARTS[0][2], PARTS[0][3]));
        return feet;
    }

    /** The foot alone: what stays put when the panel tilts. */
    public static VoxelShape footShape(Direction facing) {
        return FEET.get(facing);
    }

    private static Map<Direction, VoxelShape> shapes() {
        var shapes = new EnumMap<Direction, VoxelShape>(Direction.class);
        for (Direction facing : Direction.values()) {
            VoxelShape shape = Shapes.empty();
            for (int[] part : PARTS) shape = Shapes.or(shape, box(facing, part[0], part[1], part[2], part[3]));
            shapes.put(facing, shape.optimize());
        }
        return shapes;
    }

    /** Box square in the face plane ({@code min..max} on both axes), {@code low..high} above the foot's base. */
    static VoxelShape box(Direction facing, double min, double max, double low, double high) {
        return switch (facing) {
            case UP -> Block.box(min, low, min, max, high, max);
            case DOWN -> Block.box(min, 16 - high, min, max, 16 - low, max);
            case NORTH -> Block.box(min, min, 16 - high, max, max, 16 - low);
            case SOUTH -> Block.box(min, min, low, max, max, high);
            case WEST -> Block.box(16 - high, min, min, 16 - low, max, max);
            case EAST -> Block.box(low, min, min, high, max, max);
        };
    }

    /** Outline and collision (a connector must seat on it): the union of the three parts. */
    public static VoxelShape shape(Direction facing) {
        return SHAPES.get(facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(TILTED) ? FEET.get(state.getValue(FACING)) : SHAPES.get(state.getValue(FACING));
    }

    /** Out of the tilted state as soon as the table in front of it is not tilted any more (or is gone). */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(TILTED) && direction == state.getValue(FACING)
                && !(neighbor.getBlock() instanceof ModularTableBaseBlock && neighbor.getValue(ModularTableBaseBlock.TILTED))) {
            return state.setValue(TILTED, false);
        }
        return state;
    }

    // --- Tilt ------------------------------------------------------------------------------

    /** An empty hand opens the tilt screen of the panel the holder carries. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        // The game also lands here with an item in hand (a table to place on the flange, a connector): only an empty
        // main hand opens the screen.
        if (!player.getMainHandItem().isEmpty() || resolveMountedTable(level, pos) == null) return InteractionResult.PASS;
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            com.radaeli.aeronauticsflybyinstruments.network.TableTiltNetwork.open(serverPlayer, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // --- Cable sockets ---------------------------------------------------------------------

    /**
     * Where a Wire Connector seats on {@code face} (block units): the face centre on the facing axis (the flange
     * centre, where a table sits), and elsewhere the face centre {@link #SOCKET_HEIGHT} px above the foot's base.
     */
    @Override
    public Vec3 cableSocket(BlockState state, Direction face) {
        Direction facing = state.getValue(FACING);
        Vec3 centre = new Vec3(.5 + .5 * face.getStepX(), .5 + .5 * face.getStepY(), .5 + .5 * face.getStepZ());
        if (face.getAxis() == facing.getAxis()) return centre;
        double along = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? SOCKET_HEIGHT / 16.0 : 1 - SOCKET_HEIGHT / 16.0;
        return switch (facing.getAxis()) {
            case X -> new Vec3(along, centre.y, centre.z);
            case Y -> new Vec3(centre.x, along, centre.z);
            case Z -> new Vec3(centre.x, centre.y, along);
        };
    }

    // --- Wrench ----------------------------------------------------------------------------

    /** Turns around the clicked face's axis; clicking the facing axis flips it. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        Direction facing = state.getValue(FACING);
        return state.setValue(FACING, facing.getAxis() == targetedFace.getAxis()
                ? facing.getOpposite() : facing.getClockWise(targetedFace.getAxis()));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        // A table that no longer has the holder under it falls through its own updateShape.
        if (!level.isClientSide) {
            level.setBlock(pos, getRotatedBlockState(state, context.getClickedFace()).setValue(TILTED, false), Block.UPDATE_ALL);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
