package com.radaeli.aeronauticsflybyinstruments.integration;

import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsDataChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsSignalSnapshot;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import net.minecraft.core.BlockPos;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.peripheral.IComputerAccess;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class TablePeripheralTest {
    private ModularTableBlockEntity table() {
        return new ModularTableBlockEntity(BlockPos.ZERO, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
    }

    @Test
    void calloutConfigIsReadAndMinimumsSetFromLua() throws LuaException {
        var table = table();
        var peripheral = new TablePeripheral(table);
        assertNull(peripheral.getCalloutConfig(), "No Aural Warning Module yet");
        assertEquals(0, peripheral.setMinimums(20));
        assertTrue(table.placeAuralWarning(2, 1));
        var config = peripheral.getCalloutConfig();
        assertEquals(3, config.get("column"));
        assertEquals(2, config.get("row"));
        assertEquals(java.util.List.of(50, 40, 30, 20, 10), config.get("marks"));
        assertEquals(0, config.get("minimums"));
        assertEquals("chime", config.get("systems"));

        assertEquals(1, peripheral.setMinimums(25));
        assertEquals(25, peripheral.getCalloutConfig().get("minimums"));
        assertEquals("set", peripheral.getCalloutConfig().get("minimumsSource"));
        assertThrows(LuaException.class, () -> peripheral.setMinimums(-1));
        assertThrows(LuaException.class, () -> peripheral.setMinimums(500));
    }

    @Test
    void attitudeDisplayModeIsReadAndHeldFromLua() throws Exception {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        assertThrows(LuaException.class, () -> peripheral.getAttitudeDisplayMode(1, 1), "No indicator yet");
        assertTrue(table.placeSpanning(com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ATTITUDE_INDICATOR_3X3,
                0, 0, 3, 3, null));
        assertEquals("auto", peripheral.getAttitudeDisplayMode(2, 2));
        assertTrue(peripheral.setAttitudeDisplayMode(3, 3, "NIGHT"), "Any cell, any case");
        assertFalse(peripheral.setAttitudeDisplayMode(1, 1, "night"), "Already night");
        assertEquals("night", peripheral.getAttitudeDisplayMode(1, 1));
        assertThrows(LuaException.class, () -> peripheral.setAttitudeDisplayMode(1, 1, "dusk"));
        assertThrows(LuaException.class, () -> peripheral.setAttitudeDisplayMode(1, 4, "day"));
        assertNotNull(TablePeripheral.class.getMethod("setAttitudeDisplayMode", int.class, int.class, String.class)
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
    }

    @Test
    void aTwoByTwoAltimeterAnswersOnEveryCellItCovers() throws Exception {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        assertTrue(table.placeSpanning(
                com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ALTIMETER_2X2, 0, 0, 2, 2, null));
        assertEquals("sea", peripheral.getAltimeter(1, 1).get("reference"));
        assertEquals("sea", peripheral.getAltimeter(2, 2).get("reference"), "A non-origin cell");
        assertThrows(LuaException.class, () -> peripheral.getVsi(2, 2));
        assertTrue(peripheral.setSelectedAltitude(2, 1, 300));
        assertEquals(300, peripheral.getAltimeter(1, 2).get("selectedAltitude"));
        assertTrue(table.removeModule(1, 1));
        assertTrue(table.placeSpanning(
                com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2,
                1, 1, 2, 2, null));
        assertEquals("bps", peripheral.getVsi(3, 3).get("unit"));
        assertEquals("bps", peripheral.getVsi(2, 2).get("unit"));
        assertThrows(LuaException.class, () -> peripheral.getAltimeter(3, 3));
        assertThrows(LuaException.class, () -> peripheral.getVsi(1, 1), "Outside the 2x2");
    }

    @Test
    void theTurnCoordinatorIsReadAndItsStandardRateSetFromLua() throws Exception {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        assertThrows(LuaException.class, () -> peripheral.getTurnCoordinator(1, 1), "Nothing there yet");
        assertTrue(table.placeSpanning(
                com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.TURN_COORDINATOR_2X2, 0, 0, 2, 2, null));
        var info = peripheral.getTurnCoordinator(2, 2);
        assertEquals(3.0, info.get("standardRate"));
        assertEquals("auto", info.get("display"));
        assertEquals("no_data", info.get("status"));
        assertFalse(info.containsKey("turnRate"));
        assertFalse(info.containsKey("wingAngle"));
        assertTrue(peripheral.setStandardRate(2, 1, 4.5), "Any covered cell");
        assertFalse(peripheral.setStandardRate(1, 1, 4.5), "Already 4.5");
        assertTrue(peripheral.setStandardRate(1, 1, 2.6), "Snapped to 2.5");
        assertEquals(2.5, peripheral.getTurnCoordinator(1, 1).get("standardRate"));
        assertThrows(LuaException.class, () -> peripheral.setStandardRate(1, 1, 9));
        assertThrows(LuaException.class, () -> peripheral.setStandardRate(1, 1, Double.NaN));
        assertThrows(LuaException.class, () -> peripheral.setStandardRate(3, 3, 3), "Outside the 2x2");
        assertNotNull(TablePeripheral.class.getMethod("getTurnCoordinator", int.class, int.class)
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
        assertNotNull(TablePeripheral.class.getMethod("setStandardRate", int.class, int.class, double.class)
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
    }

    @Test
    void theTurnCoordinatorDescriptionDerivesTheDialFromTheReadings() {
        var data = new com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorData();
        var link = com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link.OK;
        var status = com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorFeed.Status.values();
        var ok = TablePeripheral.describeTurnCoordinator(data,
                new com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorFeed.Sample(
                        status[0], link, 3.0, 7.5, 3.0));
        assertEquals("ok", ok.get("status"));
        assertEquals(3.0, ok.get("turnRate"));
        assertEquals(7.5, ok.get("slip"));
        assertEquals(20.0, ok.get("wingAngle"));
        assertEquals(-0.5, ok.get("ball"));
        var degraded = TablePeripheral.describeTurnCoordinator(data,
                new com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorFeed.Sample(
                        status[1], link, Double.NaN, -15, 3.0));
        assertEquals("degraded", degraded.get("status"));
        assertFalse(degraded.containsKey("turnRate"));
        assertFalse(degraded.containsKey("wingAngle"));
        assertEquals(1.0, degraded.get("ball"));
    }

    @Test
    void navDisplayIsReadAndSetFromLua() throws Exception {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        assertThrows(LuaException.class, () -> peripheral.getNavDisplay(1, 1), "No display yet");
        assertTrue(table.placeSpanning(com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.NAVIGATION_DISPLAY_3X3,
                0, 0, 3, 3, null));
        var info = peripheral.getNavDisplay(2, 2);
        assertEquals("rose", info.get("mode"));
        assertEquals(500, info.get("range"));
        assertEquals("heading_up", info.get("orientation"));
        assertEquals(25, info.get("cdiScale"));
        assertFalse(info.containsKey("heading"), "No reference unit on the test table: no heading");
        assertFalse(info.containsKey("eta"));
        assertFalse(info.containsKey("crossTrack"));

        assertTrue(peripheral.setNavMode(3, 3, "ARC"), "Any cell, any case");
        assertFalse(peripheral.setNavMode(1, 1, "arc"), "Already the map");
        assertEquals("arc", peripheral.getNavDisplay(1, 1).get("mode"));
        assertTrue(peripheral.setNavRange(1, 1, 2000));
        assertFalse(peripheral.setNavRange(2, 2, 2000), "Already 2000");
        assertEquals(2000, peripheral.getNavDisplay(1, 1).get("range"));
        assertThrows(LuaException.class, () -> peripheral.setNavMode(1, 1, "radar"));
        assertThrows(LuaException.class, () -> peripheral.setNavRange(1, 1, 300));
        assertThrows(LuaException.class, () -> peripheral.setNavRange(1, 4, 500));
        assertNotNull(TablePeripheral.class.getMethod("getNavDisplay", int.class, int.class)
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
        assertNotNull(TablePeripheral.class.getMethod("setNavMode", int.class, int.class, String.class)
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
        assertNotNull(TablePeripheral.class.getMethod("setNavRange", int.class, int.class, int.class)
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
    }

    @Test
    void navDisplayReadingsAreOmittedWhenUnknownAndPresentWhenKnown() {
        var data = new com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData();
        var sample = new com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.Sample(
                com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.Status.OK,
                com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link.OK,
                com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link.OK,
                com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.FmsState.OK, 90,
                java.util.List.of(new com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.Waypoint("Home", 85, 400, true)),
                80, -12, 10, Double.NaN, data.mode(), false, 500, 25);
        var result = TablePeripheral.describeNavDisplay(data, sample);
        assertEquals("Home", result.get("waypoint"));
        assertEquals(400.0, result.get("distance"));
        assertEquals(-12.0, result.get("crossTrack"));
        assertEquals(80.0, result.get("course"));
        assertEquals(90.0, result.get("heading"));
        assertEquals(10.0, result.get("groundSpeed"));
        assertFalse(result.containsKey("eta"), "Not closing: unknown");
    }

    @Test
    void buzzerIsVisibleThroughTheTableApiButCannotActivateLampOrSignalControls() throws LuaException {
        var table = table();
        assertTrue(table.placeBuzzer(2, 1));
        var peripheral = ComputerCraftIntegration.peripheral(table);
        var slot = peripheral.getSlot(3, 2);
        assertEquals("buzzer", slot.get("type"));
        assertEquals(1, slot.get("width"));
        assertEquals(1, slot.get("height"));
        assertEquals(slot, peripheral.getModules().getFirst());
        assertEquals(false, peripheral.getOutputs().getFirst().get("active"));
        assertThrows(LuaException.class, () -> peripheral.configureModule(3, 2, "terrain", 1));
        assertThrows(LuaException.class, () -> peripheral.setLampTestIntensity(3, 2, 15));
        assertThrows(LuaException.class, () -> peripheral.clearLampTestIntensity(3, 2));
    }

    @Test
    void exposesOneBasedSlotsAndFootprintQueries() throws LuaException {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        assertEquals("modular_table", peripheral.getType());
        assertEquals(Map.of("columns", 3, "rows", 3), peripheral.getGridSize());
        assertEquals(false, peripheral.getSlot(1, 1).get("occupied"));
        table.placeLamp(0, 0);
        assertEquals(true, peripheral.getSlot(1, 1).get("occupied"));
        assertEquals(1, peripheral.getSlot(1, 1).get("column"));
        assertEquals("lamp", peripheral.getSlot(1, 1).get("type"));
        assertEquals(1, peripheral.getModules().size());
        assertFalse(peripheral.canFit(1, 1, 1, 1));
        assertTrue(peripheral.canFit(2, 2, 2, 2));
        assertFalse(peripheral.canFit(3, 3, 2, 2));
        assertTrue(table.placeLamp2x1(1, 0, false));
        assertTrue(peripheral.configureModule(2, 1, "long_lamp", 0.5));
        assertTrue(peripheral.setTestSignal("long_lamp", 1));
        var longOutput = peripheral.getOutputs().stream().filter(output -> output.get("type").equals("lamp_2x1"))
                .findFirst().orElseThrow();
        assertEquals(true, longOutput.get("active"));
        assertTrue(peripheral.configureModule(1, 1, "terrain", 30));
        assertTrue(peripheral.setTestSignal("terrain", 35));
        var output = peripheral.getOutputs().getFirst();
        assertEquals(true, output.get("active"));
        assertEquals("terrain", output.get("channel"));
        assertEquals(35.0, output.get("signal"));
        assertTrue(peripheral.setTestSignal("terrain", 10));
        assertEquals(false, peripheral.getOutputs().getFirst().get("active"));
        assertThrows(LuaException.class, () -> peripheral.configureModule(1, 1, "", 1));
        assertThrows(LuaException.class, () -> peripheral.setTestSignal("test", Double.NaN));
        assertThrows(LuaException.class, () -> peripheral.getSlot(0, 1));
        assertThrows(LuaException.class, () -> peripheral.getSlot(1, 4));
        assertThrows(LuaException.class, () -> peripheral.canFit(1, 1, 0, 1));
    }

    @Test
    void tablePeripheralDoesNotExposeNetworkTopology() throws Exception {
        var peripheral = ComputerCraftIntegration.peripheral(table());
        assertThrows(NoSuchMethodException.class, () -> TablePeripheral.class.getMethod("getNetworkStatus"));
        assertThrows(NoSuchMethodException.class, () -> TablePeripheral.class.getMethod("getConnectedDevices"));
        assertNotNull(TablePeripheral.class.getMethod("getGridSize")
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
    }

    @Test
    void lampIntensityTestApiValidatesAndClearsTransientOverrides() throws Exception {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        table.placeLamp(0, 0);
        assertTrue(peripheral.setLampTestIntensity(1, 1, 8));
        assertEquals(8, table.lampRenderIntensity(table.grid().at(0, 0).orElseThrow()));
        assertThrows(LuaException.class, () -> peripheral.setLampTestIntensity(1, 1, 16));
        assertThrows(LuaException.class, () -> peripheral.setLampTestIntensity(2, 1, 4));
        assertThrows(LuaException.class, () -> peripheral.clearLampTestIntensity(4, 1));
        assertTrue(peripheral.clearLampTestIntensity(1, 1));
        assertEquals(0, table.lampRenderIntensity(table.grid().at(0, 0).orElseThrow()));

        assertNotNull(TablePeripheral.class.getMethod("setLampTestIntensity", int.class, int.class, int.class)
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
        assertNotNull(TablePeripheral.class.getMethod("clearLampTestIntensity", int.class, int.class)
                .getAnnotation(dan200.computercraft.api.lua.LuaFunction.class));
    }

    @Test
    void longLampHasIndependentSignalAndVisualTestControlsAcrossItsFootprint() throws LuaException {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        assertTrue(table.placeLamp2x1(0, 0, false));
        assertTrue(peripheral.configureModule(1, 1, "warning", 2));
        assertTrue(peripheral.setTestSignal("warning", 2));
        var longLamp = table.grid().modules().getFirst();
        assertTrue(table.isModuleActive(longLamp));
        assertTrue(peripheral.setLampTestIntensity(2, 1, 11));
        assertEquals(11, table.lampRenderIntensity(longLamp));
        assertTrue(peripheral.clearLampTestIntensity(2, 1));
        assertEquals(15, table.lampRenderIntensity(longLamp));
    }

    @Test
    void fmsPeripheralExposesWaypointCrudSelectionAndTypedSignalContracts() throws Exception {
        var waypoint = new FmsWaypoint(java.util.UUID.randomUUID(), "Home", "minecraft:overworld", 30, 70, -12);
        var data = new FmsModuleData(java.util.UUID.randomUUID(), java.util.List.of(waypoint), waypoint.id());
        var table = table();
        assertTrue(table.placeFmsModule(0, 0, data));
        var peripheral = ComputerCraftIntegration.peripheral(table);

        var waypoints = peripheral.getFmsWaypoints(1, 1);
        assertEquals(1, waypoints.size());
        assertEquals("Home", waypoints.getFirst().get("name"));
        assertEquals(true, waypoints.getFirst().get("selected"));
        var signals = peripheral.getFmsSignals(1, 1);
        assertEquals(true, ((Map<?, ?>) signals.get("waypoint_selected")).get("value"));
        assertEquals("unavailable", ((Map<?, ?>) signals.get("distance_to_waypoint")).get("status"));
        assertTrue(peripheral.getNetworkSignals().isEmpty());

        var channels = table.avionicsSignals();
        assertEquals(2, channels.size());
        assertEquals(java.util.Set.of("waypoint_selected", "distance_to_waypoint"), channels.stream()
                .map(AvionicsDataChannel::name).collect(java.util.stream.Collectors.toSet()));
        assertTrue(channels.stream().allMatch(channel -> channel.metadata().equals(
                Map.of("module_column", 1, "module_row", 1))));

        for (String method : java.util.List.of("getFmsWaypoints", "getFmsSignals", "getNetworkSignals",
                "createWaypoint", "updateWaypoint", "deleteWaypoint", "selectWaypoint", "clearWaypointSelection")) {
            assertTrue(java.util.Arrays.stream(TablePeripheral.class.getMethods())
                    .filter(candidate -> candidate.getName().equals(method))
                    .anyMatch(candidate -> candidate.isAnnotationPresent(dan200.computercraft.api.lua.LuaFunction.class)),
                    method + " must be exposed to CC:Tweaked");
        }
        assertThrows(LuaException.class, () -> peripheral.getFmsWaypoints(3, 3));
        assertThrows(LuaException.class, () -> peripheral.selectWaypoint(1, 1, "not-a-uuid"));
        assertThrows(LuaException.class, () -> peripheral.selectWaypoint(1, 1, ""));
    }

    @Test
    void fmsSignalEventsOnlyPublishChannelsWhoseValuesChanged() {
        var waypoint = new FmsWaypoint(java.util.UUID.randomUUID(), "Home", "minecraft:overworld", 1, 64, 1);
        var data = new FmsModuleData(java.util.UUID.randomUUID(), java.util.List.of(waypoint), waypoint.id());
        var table = table();
        table.placeFmsModule(0, 0, data);
        var module = new ModularTableBlockEntity.FmsModuleAt(0, 0, data);
        var previous = new FmsSignalSnapshot(SensorReading.valid(false, "boolean", 1),
                SensorReading.unavailable("blocks", 1));
        var current = new FmsSignalSnapshot(SensorReading.valid(true, "boolean", 2),
                SensorReading.unavailable("blocks", 2));
        var events = new ArrayList<Object[]>();
        var computer = (IComputerAccess) Proxy.newProxyInstance(IComputerAccess.class.getClassLoader(),
                new Class<?>[]{IComputerAccess.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getAttachmentName" -> "right";
                    case "queueEvent" -> { events.add(arguments); yield null; }
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> null;
                });
        var peripheral = ComputerCraftIntegration.peripheral(table);
        peripheral.attach(computer);
        peripheral.fmsWaypointChanged("selected", table.grid().modules().getFirst(), waypoint, true);
        assertEquals("modular_table_fms_waypoint_changed", events.getFirst()[0]);
        Object[] waypointArgs = (Object[]) events.getFirst()[1];
        assertEquals(true, ((Map<?, ?>) waypointArgs[4]).get("selected"));
        peripheral.fmsSignalChanged(module, previous, current);

        assertEquals(2, events.size());
        assertEquals("modular_table_fms_signal_changed", events.get(1)[0]);
        Object[] args = (Object[]) events.get(1)[1];
        assertEquals("waypoint_selected", args[3]);
        peripheral.detach(computer);
    }

    @Test
    void publishesAttachmentActionAndModuleAndStopsAfterDetach() {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        var events = new ArrayList<Object[]>();
        var computer = (IComputerAccess) Proxy.newProxyInstance(IComputerAccess.class.getClassLoader(),
                new Class<?>[]{IComputerAccess.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getAttachmentName" -> "back";
                    case "queueEvent" -> { events.add(arguments); yield null; }
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> null;
                });
        table.placeLamp(1, 2);
        var module = table.grid().at(1, 2).orElseThrow();
        peripheral.attach(computer);
        peripheral.moduleChanged("placed", module);
        assertEquals(1, events.size());
        assertEquals("modular_table_changed", events.getFirst()[0]);
        var arguments = (Object[]) events.getFirst()[1];
        assertEquals("back", arguments[0]);
        assertEquals("placed", arguments[1]);
        assertEquals(TablePeripheral.describe(module), arguments[2]);
        peripheral.detach(computer);
        peripheral.moduleChanged("removed", module);
        assertEquals(1, events.size());
    }

    @Test
    void luaLampStateApiValidatesModeArgumentsAndSupportsLongLamps() throws LuaException {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        assertTrue(table.placeLamp(0, 0));
        assertTrue(table.placeLamp2x1(1, 0, false));
        assertTrue(table.placeBuzzer(0, 1));

        // Out of range, empty cell, buzzer, or lamp still in GPWS mode must fail clearly.
        assertThrows(LuaException.class, () -> peripheral.setLampState(0, 1, true,
                java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty()));
        assertThrows(LuaException.class, () -> peripheral.setLampState(3, 3, true,
                java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty()));
        assertThrows(LuaException.class, () -> peripheral.setLampState(1, 2, true,
                java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty()));
        assertThrows(LuaException.class, () -> peripheral.setLampState(1, 1, true,
                java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty()));
        assertThrows(LuaException.class, () -> peripheral.clearLampState(1, 1));

        // getLampState works on any installed lamp and reports its indication.
        assertEquals("caution", peripheral.getLampState(1, 1).get("indication"));
        assertEquals(false, peripheral.getLampState(1, 1).get("lit"));

        assertTrue(peripheral.setIndication(1, 1, "lua"));
        assertTrue(peripheral.getIndications("lamp").contains("lua"));
        assertFalse(peripheral.getIndications("buzzer").contains("lua"));

        assertTrue(peripheral.setLampState(1, 1, true, java.util.Optional.of("red"),
                java.util.Optional.of("fast"), java.util.Optional.of(11)));
        assertEquals(Map.of("lit", true, "color", "red", "blink", "fast", "intensity", 11, "indication", "lua"),
                peripheral.getLampState(1, 1));

        // Turning off without specifying color keeps the red lens glass.
        assertTrue(peripheral.setLampState(1, 1, false, java.util.Optional.empty(),
                java.util.Optional.empty(), java.util.Optional.empty()));
        assertEquals(Map.of("lit", false, "color", "red", "blink", "solid", "intensity", 0, "indication", "lua"),
                peripheral.getLampState(1, 1));

        // Clear resets back to default unlit amber.
        assertTrue(peripheral.clearLampState(1, 1));
        assertEquals(Map.of("lit", false, "color", "amber", "blink", "solid", "intensity", 0, "indication", "lua"),
                peripheral.getLampState(1, 1));

        // Argument validation: color, blink, intensity bounds.
        assertThrows(LuaException.class, () -> peripheral.setLampState(1, 1, true,
                java.util.Optional.of("green"), java.util.Optional.empty(), java.util.Optional.empty()));
        assertThrows(LuaException.class, () -> peripheral.setLampState(1, 1, true,
                java.util.Optional.empty(), java.util.Optional.of("strobe"), java.util.Optional.empty()));
        assertThrows(LuaException.class, () -> peripheral.setLampState(1, 1, true,
                java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.of(16)));
        assertThrows(LuaException.class, () -> peripheral.setLampState(1, 1, true,
                java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.of(-1)));

        // 2x1 lamp responds across both cells of its footprint.
        assertTrue(peripheral.setIndication(3, 1, "lua"));
        assertTrue(peripheral.setLampState(3, 1, true, java.util.Optional.of("amber"),
                java.util.Optional.of("slow"), java.util.Optional.of(9)));
        assertEquals(true, peripheral.getLampState(2, 1).get("lit"));
        assertEquals("slow", peripheral.getLampState(2, 1).get("blink"));
        assertEquals(9, peripheral.getLampState(3, 1).get("intensity"));
    }

    @Test
    void inputModulesExposeStatesAndFireSingleTransitionEvents() throws LuaException {
        var table = table();
        var peripheral = ComputerCraftIntegration.peripheral(table);
        var events = new ArrayList<Object[]>();
        var computer = (IComputerAccess) Proxy.newProxyInstance(IComputerAccess.class.getClassLoader(),
                new Class<?>[]{IComputerAccess.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getAttachmentName" -> "bottom";
                    case "queueEvent" -> { events.add(arguments); yield null; }
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> null;
                });
        peripheral.attach(computer);

        assertTrue(table.placeSwitch(0, 0));
        assertTrue(table.placeButton(1, 0));
        assertTrue(table.placeDial(2, 0));
        var dialCfg = new com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData();
        dialCfg.setDialAction(com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData.DialAction.LUA_INPUT);
        dialCfg.setDialSteps(3);
        assertTrue(table.configureInputModule(2, 0, dialCfg));
        events.clear();

        assertEquals(3, peripheral.getInputs().size());
        assertEquals(false, peripheral.getInputState(1, 1));
        assertEquals(false, peripheral.getInputState(2, 1));
        assertEquals(0, peripheral.getInputState(3, 1));
        assertThrows(LuaException.class, () -> peripheral.getInputState(1, 2));
        assertThrows(LuaException.class, () -> peripheral.getInputState(0, 1));

        // Switch toggle -> single modular_table_switch_toggled event
        assertTrue(table.activateInputModule(0, 0, null));
        assertEquals(true, peripheral.getInputState(1, 1));
        assertEquals(1, events.size());
        assertEquals("modular_table_switch_toggled", events.getFirst()[0]);
        assertArrayEquals(new Object[]{"bottom", 1, 1, true}, (Object[]) events.getFirst()[1]);

        // Button press -> single modular_table_button_pressed event
        events.clear();
        assertTrue(table.activateInputModule(1, 0, null));
        assertEquals(true, peripheral.getInputState(2, 1));
        assertEquals(1, events.size());
        assertEquals("modular_table_button_pressed", events.getFirst()[0]);
        assertArrayEquals(new Object[]{"bottom", 2, 1}, (Object[]) events.getFirst()[1]);

        // Dial step -> single modular_table_dial_changed event; clamping at bounds emits nothing!
        events.clear();
        assertTrue(table.stepDialModule(2, 0, -1), "Clamped at 0");
        assertTrue(events.isEmpty(), "Clamped dial at minimum must not emit modular_table_dial_changed");
        assertTrue(table.stepDialModule(2, 0, 1));
        assertEquals(1, peripheral.getInputState(3, 1));
        assertEquals(1, events.size());
        assertEquals("modular_table_dial_changed", events.getFirst()[0]);
        assertArrayEquals(new Object[]{"bottom", 3, 1, 1, 3}, (Object[]) events.getFirst()[1]);

        assertTrue(table.stepDialModule(2, 0, 1));
        assertTrue(table.stepDialModule(2, 0, 1));
        events.clear();
        assertTrue(table.stepDialModule(2, 0, 1), "Clamped at maxSteps");
        assertTrue(events.isEmpty(), "Clamped dial at maximum must not emit modular_table_dial_changed");
    }

    @Test
    void computerCraftMethodSupplierBindsEveryLuaFunctionOnTablePeripheral() {
        var peripheral = ComputerCraftIntegration.peripheral(table());
        var bound = dan200.computercraft.core.asm.PeripheralMethodSupplier.create(java.util.List.of())
                .getSelfMethods(peripheral).keySet();
        assertTrue(bound.containsAll(java.util.List.of(
                "setLampState", "clearLampState", "getLampState", "getInputs", "getInputState")));
    }
}
