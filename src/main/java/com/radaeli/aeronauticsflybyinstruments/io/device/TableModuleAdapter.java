package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.fms.FmsLocation;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsSignalLogic;
import com.radaeli.aeronauticsflybyinstruments.fms.NavMath;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.panel.LampIndication;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;

/** The modules of a Modular Table: what the pilot sets, what the lamps show and where the FMS is going. */
final class TableModuleAdapter extends SensorAdapter<ModularTableBlockEntity> {
    TableModuleAdapter() {
        super(ModularTableBlockEntity.class);
    }

    @Override
    void pins(DeviceContext context, ModularTableBlockEntity table, DevicePins pins) {
        PanelGrid.Module module = TableModules.of(context);
        switch (TableModules.type(module)) {
            case TableModules.LAMP -> {
                pins.flag("lit", table.isModuleActive(module));
                pins.option("color", ids(LampIndication.Color.values()), id(table.lampColor(module)));
            }
            case TableModules.BUZZER -> {
                pins.flag("active", table.isModuleActive(module));
                pins.number("volume", "%", new ValueRange(0, 100), module.buzzerVolume());
                pins.flag("muted", table.muted());
            }
            case TableModules.SWITCH -> pins.flag("switch_on", input(table, module).switchOn());
            case TableModules.BUTTON -> pins.flag("pressed", table.isButtonPressed(module));
            case TableModules.DIAL -> {
                PanelInputData dial = input(table, module);
                int last = Math.max(1, dial.effectiveDialSteps());
                pins.number("dial_position", "", new ValueRange(0, last), dial.dialValue());
                pins.number("dial_percent", "%", new ValueRange(0, 100), dial.dialValue() * 100.0 / last);
                pins.number("dial_last", "", null, last);
            }
            case TableModules.FMS -> fms(context, table, module, pins);
            case null, default -> throw new IllegalStateException("Not a device: " + module.type());
        }
    }

    private static PanelInputData input(ModularTableBlockEntity table, PanelGrid.Module module) {
        return table.inputDataAt(module.column(), module.row()).orElseGet(PanelInputData::new);
    }

    private static void fms(DeviceContext context, ModularTableBlockEntity table, PanelGrid.Module module, DevicePins pins) {
        var data = table.fmsAt(module.column(), module.row()).orElseThrow().data();
        var here = FmsLocation.forBlockEntity(table);
        String dimension = context.level().dimension().location().toString();
        var target = data.selectedWaypoint().filter(waypoint -> waypoint.dimension().equals(dimension)).orElse(null);
        var distance = FmsSignalLogic.sample(data, dimension, here, context.now()).distanceToWaypoint().value();
        pins.flag("waypoint_selected", data.selectedWaypoint().isPresent());
        pins.text("waypoint", data.selectedWaypoint().map(waypoint -> waypoint.name()).orElse(""));
        pins.number("distance", "m", null, distance.map(DeviceValue::of).orElse(DeviceValue.none(NoReading.UNAVAILABLE)));
        pins.number("bearing", "\u00b0", new ValueRange(0, 360), target == null ? DeviceValue.none(NoReading.UNAVAILABLE)
                : DeviceValue.of(NavMath.bearingDegrees(here.x, here.z, target.x(), target.z())));
        pins.number("waypoint_height", "m", null, target == null ? DeviceValue.none(NoReading.UNAVAILABLE)
                : DeviceValue.of(target.y()));
        pins.number("waypoint_count", "", null, data.waypoints().size());
    }
}
