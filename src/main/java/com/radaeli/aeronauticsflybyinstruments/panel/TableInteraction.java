package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.item.*;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Shared physical targeting and live-stack rules; never mutates the grid. */
public final class TableInteraction {
    private TableInteraction() {}

    public static void onRightClick(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().hasChunkAt(event.getPos())
                || !(event.getLevel().getBlockEntity(event.getPos()) instanceof ModularTableBlockEntity table)) return;
        Player player = event.getEntity();
        // The Wrench on a tile of an EICAS screen, sneaking, turns the screen (a plain Wrench click removes the tile).
        if (event.getHand() == InteractionHand.MAIN_HAND && player.isShiftKeyDown()
                && ModularTableBaseBlock.isCreateWrench(player.getMainHandItem())) {
            var hit = target(table, event.getHitVec().getDirection(), event.getHitVec().getLocation()).module();
            if (hit != null && PanelCoordinates.isEicasTile(hit.module().type())) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(event.getLevel().isClientSide));
                if (!event.getLevel().isClientSide) {
                    var panel = TablePanel.of(table);
                    var tile = panel.toPanel(table, hit);
                    EicasPanel.turn(panel, tile.column(), tile.row());
                }
                return;
            }
        }
        if (event.getHand() == InteractionHand.OFF_HAND
                && (isModule(player.getOffhandItem()) || ModularTableBaseBlock.isCreateWrench(player.getOffhandItem()))) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        } else if (event.getHand() == InteractionHand.MAIN_HAND && claimsClick(player.getMainHandItem(),
                target(table, event.getHitVec().getDirection(), event.getHitVec().getLocation()))) {
            // Vanilla sneaking bypass considers BOTH hands; the table deliberately does not.
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.TRUE);
            // The click belongs to the table: the held item must not pre-empt it.
            event.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE);
        }
    }

    /**
     * Whether a main-hand click works the table instead of using the held item. Any item presses a
     * module; an empty cell opens the panel to a bare hand only. The wrench keeps its own actions, and
     * so do Create's linking items: a Display Link must be placeable against a table.
     */
    public static boolean claimsClick(ItemStack held, Target target) {
        if (ModularTableBaseBlock.isCreateWrench(held)
                || held.getItem() instanceof com.simibubi.create.content.redstone.displayLink.ClickToLinkBlockItem) {
            return false;
        }
        return held.isEmpty() ? target.interactive() : target.module() != null;
    }

    /**
     * Hit cell in the clicked table's frame (0-2), or the anchor of the module hit, which may lie in
     * a joined table before this one (column/row are then negative in this frame).
     */
    public record Target(int column, int row, TablePanel.Placed module, boolean exposed) {
        public boolean interactive() { return exposed || module != null; }
    }

    /** The module in the main hand, already turned: {@code width}/{@code height} follow {@code rotation}. */
    public record HeldModule(String type, int width, int height, int rotation) {}

    public static java.util.Optional<HeldModule> heldModule(Player player) {
        if (player == null) return java.util.Optional.empty();
        return moduleType(player.getMainHandItem()).map(type -> {
            int rotation = com.radaeli.aeronauticsflybyinstruments.network.PanelNetwork.heldRotation(player, type);
            var size = ModuleRotation.footprint(type, rotation);
            return new HeldModule(type, size.width(), size.height(), rotation);
        });
    }

    /** The module type a stack mounts, or empty for any other item. */
    public static java.util.Optional<String> moduleType(ItemStack stack) {
        if (stack.isEmpty()) return java.util.Optional.empty();
        var item = stack.getItem();
        String type = item instanceof LampModuleItem ? "lamp"
                : item instanceof LampModule2x1Item ? "lamp_2x1"
                : item instanceof BuzzerModuleItem ? "buzzer"
                : item instanceof AuralWarningModuleItem ? ModularTableBlockEntity.AURAL_WARNING
                : item instanceof FmsModuleItem ? "fms"
                : item instanceof AttitudeIndicatorModuleItem attitude ? attitude.moduleType()
                : item instanceof com.radaeli.aeronauticsflybyinstruments.item.NavDisplayModuleItem nav ? nav.moduleType()
                : item instanceof com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem altitude ? altitude.moduleType()
                : item instanceof com.radaeli.aeronauticsflybyinstruments.item.TurnCoordinatorModuleItem turn ? turn.moduleType()
                : item instanceof com.radaeli.aeronauticsflybyinstruments.item.EicasTileModuleItem ? PanelCoordinates.EICAS_TILE
                : item instanceof SwitchModuleItem ? PanelInputData.SWITCH
                : item instanceof ButtonModuleItem ? PanelInputData.BUTTON
                : item instanceof DialModuleItem ? PanelInputData.DIAL
                : item instanceof com.radaeli.aeronauticsflybyinstruments.item.GaugeModuleItem ? "gauge"
                : null;
        return java.util.Optional.ofNullable(type);
    }

    public static boolean isModule(ItemStack stack) {
        return moduleType(stack).isPresent();
    }

    public static boolean validPlacement(UseOnContext context, String type) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND || stack.isEmpty()
                || stack != player.getMainHandItem() || !player.mayBuild()) return false;
        return moduleType(stack).filter(type::equals).isPresent();
    }

    /** A world hit point in the table's panel frame (0-1 across; 0-1 up from its back face). */
    public static Vec3 panelPoint(ModularTableBlockEntity table, Vec3 worldHit) {
        Direction facing = table.getBlockState().getValue(ModularTableBaseBlock.FACING);
        return PanelCoordinates.toPanel(facing, worldHit.subtract(Vec3.atLowerCornerOf(table.getBlockPos())));
    }

    public static Target target(ModularTableBlockEntity table, Direction hitFace, Vec3 worldHit) {
        Direction facing = table.getBlockState().getValue(ModularTableBaseBlock.FACING);
        Vec3 p = panelPoint(table, worldHit);
        if (!Double.isFinite(p.x) || !Double.isFinite(p.y) || !Double.isFinite(p.z))
            return new Target(-1, -1, null, false);
        // A side face on the elevated selection volume belongs to the entire installed footprint.
        // Includes modules running in from the joined tables before this one.
        for (TablePanel.Placed placed : TablePanel.covering(table)) {
            var module = placed.module();
            double x0 = placed.column() / 3.0 + .06, z0 = placed.row() / 3.0 + .06;
            double x1 = (placed.column() + module.width()) / 3.0 - .06;
            double z1 = (placed.row() + module.height()) / 3.0 - .06;
            if (p.y > PanelCoordinates.SURFACE + 1e-7 && p.y <= PanelCoordinates.moduleTop(module.type(), facing) + 1e-7
                    && p.x >= x0 - 1e-7 && p.x <= x1 + 1e-7
                    && p.z >= z0 - 1e-7 && p.z <= z1 + 1e-7)
                return new Target(placed.column(), placed.row(), placed, hitFace == facing);
        }
        int column = PanelCoordinates.cell(p.x), row = PanelCoordinates.cell(p.z);
        boolean exposed = hitFace == facing && column >= 0 && row >= 0
                && p.y >= PanelCoordinates.SURFACE - 1e-7 && p.y <= PanelCoordinates.MODULE_TOP + 1e-7;
        return new Target(column, row, exposed ? TablePanel.localAt(table, column, row).orElse(null) : null, exposed);
    }

    public static boolean canReach(net.minecraft.server.level.ServerPlayer player, ModularTableBlockEntity table) {
        return player.level() == table.getLevel() && player.level().hasChunkAt(table.getBlockPos())
                && PanelSpatial.entityWorldPosition(player).distanceToSqr(PanelSpatial.tableWorldPosition(table)) <= 64;
    }
}
