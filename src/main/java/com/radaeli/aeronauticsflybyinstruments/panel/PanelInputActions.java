package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.GpwsSensitivity;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasPageCause;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Server-side execution of physical cockpit input module actions. */
public final class PanelInputActions {
    private PanelInputActions() {}

    public static Optional<AvionicsComputerBlockEntity> findAvionicsComputer(ServerLevel level, TablePanel panel) {
        var source = ModularTableBlockEntity.connectedSource(level, panel);
        if (source.topology().status() != NetworkStatus.CONNECTED) return Optional.empty();
        for (NetworkDevice device : source.topology().devices()) {
            if (!"avionics_computer".equals(device.type())) continue;
            BlockPos pos = source.position().offset(device.x(), device.y(), device.z());
            if (!level.hasChunkAt(pos)) continue;
            if (level.getBlockEntity(pos) instanceof AvionicsComputerBlockEntity computer) {
                return Optional.of(computer);
            }
        }
        return Optional.empty();
    }

    /** A master-warning press: silences the panel's buzzers and acknowledges the systems alerts of the computer. */
    public static void acknowledge(ServerLevel level, TablePanel panel) {
        panel.setMuted(true);
        findAvionicsComputer(level, panel).ifPresent(AvionicsComputerBlockEntity::acknowledgeSystemAlerts);
    }

    public static void applySwitch(ServerLevel level, ModularTableBlockEntity table, int cellKey, PanelInputData data) {
        switch (data.switchAction()) {
            case REDSTONE_LINK -> table.notifyLinkPowerChanged(cellKey);
            case GPWS_INHIBIT -> findAvionicsComputer(level, TablePanel.of(table)).ifPresent(computer -> {
                if (PanelInputData.GPWS_TARGET_ALL.equals(data.gpwsTarget())) {
                    computer.setSwitchInhibited(null, data.switchOn());
                } else {
                    for (AlertChannel channel : AlertChannel.values()) {
                        if (channel.id().equals(data.gpwsTarget())) {
                            computer.setSwitchInhibited(channel, data.switchOn());
                            break;
                        }
                    }
                }
            });
            case GPWS_LOW_ALTITUDE -> findAvionicsComputer(level, TablePanel.of(table))
                    .ifPresent(computer -> computer.setSwitchLowAltitude(data.switchOn()));
            case LUA_INPUT -> { }
        }
    }

    public static void applyButton(ServerLevel level, ModularTableBlockEntity table, PanelInputData data,
                                   @Nullable ServerPlayer player) {
        var panel = TablePanel.of(table);
        switch (data.buttonAction()) {
            case SILENCE_PANEL -> {
                acknowledge(level, panel);
                if (player != null) {
                    player.displayClientMessage(Component.translatable(
                            "message.aeronautics_fly_by_instruments.panel.acknowledged"), true);
                }
            }
            case GPWS_TEST -> {
                var computer = findAvionicsComputer(level, panel);
                if (computer.isPresent()) computer.get().startTest();
                else panel.testPanel();
            }
            case FMS_CYCLE -> findFms(level, panel).ifPresent(fms -> {
                var waypoints = fms.fms().data().waypoints();
                if (waypoints.isEmpty()) return;
                var selected = fms.fms().data().selectedWaypointId().orElse(null);
                int index = -1;
                for (int i = 0; i < waypoints.size(); i++) {
                    if (waypoints.get(i).id().equals(selected)) {
                        index = i;
                        break;
                    }
                }
                var next = waypoints.get((index + 1) % waypoints.size());
                fms.owner().selectFmsWaypoint(fms.fms().column(), fms.fms().row(), next.id());
            });
            case FMS_CLEAR -> findFms(level, panel).ifPresent(fms ->
                    fms.owner().selectFmsWaypoint(fms.fms().column(), fms.fms().row(), null));
            case ND_MODE -> {
                // Flips every Navigation Display of the panel from its own page; none on the panel does nothing.
                for (var placed : panel.modules()) {
                    if (!PanelCoordinates.isNavDisplay(placed.module().type())) continue;
                    placed.owner().navDisplayAt(placed.module().column(), placed.module().row()).ifPresent(nav ->
                            placed.owner().setNavMode(placed.module().column(), placed.module().row(),
                                    nav.mode().toggled()));
                }
            }
            case ND_TERRAIN -> {
                // Turns the terrain map of every Navigation Display of the panel on or off together: on unless all
                // of them already show it.
                boolean allOn = true;
                for (var placed : panel.modules()) {
                    if (!PanelCoordinates.isNavDisplay(placed.module().type())) continue;
                    allOn &= placed.owner().navDisplayAt(placed.module().column(), placed.module().row())
                            .map(NavDisplayData::terrain).orElse(true);
                }
                for (var placed : panel.modules()) {
                    if (!PanelCoordinates.isNavDisplay(placed.module().type())) continue;
                    placed.owner().setNavTerrain(placed.module().column(), placed.module().row(), !allOn);
                }
            }
            // Every EICAS screen of the panel goes to its next page, and wraps to the first.
            case EICAS_PAGE -> {
                for (var screen : EicasPanel.of(panel)) {
                    var screenData = screen.owner().eicasData(screen.cell());
                    if (screenData == null) continue;
                    screen.owner().setEicasPage(screen.master().column(), screen.master().row(),
                            (screenData.activePage() + 1) % screenData.pages().size(), EicasPageCause.INPUT);
                }
            }
            case REDSTONE_LINK_PULSE, LUA_INPUT -> { }
        }
    }

