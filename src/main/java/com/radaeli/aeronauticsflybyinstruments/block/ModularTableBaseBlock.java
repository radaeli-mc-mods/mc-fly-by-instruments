package com.radaeli.aeronauticsflybyinstruments.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.aeronauticsflybyinstruments.network.FmsNetwork;
import com.radaeli.aeronauticsflybyinstruments.network.PanelInputNetwork;
import com.radaeli.aeronauticsflybyinstruments.network.PanelNetwork;
import com.radaeli.aeronauticsflybyinstruments.item.BuzzerModuleItem;
import com.radaeli.aeronauticsflybyinstruments.item.FmsModuleItem;
import com.radaeli.aeronauticsflybyinstruments.item.LampModule2x1Item;
import com.radaeli.aeronauticsflybyinstruments.item.LampModuleItem;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Thin mounting surface with a persistent virtual grid. Not final: variants (the Copycat table) extend it and join
 * the same panels, supports and network ({@link TableConnections#joins} matches any subclass).
 */
public class ModularTableBaseBlock extends Block implements EntityBlock, AvionicsWrenchable {
    public static final MapCodec<ModularTableBaseBlock> CODEC = simpleCodec(ModularTableBaseBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Block light from the brightest lit lamp; shaders light the surroundings from it. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    /**
     * The panel is drawn tilted (Table Holder ball joint): the block renderer draws the table, its outline is picked
     * by {@code TiltPicking} and its collision is the tilted slab inside the cell.
     */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty TILTED =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("tilted");
    private static final ResourceLocation CREATE_WRENCH_ID =
            ResourceLocation.fromNamespaceAndPath("create", "wrench");

    // 4 px (PanelCoordinates.SURFACE): a wire connector's body fits the edge.
    private static final VoxelShape UP = box(0, 0, 0, 16, 4, 16);
    private static final VoxelShape DOWN = box(0, 12, 0, 16, 16, 16);
    private static final VoxelShape NORTH = box(0, 0, 12, 16, 16, 16);
    private static final VoxelShape SOUTH = box(0, 0, 0, 16, 16, 4);
    private static final VoxelShape WEST = box(12, 0, 0, 16, 16, 16);
    private static final VoxelShape EAST = box(0, 0, 0, 4, 16, 16);

    public ModularTableBaseBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(LIGHT, 0)
                .setValue(TILTED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIGHT, TILTED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        // The side edge of a table extends it: same mounting face, whatever the edge clicked.
        BlockState clicked = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        if (clicked.getBlock() instanceof ModularTableBaseBlock
                && face.getAxis() != clicked.getValue(FACING).getAxis()) {
            return defaultBlockState().setValue(FACING, clicked.getValue(FACING));
        }
        return defaultBlockState().setValue(FACING, face);
    }

    /** Structural rules in {@link TableSupport}: direct support, or a cantilever from a joined table on a holder. */
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return TableSupport.canSurvive(state, pos, level, level::hasChunkAt);
    }

    /** The block the table is mounted on. */
    public static BlockPos support(BlockState state, BlockPos pos) {
        return pos.relative(state.getValue(FACING).getOpposite());
    }

    public static boolean isCreateWrench(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(CREATE_WRENCH_ID);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ModularTableBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlocks.MODULAR_TABLE_ENTITY.get()) return null;
        @SuppressWarnings("unchecked")
        BlockEntityTicker<T> ticker = (currentLevel, pos, blockState, blockEntity) ->
                ModularTableBlockEntity.serverTick((net.minecraft.server.level.ServerLevel) currentLevel, pos, blockState,
                        (ModularTableBlockEntity) blockEntity);
        return ticker;
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                    Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ModularTableBlockEntity table)) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        var target = com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.target(table,
                hit.getDirection(), hit.getLocation());
        // Only the MAIN hand works the table, whatever the offhand holds.
        if (!com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.claimsClick(player.getMainHandItem(), target)) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        // The module may belong to a joined table: the FMS opens on its owner, the panel on the whole surface.
        // Sneaking opens the general panel, except over a lit lamp or sounding buzzer, whose own
        // configuration it opens.
        var hitModule = target.module();
        if (hitModule != null && PanelInputData.isInputType(hitModule.module().type())) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                if (player.isShiftKeyDown()) {
                    PanelInputNetwork.open(serverPlayer, table, TablePanel.of(table).toPanel(table, hitModule));
                } else {
                    hitModule.owner().activateInputModule(hitModule.module().column(), hitModule.module().row(),
                            serverPlayer);
                }
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        // The Aural Warning Module has no press action: R-Click and Sneak + R-Click both open its settings.
        if (hitModule != null && hitModule.module().type().equals(ModularTableBlockEntity.AURAL_WARNING)) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                com.radaeli.aeronauticsflybyinstruments.network.CalloutNetwork.open(serverPlayer, hitModule.owner(),
                        hitModule.module().column(), hitModule.module().row());
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        // The altitude instruments have no press action either: R-Click and Sneak + R-Click both open their screen.
        if (hitModule != null && PanelCoordinates.isAltitudeModule(hitModule.module().type())) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                com.radaeli.aeronauticsflybyinstruments.network.AltitudeModuleNetwork.open(serverPlayer,
                        hitModule.owner(), hitModule.module().column(), hitModule.module().row());
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (hitModule != null && PanelCoordinates.isTurnCoordinator(hitModule.module().type())) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                com.radaeli.aeronauticsflybyinstruments.network.TurnCoordinatorNetwork.open(serverPlayer,
                        hitModule.owner(), hitModule.module().column(), hitModule.module().row());
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        // An EICAS tile: Sneak + R-Click opens the editor of its screen; a plain click picks a page on the header.
        if (hitModule != null && PanelCoordinates.isEicasTile(hitModule.module().type())) {
            if (player.isShiftKeyDown()) {
                if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                    com.radaeli.aeronauticsflybyinstruments.network.EicasNetwork.open(serverPlayer, table, hitModule);
                }
            } else if (level.isClientSide) {
                com.radaeli.aeronauticsflybyinstruments.network.EicasNetwork.clientClick(table, hitModule, hit);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean alerting = hitModule != null && (ModularTableBlockEntity.isLampModule(hitModule.module())
                || hitModule.module().type().equals("buzzer"))
                && hitModule.owner().isModuleActive(hitModule.module());
        var placed = java.util.Optional.ofNullable(player.isShiftKeyDown() && !alerting ? null : hitModule);
        var module = placed.map(TablePanel.Placed::module);
        // A lit lamp or sounding buzzer works like a master warning: pressing it acknowledges (silences the buzzers).
        if (alerting && !player.isShiftKeyDown()) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelInputActions.acknowledge(serverLevel,
                            TablePanel.of(table));
                }
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "message.aeronautics_fly_by_instruments.panel.acknowledged"), true);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (module.isPresent() && module.get().type().equals("fms")
                && !level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            var owner = placed.get().owner();
            FmsNetwork.open(serverPlayer, owner.getBlockPos(), module.get().column(), module.get().row(), owner);
        }
        boolean attitude = module.filter(value -> PanelCoordinates.isAttitudeIndicator(value.type())).isPresent();
        if (attitude && !level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            var owner = placed.get().owner();
            com.radaeli.aeronauticsflybyinstruments.network.AttitudeIndicatorNetwork.open(serverPlayer, owner,
                    module.get().column(), module.get().row());
        }
        boolean nav = module.filter(value -> PanelCoordinates.isNavDisplay(value.type())).isPresent();
        if (nav && !level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            var owner = placed.get().owner();
            com.radaeli.aeronauticsflybyinstruments.network.NavDisplayNetwork.open(serverPlayer, owner,
                    module.get().column(), module.get().row());
        }
        boolean gauge = module.filter(value -> value.type().equals("gauge")).isPresent();
        if (gauge && !level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            var owner = placed.get().owner();
            com.radaeli.aeronauticsflybyinstruments.network.GaugeNetwork.open(serverPlayer, owner,
                    module.get().column(), module.get().row());
        }
        boolean controlPanel = module.isEmpty() || module.filter(value -> value.type().equals("lamp")
                || value.type().equals("lamp_2x1") || value.type().equals("buzzer")).isPresent();
        if (controlPanel && !level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            PanelNetwork.open(serverPlayer, table, placed.map(found -> TablePanel.of(table).toPanel(table, found))
                    .orElse(null));
        }
        return module.filter(value -> value.type().equals("fms")).isPresent() || attitude || nav || gauge || controlPanel
                ? net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide)
                : net.minecraft.world.InteractionResult.PASS;
    }

    static boolean isPanelModule(ItemStack stack) {
        return com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.isModule(stack);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return isPanelModule(stack) || isCreateWrench(stack)
                    ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                    : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level.getBlockEntity(pos) instanceof ModularTableBlockEntity table)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        var target = com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.target(table,
                hit.getDirection(), hit.getLocation());
        if (!isCreateWrench(stack)) {
            // A held item presses the module it hits; anywhere else it keeps its own use (modules install).
            return stack.isEmpty()
                    || com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction.claimsClick(stack, target)
                    ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                    : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        var placed = target.module();
        if (placed == null) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        if (!level.isClientSide) {
            var moduleStack = placed.owner().removeModuleStack(placed.module().column(), placed.module().row());
            if (moduleStack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            var inventory = new net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper(player.getInventory());
            var remainder = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(inventory, moduleStack, false);
            if (!remainder.isEmpty()) popResource(level, pos, remainder);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public net.minecraft.world.InteractionResult onSneakWrenched(BlockState state,
                                                                 net.minecraft.world.item.context.UseOnContext context) {
        if (context.getHand() != InteractionHand.MAIN_HAND || context.getPlayer() == null
                || !isCreateWrench(context.getPlayer().getMainHandItem())) return net.minecraft.world.InteractionResult.FAIL;
        return AvionicsWrenchable.super.onSneakWrenched(state, context);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Direction facing = state.getValue(FACING);
        // Support below, or a neighbour in the table's plane: a joined table that went may have been its cantilever root.
        return TableSupport.watches(facing, direction) && !canSurvive(state, level, pos)
                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    /** The module as an item, carrying its visual variant when it is not the default. */
    public static ItemStack itemStack(PanelGrid.Module module) {
        var stack = plainItemStack(module);
        com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariantStacks.write(stack, module.variant());
        return stack;
    }

    private static ItemStack plainItemStack(PanelGrid.Module module) {
        return switch (module.type()) {
            case "lamp" -> new ItemStack(ModBlocks.LAMP_MODULE.get());
            case "lamp_2x1" -> new ItemStack(ModBlocks.LAMP_MODULE_2X1.get());
            case "buzzer" -> new ItemStack(ModBlocks.BUZZER_MODULE.get());
            case ModularTableBlockEntity.AURAL_WARNING -> new ItemStack(ModBlocks.AURAL_WARNING_MODULE.get());
            case "fms" -> new ItemStack(ModBlocks.FMS_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ATTITUDE_INDICATOR ->
                    new ItemStack(ModBlocks.ATTITUDE_INDICATOR_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ATTITUDE_INDICATOR_3X3 ->
                    new ItemStack(ModBlocks.ATTITUDE_INDICATOR_3X3_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.NAVIGATION_DISPLAY ->
                    new ItemStack(ModBlocks.NAVIGATION_DISPLAY_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.NAVIGATION_DISPLAY_3X3 ->
                    new ItemStack(ModBlocks.NAVIGATION_DISPLAY_3X3_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ALTIMETER ->
                    new ItemStack(ModBlocks.ALTIMETER_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.VERTICAL_SPEED_INDICATOR ->
                    new ItemStack(ModBlocks.VERTICAL_SPEED_INDICATOR_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ALTIMETER_2X2 ->
                    new ItemStack(ModBlocks.ALTIMETER_2X2_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2 ->
                    new ItemStack(ModBlocks.VERTICAL_SPEED_INDICATOR_2X2_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.TURN_COORDINATOR ->
                    new ItemStack(ModBlocks.TURN_COORDINATOR_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.TURN_COORDINATOR_2X2 ->
                    new ItemStack(ModBlocks.TURN_COORDINATOR_2X2_MODULE.get());
            case PanelInputData.SWITCH -> new ItemStack(ModBlocks.SWITCH_MODULE.get());
            case PanelInputData.BUTTON -> new ItemStack(ModBlocks.BUTTON_MODULE.get());
            case PanelInputData.DIAL -> new ItemStack(ModBlocks.DIAL_MODULE.get());
            case "gauge" -> new ItemStack(ModBlocks.GAUGE_MODULE.get());
            case com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.EICAS_TILE ->
                    new ItemStack(ModBlocks.EICAS_SCREEN_TILE_MODULE.get());
            default -> ItemStack.EMPTY;
        };
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof ModularTableBlockEntity table) {
            // Modules running in from the joined tables before this one lose part of their support too.
            for (var placed : TablePanel.covering(table)) {
                if (placed.owner() == table) continue;
                var stack = placed.owner().removeModuleStack(placed.module().column(), placed.module().row());
                if (!stack.isEmpty()) popResource(level, pos, stack);
            }
            for (var stack : table.drainModuleStacks()) {
                popResource(level, pos, stack);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Nothing to pick on the resting cell of a tilted table: the tilt picking hits the drawn table instead. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(TILTED) ? Shapes.empty() : flatShape(state, level, pos);
    }

    /** A tilted table collides with the part of its tilted slab inside its own cell (a coarse staircase). */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(TILTED)) return flatShape(state, level, pos);
        return level.getBlockEntity(pos) instanceof ModularTableBlockEntity table ? table.tiltCollision() : Shapes.empty();
    }

    @Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return state.getValue(TILTED) ? net.minecraft.world.level.block.RenderShape.INVISIBLE
                : net.minecraft.world.level.block.RenderShape.MODEL;
    }

    /** The bare slab of a table facing {@code facing}. */
    public static VoxelShape slabShape(Direction facing) {
        return switch (facing) {
            case UP -> UP;
            case DOWN -> DOWN;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
        };
    }

    /** The table's shape at rest: the slab and its share of the modules over it. */
    public static VoxelShape flatShape(BlockState state, BlockGetter level, BlockPos pos) {
        var facing = state.getValue(FACING);
        VoxelShape shape = switch (facing) {
            case UP -> UP;
            case DOWN -> DOWN;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
        };
        if (level.getBlockEntity(pos) instanceof ModularTableBlockEntity table) {
            // Each table outlines its share of the modules over it, clipped at its own edges. The tiles of a fused
            // EICAS screen outline the whole screen once, not tile by tile.
            TablePanel panel = null;
            java.util.Set<Object> screens = new java.util.HashSet<>();
            for (var placed : TablePanel.covering(table)) {
                var module = placed.module();
                int column = placed.column(), row = placed.row(), width = module.width(), height = module.height();
                if (PanelCoordinates.isEicasTile(module.type())) {
                    if (panel == null) panel = TablePanel.of(table);
                    int ox = panel.originColumn(table), oy = panel.originRow(table);
                    var screen = com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel
                            .screenAt(panel, ox + column, oy + row).map(s -> s.fusion()).orElse(null);
                    if (screen != null && screen.area() > 1) {
                        if (!screens.add(screen)) continue;
                        column = screen.column() - ox;
                        row = screen.row() - oy;
                        width = screen.width();
                        height = screen.height();
                    }
                }
                double x = Math.max(0, column / 3.0 + 0.06);
                double z = Math.max(0, row / 3.0 + 0.06);
                var start = PanelCoordinates.fromPanel(facing, new Vec3(x, PanelCoordinates.SURFACE, z));
                var end = PanelCoordinates.fromPanel(facing, new Vec3(
                        Math.min(1, (column + width) / 3.0 - 0.06), PanelCoordinates.moduleTop(module.type(), facing),
                        Math.min(1, (row + height) / 3.0 - 0.06)));
                shape = Shapes.or(shape, Shapes.box(Math.min(start.x, end.x), Math.min(start.y, end.y), Math.min(start.z, end.z),
                        Math.max(start.x, end.x), Math.max(start.y, end.y), Math.max(start.z, end.z)));
            }
        }
        return shape;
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
