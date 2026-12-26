package com.radaeli.aeronauticsflybyinstruments.avionics;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.integration.ComputerCraftIntegration;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.core.asm.PeripheralMethodSupplier;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AvionicsComputerPeripheralTest {
    private record QueuedEvent(String name, String side, List<Object> args) {}

    private static AvionicsComputerBlockEntity computer() {
        return new AvionicsComputerBlockEntity(BlockPos.ZERO, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
    }

    private static IComputerAccess attachRecorder(AvionicsComputerPeripheral peripheral, String side,
                                                  List<QueuedEvent> sink) {
        var access = (IComputerAccess) Proxy.newProxyInstance(IComputerAccess.class.getClassLoader(),
                new Class<?>[]{IComputerAccess.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getAttachmentName" -> side;
                    case "queueEvent" -> {
                        String eventName = (String) arguments[0];
                        Object[] varargs = (Object[]) arguments[1];
                        String attachment = (String) varargs[0];
                        List<Object> rest = new ArrayList<>();
                        for (int i = 1; i < varargs.length; i++) rest.add(varargs[i]);
                        sink.add(new QueuedEvent(eventName, attachment, List.copyOf(rest)));
                        yield null;
                    }
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> null;
                });
        peripheral.attach(access);
        return access;
    }

    private static GpwsSample connectedSample(long gameTime, double clearance) {
        return new GpwsSample(gameTime, NetworkStatus.CONNECTED, 2,
                1, false, OptionalDouble.of(clearance), gameTime,
                0, false, false, false, List.of(), OptionalDouble.of(0.0));
    }

    @Test
    void gpwsStateAndAlertEventsFireOnlyOnRealTransitionsWithoutPerTickSpam() {
        var entity = computer();
        var peripheral = ComputerCraftIntegration.peripheral(entity);
        var events = new ArrayList<QueuedEvent>();
        attachRecorder(peripheral, "top", events);

        var altimeter = List.of(new AvionicsSensor("radar_altimeter", "primary", 0, -1, 0,
                AvionicsSensor.OK, OptionalDouble.of(30.0), "blocks", AvionicsSensor.ISSUE_NONE));

        // Boot into normal flight at 30m: inop -> normal once, no active alert severities.
        entity.applySample(connectedSample(5, 30.0), altimeter, false, 5);
        entity.applySample(connectedSample(10, 30.0), altimeter, false, 5);
        entity.applySample(connectedSample(15, 30.0), altimeter, false, 5);

        var stateEvents = events.stream().filter(e -> e.name().equals(AvionicsComputerPeripheral.GPWS_STATE_EVENT)).toList();
        var alertEvents = events.stream().filter(e -> e.name().equals(AvionicsComputerPeripheral.GPWS_ALERT_EVENT)).toList();
        assertEquals(1, stateEvents.size(), "Steady flight must not repeat gpws_state_changed");
        assertEquals(List.of("inop", "normal"), stateEvents.getFirst().args());
        assertTrue(alertEvents.isEmpty(), "UNAVAILABLE -> INACTIVE warmup must not fire gpws_alert_changed");

        events.clear();

        // Descend gently to 6m (cruise/level envelope: <= 8m is TOO_LOW CAUTION after 2 confirmation samples).
        entity.applySample(connectedSample(20, 6.0), altimeter, false, 5); // verticalSpeed = -96 b/s -> approach/sink!
        // Keep level at 6.0m so verticalSpeed settles to 0 and TOO_LOW CAUTION latches cleanly.
        entity.applySample(connectedSample(25, 6.0), altimeter, false, 5);
        entity.applySample(connectedSample(30, 6.0), altimeter, false, 5);
        entity.applySample(connectedSample(35, 6.0), altimeter, false, 5);

        events.clear();
        // Now at 6.0m in CAUTION (too_low). Repeat steady samples at 6.0m: zero events must fire!
        entity.applySample(connectedSample(40, 6.0), altimeter, false, 5);
        entity.applySample(connectedSample(45, 6.0), altimeter, false, 5);
        assertEquals("caution", entity.status().level().id());
        assertTrue(events.stream().noneMatch(e -> e.name().equals(AvionicsComputerPeripheral.GPWS_STATE_EVENT)));
        assertTrue(events.stream().noneMatch(e -> e.name().equals(AvionicsComputerPeripheral.GPWS_ALERT_EVENT)));

        // Step down slowly to 2.5m (level verticalSpeed = -0.4 -> not approach, <= 3m is TOO_LOW WARNING after 2 samples).
        entity.applySample(connectedSample(100, 5.0), altimeter, false, 100);
        entity.applySample(connectedSample(200, 2.5), altimeter, false, 100);
        events.clear();
        entity.applySample(connectedSample(300, 2.5), altimeter, false, 100);

        stateEvents = events.stream().filter(e -> e.name().equals(AvionicsComputerPeripheral.GPWS_STATE_EVENT)).toList();
        alertEvents = events.stream().filter(e -> e.name().equals(AvionicsComputerPeripheral.GPWS_ALERT_EVENT)).toList();
        assertEquals(1, stateEvents.size());
        assertEquals("top", stateEvents.getFirst().side());
        assertEquals(List.of("caution", "warning"), stateEvents.getFirst().args());
        assertEquals(1, alertEvents.size());
        assertEquals(List.of("too_low", "caution", "warning"), alertEvents.getFirst().args());

        // Self-test transitions warning -> test -> normal cleanly when climbing back to 30m.
        events.clear();
        entity.applySample(connectedSample(305, 30.0), altimeter, true, 5);
        stateEvents = events.stream().filter(e -> e.name().equals(AvionicsComputerPeripheral.GPWS_STATE_EVENT)).toList();
        assertEquals(1, stateEvents.size());
        assertEquals(List.of("warning", "test"), stateEvents.getFirst().args());
    }

    @Test
    void setInhibitedAndGetInhibitedSupportIndividualFunctionsAndAllWithoutDuplicateEvents() throws LuaException {
        var entity = computer();
        var peripheral = ComputerCraftIntegration.peripheral(entity);
        var events = new ArrayList<QueuedEvent>();
        attachRecorder(peripheral, "back", events);

        @SuppressWarnings("unchecked")
        var initial = (Map<String, Object>) peripheral.getInhibited(Optional.empty());
        assertEquals(6, initial.size());
        assertFalse(initial.containsKey("sensor_fail"));
        assertTrue(initial.values().stream().allMatch(Boolean.FALSE::equals));
        assertEquals(false, peripheral.getInhibited(Optional.of("too_low")));
        assertEquals(false, peripheral.getInhibited(Optional.of("all")));

        assertTrue(peripheral.setInhibited("too_low", true));
        assertFalse(peripheral.setInhibited("too_low", true), "Repeating identical state returns false and emits nothing");
        assertEquals(true, peripheral.getInhibited(Optional.of("too_low")));
        assertEquals(false, peripheral.getInhibited(Optional.of("all")));
        assertEquals(1, events.stream().filter(e -> e.name().equals(AvionicsComputerPeripheral.CONFIGURATION_EVENT)).count());

        events.clear();
        assertTrue(peripheral.setInhibited("all", true));
        assertEquals(true, peripheral.getInhibited(Optional.of("all")));
        assertEquals(1, events.stream().filter(e -> e.name().equals(AvionicsComputerPeripheral.CONFIGURATION_EVENT)).count(),
                "Batch inhibit 'all' must publish only one configuration event");

        assertFalse(peripheral.setInhibited("sensor_fail", true));
        assertFalse(peripheral.setInhibited("unknown_channel", true));
        assertThrows(LuaException.class, () -> peripheral.getInhibited(Optional.of("unknown_channel")));
    }

    @Test
    void playCalloutTakesCatalogNamesAndNeedsASpeakingModule() throws LuaException {
        var peripheral = new AvionicsComputerPeripheral(computer());
        assertThrows(LuaException.class, () -> peripheral.playCallout("hello"));
        assertFalse(peripheral.playCallout("minimums"), "No level, no Aural Warning Module: refused");
    }

    @Test
    void computerCraftMethodSupplierBindsEveryLuaFunctionOnAvionicsComputerPeripheral() {
        var peripheral = ComputerCraftIntegration.peripheral(computer());
        var bound = PeripheralMethodSupplier.create(List.of()).getSelfMethods(peripheral).keySet();
        assertEquals(Set.of("getStatus", "getSensors", "getAlerts", "getConfiguration", "test",
                "setSensitivity", "setInhibited", "getInhibited", "getSystems", "setSystemInhibited",
                "getSystemInhibited", "playCallout", "setLowAltitude"), bound);
    }
}