    public static void applyDial(ServerLevel level, ModularTableBlockEntity table, int cellKey, PanelInputData data) {
        switch (data.dialAction()) {
            case REDSTONE_LINK -> table.notifyLinkPowerChanged(cellKey);
            case GPWS_SENSITIVITY -> findAvionicsComputer(level, TablePanel.of(table)).ifPresent(computer -> {
                GpwsSensitivity sensitivity = switch (data.dialValue()) {
                    case 0 -> GpwsSensitivity.LOW;
                    case 2 -> GpwsSensitivity.HIGH;
                    default -> GpwsSensitivity.NORMAL;
                };
                computer.setSensitivity(sensitivity);
            });
            // Position 0 to 4 is the range 125, 250, 500, 1000 or 2000 blocks on every Navigation Display of the panel.
            case ND_RANGE -> {
                int range = NavDisplayData.RANGES.get(Math.clamp(data.dialValue(), 0, NavDisplayData.RANGES.size() - 1));
                for (var placed : TablePanel.of(table).modules()) {
                    if (PanelCoordinates.isNavDisplay(placed.module().type())) {
                        placed.owner().setNavRange(placed.module().column(), placed.module().row(), range);
                    }
                }
            }
            // Each detent is 10 blocks: the altitude bug of every Altimeter Module on the panel follows the dial.
            case SELECTED_ALTITUDE -> table.applySelectedAltitudeDial(data.dialValue());
            // Position 0 to 5 is the page 1 to 6 of every EICAS screen of the panel that has it; the others stay.
            case EICAS_PAGE -> {
                for (var screen : EicasPanel.of(TablePanel.of(table))) {
                    var screenData = screen.owner().eicasData(screen.cell());
                    if (screenData == null || data.dialValue() >= screenData.pages().size()) continue;
                    screen.owner().setEicasPage(screen.master().column(), screen.master().row(), data.dialValue(),
                            EicasPageCause.INPUT);
                }
            }
            // Aural Warning Modules that follow a dial read its position at each callout sample.
            case MINIMUMS, LUA_INPUT -> { }
        }
    }

    private record FmsTarget(ModularTableBlockEntity owner, ModularTableBlockEntity.FmsModuleAt fms) {}

    /** The FMS a button drives: one on the button's own panel first, else the first one on the same avionics network. */
    private static Optional<FmsTarget> findFms(ServerLevel level, TablePanel panel) {
        var local = firstFms(panel);
        if (local.isPresent()) return local;
        var source = ModularTableBlockEntity.connectedSource(level, panel);
        if (source.topology().status() != NetworkStatus.CONNECTED) return Optional.empty();
        var members = new java.util.HashSet<>(panel.members());
        var tables = new java.util.ArrayList<ModularTableBlockEntity>();
        for (NetworkDevice device : com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager
                .withJoinedTables(level, source.position(), source.topology().devices())) {
            if (!"modular_table".equals(device.type())) continue;
            BlockPos pos = source.position().offset(device.x(), device.y(), device.z());
            if (!level.hasChunkAt(pos)) continue;
            if (level.getBlockEntity(pos) instanceof ModularTableBlockEntity table && !members.contains(table)) {
                tables.add(table);
            }
        }
        tables.sort(java.util.Comparator.comparingLong(table -> table.getBlockPos().asLong()));
        for (var table : tables) {
            var fms = table.fmsModules();
            if (!fms.isEmpty()) return Optional.of(new FmsTarget(table, fms.get(0)));
        }
        return Optional.empty();
    }

    private static Optional<FmsTarget> firstFms(TablePanel panel) {
        for (var placed : panel.modules()) {
            if (!"fms".equals(placed.module().type())) continue;
            var found = placed.owner().fmsAt(placed.module().column(), placed.module().row());
            if (found.isPresent()) return Optional.of(new FmsTarget(placed.owner(), found.get()));
        }
        return Optional.empty();
    }
}