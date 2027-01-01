package com.radaeli.aeronauticsflybyinstruments.integration;

import com.radaeli.aeronauticsflybyinstruments.panel.LampIndication;
import com.radaeli.aeronauticsflybyinstruments.panel.LuaLampState;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsSignalSnapshot;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Lua coordinates are 1-based. Modules are installed physically, not created through Lua. */
public final class TablePeripheral implements IPeripheral, PeripheralEvents.Table {
    public static final String SWITCH_EVENT = "modular_table_switch_toggled";
    public static final String BUTTON_EVENT = "modular_table_button_pressed";
    public static final String DIAL_EVENT = "modular_table_dial_changed";
    public static final String EICAS_PAGE_EVENT = "modular_table_eicas_page_changed";
    private final ModularTableBlockEntity table;
    private final Set<IComputerAccess> computers = ConcurrentHashMap.newKeySet();

    public TablePeripheral(ModularTableBlockEntity table) { this.table = table; }
    @Override public String getType() { return "modular_table"; }
    @Override public Object getTarget() { return table; }
    @Override public boolean equals(IPeripheral other) {
        return other instanceof TablePeripheral peripheral && peripheral.table == table;
    }
    @Override public void attach(IComputerAccess computer) {
        computers.add(computer);
    }
    @Override public void detach(IComputerAccess computer) {
        computers.remove(computer);
    }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getGridSize() {
        return Map.of("columns", PanelGrid.SIZE, "rows", PanelGrid.SIZE);
    }

    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getModules() {
        return table.grid().modules().stream().map(TablePeripheral::describe).toList();
    }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getSlot(int column, int row) throws LuaException {
        validateCell(column, row);
        return table.grid().at(column - 1, row - 1).map(TablePeripheral::describe)
                .orElseGet(() -> Map.of("occupied", false, "column", column, "row", row));
    }

    @LuaFunction(mainThread = true)
    public boolean canFit(int column, int row, int width, int height) throws LuaException {
        validateCell(column, row);
        if (width < 1 || height < 1 || width > PanelGrid.SIZE || height > PanelGrid.SIZE) {
            throw new LuaException("Footprint dimensions must be between 1 and 3");
        }
        return table.grid().canFit(column - 1, row - 1, width, height);
    }

    @LuaFunction(mainThread = true)
    public boolean configureModule(int column, int row, String channel, double threshold) throws LuaException {
        validateCell(column, row);
        if (channel == null || channel.isBlank() || channel.length() > 64) throw new LuaException("Channel must contain 1 to 64 characters");
        if (!Double.isFinite(threshold)) throw new LuaException("Threshold must be finite");
        if (table.grid().at(column - 1, row - 1).filter(ModularTableBlockEntity::isLampModule).isEmpty()) {
            throw new LuaException("Only installed lamp modules can be configured");
        }
        return table.configureModule(column - 1, row - 1, channel, threshold);
    }

    /** The panel's ball-joint tilt, degrees: {@code x} turns the face right, {@code y} up (north on floor tables). */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getPanelTilt() {
        var tilt = table.tiltState().tilt();
        return Map.of("x", tilt.x(), "y", tilt.y(), "angle", tilt.angle(),
                "max", com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltControl.limit());
    }

    /**
     * Tilts the whole panel on its Table Holders (5-degree steps, animated). Returns true, or false and the reason:
     * no_holder, resting, too_steep, rods, blocked or unloaded.
     */
    @LuaFunction(mainThread = true)
    public Object[] setPanelTilt(int x, int y) {
        if (!(table.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return new Object[]{false, "unloaded"};
        var outcome = com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltControl.request(level, TablePanel.of(table),
                new com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt(x, y));
        return outcome.ok() ? new Object[]{true} : new Object[]{false, outcome.result().id()};
    }

    @LuaFunction(mainThread = true)
    public boolean setTestSignal(String channel, double value) throws LuaException {
        if (channel == null || channel.isBlank() || channel.length() > 64) throw new LuaException("Channel must contain 1 to 64 characters");
        if (!Double.isFinite(value)) throw new LuaException("Signal must be finite");
        return TablePanel.of(table).setTestSignal(channel, value);
    }

    @LuaFunction(mainThread = true)
    public boolean setLampTestIntensity(int column, int row, int intensity) throws LuaException {
        validateCell(column, row);
        if (intensity < 0 || intensity > 15) throw new LuaException("Lamp intensity must be between 0 and 15");
        if (table.grid().at(column - 1, row - 1).filter(ModularTableBlockEntity::isLampModule).isEmpty()) {
            throw new LuaException("Test intensity is available only for installed lamps");
        }
        return table.setLampTestIntensity(column - 1, row - 1, intensity);
    }

    @LuaFunction(mainThread = true)
    public boolean clearLampTestIntensity(int column, int row) throws LuaException {
        validateCell(column, row);
        if (table.grid().at(column - 1, row - 1).filter(ModularTableBlockEntity::isLampModule).isEmpty()) {
            throw new LuaException("Test intensity is available only for installed lamps");
        }
        return table.clearLampTestIntensity(column - 1, row - 1);
    }

    @LuaFunction(mainThread = true)
    public boolean setLampState(int column, int row, boolean lit, Optional<String> color,
                                Optional<String> blink, Optional<Integer> intensity) throws LuaException {
        var module = requireLuaLamp(column, row);
        LampIndication.Color resolvedColor = color.isPresent()
                ? parseLampColor(color.get())
                : table.luaLampStateAt(module.column(), module.row()).color();
        LuaLampState.BlinkMode resolvedBlink = blink.isPresent()
                ? LuaLampState.BlinkMode.parse(blink.get())
                        .orElseThrow(() -> new LuaException("Blink mode must be solid, slow, or fast"))
                : LuaLampState.BlinkMode.SOLID;
        int resolvedIntensity;
        if (intensity.isPresent()) {
            resolvedIntensity = intensity.get();
            if (resolvedIntensity < 0 || resolvedIntensity > 15) {
                throw new LuaException("Lamp intensity must be between 0 and 15");
            }
        } else {
            resolvedIntensity = lit ? 15 : 0;
        }
        if (!lit) resolvedIntensity = 0;
        return table.setLuaLampState(module.column(), module.row(),
                new LuaLampState(lit && resolvedIntensity > 0, resolvedColor, resolvedIntensity, resolvedBlink));
    }

    @LuaFunction(mainThread = true)
    public boolean clearLampState(int column, int row) throws LuaException {
        var module = requireLuaLamp(column, row);
        return table.clearLuaLampState(module.column(), module.row());
    }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getLampState(int column, int row) throws LuaException {
        validateCell(column, row);
        var module = table.grid().at(column - 1, row - 1).filter(ModularTableBlockEntity::isLampModule)
                .orElseThrow(() -> new LuaException("There is no lamp module at that cell"));
        String indication = table.indication(module);
        if (LampIndication.LUA.equals(indication)) {
            var state = table.luaLampStateAt(module.column(), module.row());
            return Map.of("lit", state.lit(),
                    "color", state.color().name().toLowerCase(Locale.ROOT),
                    "blink", state.blink().id(),
                    "intensity", state.intensity(),
                    "indication", indication);
        }
        return Map.of("lit", table.isModuleActive(module),
                "color", table.lampColor(module).name().toLowerCase(Locale.ROOT),
                "blink", LuaLampState.BlinkMode.SOLID.id(),
                "intensity", table.lampRenderIntensity(module),
                "indication", indication);
    }

    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getInputs() {
        return table.grid().modules().stream()
                .filter(module -> PanelInputData.isInputType(module.type()))
                .map(this::describeInput)
                .toList();
    }

    @LuaFunction(mainThread = true)
    public Object getInputState(int column, int row) throws LuaException {
        validateCell(column, row);
        var module = table.grid().at(column - 1, row - 1)
                .filter(found -> PanelInputData.isInputType(found.type()))
                .orElseThrow(() -> new LuaException("There is no input module at that cell"));
        var data = table.inputDataAt(module.column(), module.row()).orElseGet(PanelInputData::new);
        return switch (module.type()) {
            case PanelInputData.SWITCH -> data.switchOn();
            case PanelInputData.BUTTON -> table.isButtonPressed(module);
            case PanelInputData.DIAL -> data.dialValue();
            default -> throw new LuaException("There is no input module at that cell");
        };
    }

    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getOutputs() {
        return table.grid().modules().stream().map(module -> {
            var output = new java.util.HashMap<>(describe(module));
            output.put("active", table.isModuleActive(module));
            output.put("signal", table.testSignal(module.channel()));
            output.put("source", module.outputSource());
            output.put("minimumSeverity", module.minimumSeverity());
            output.put("severity", table.moduleSeverity(module));
            output.put("buzzerVolume", module.buzzerVolume());
            if (ModularTableBlockEntity.isLampModule(module) || module.type().equals("buzzer")) {
                String indication = table.indication(module);
                output.put("indication", indication);
                if (ModularTableBlockEntity.isLampModule(module)) {
                    output.put("color", table.lampColor(module).name().toLowerCase(Locale.ROOT));
                    if (LampIndication.LUA.equals(indication)) {
                        var lua = table.luaLampStateAt(module.column(), module.row());
                        output.put("blink", lua.blink().id());
                        output.put("intensity", lua.intensity());
                    } else {
                        output.put("blink", LuaLampState.BlinkMode.SOLID.id());
                        output.put("intensity", table.lampRenderIntensity(module));
                    }
                }
            }
            return Map.copyOf(output);
        }).toList();
    }

    @LuaFunction(mainThread = true)
    public List<String> getAvailableChannels() {
        return List.of("gpws.any", "gpws.terrain", "gpws.pull_up", "gpws.sink_rate", "gpws.dont_sink",
                "gpws.too_low", "gpws.bank_angle", "gpws.sensor_fail",
                com.radaeli.aeronauticsflybyinstruments.panel.LampIndication.LOW_ALTITUDE_CHANNEL);
    }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getPanelStatus() {
        long installed = table.grid().modules().stream().filter(module ->
                ModularTableBlockEntity.isLampModule(module) || module.type().equals("buzzer")).count();
        long active = table.grid().modules().stream().filter(module ->
                (ModularTableBlockEntity.isLampModule(module) || module.type().equals("buzzer"))
                        && table.isModuleActive(module)).count();
        return Map.of("networkStatus", table.alertNetworkStatus().name().toLowerCase(java.util.Locale.ROOT),
                "status", table.panelStatusId(),
                "gpwsAvailable", table.gpwsAvailable(), "muted", table.muted(),
                "installedModules", installed, "activeModules", active);
    }

    @LuaFunction(mainThread = true)
    public boolean configureAlertModule(int column, int row, String source, String channel,
                                        String minimumSeverity) throws LuaException {
        validateCell(column, row);
        int rank = switch (minimumSeverity == null ? "" : minimumSeverity.toLowerCase(java.util.Locale.ROOT)) {
            case "advisory" -> 1; case "caution" -> 2; case "warning" -> 3;
            default -> throw new LuaException("Severity must be advisory, caution, or warning");
        };
        if (channel == null || channel.isBlank() || channel.length() > 64)
            throw new LuaException("Channel must contain 1 to 64 characters");
        if (!(source.equals("gpws") || source.equals("test"))) throw new LuaException("Source must be gpws or test");
        return table.configureAlertModule(column - 1, row - 1, source, channel, rank);
    }

    /**
     * What a lamp or buzzer indicates (plan §5.3): warning, caution, inop, function:&lt;id&gt;, system_warning,
     * system_caution, system:&lt;id&gt;, probe:&lt;label&gt;, all_warning, all_caution, alt_alert or low_altitude.
     */
    @LuaFunction(mainThread = true)
    public boolean setIndication(int column, int row, String indication) throws LuaException {
        validateCell(column, row);
        return table.setIndication(column - 1, row - 1, indication);
    }

    @LuaFunction(mainThread = true)
    public List<String> getIndications(String moduleType) {
        String type = moduleType == null ? "lamp" : moduleType;
        return com.radaeli.aeronauticsflybyinstruments.panel.LampIndication.choices(type.equals("buzzer") ? "buzzer" : "lamp",
                        table.probeLabels()).stream().filter(com.radaeli.aeronauticsflybyinstruments.panel.LampIndication::available).toList();
    }

    @LuaFunction(mainThread = true)
    public boolean setBuzzerVolume(int column, int row, int volume) throws LuaException {
        validateCell(column, row);
        if (volume < 0 || volume > 100) throw new LuaException("Buzzer volume must be between 0 and 100");
        return table.setBuzzerVolume(column - 1, row - 1, volume);
    }

    /**
     * Settings of the first Aural Warning Module of this panel (tables by position, then each grid): volume, range,
     * altitude marks, minimums (the height in use and where it comes from) and the spoken groups. Nil without one.
     */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getCalloutConfig() {
        for (var placed : TablePanel.of(table).modules()) {
            if (!placed.module().type().equals(ModularTableBlockEntity.AURAL_WARNING)) continue;
            var owner = placed.owner();
            var data = owner.auralWarningAt(placed.module().column(), placed.module().row()).orElse(null);
            if (data == null) continue;
            return describeCallouts(data, owner.effectiveMinimums(data), placed.column() + 1, placed.row() + 1);
        }
        return null;
    }

    static Map<String, Object> describeCallouts(com.radaeli.aeronauticsflybyinstruments.panel.AuralWarningData data,
                                                int effectiveMinimums, int column, int row) {
        Map<String, Object> result = new HashMap<>();
        result.put("column", column);
        result.put("row", row);
        result.put("volume", data.volume());
        result.put("range", data.range());
        result.put("marks", data.marks().stream().sorted(java.util.Comparator.reverseOrder()).toList());
        result.put("minimums", effectiveMinimums);
        result.put("minimumsSet", data.minimums());
        result.put("minimumsSource", data.minimumsFromDial() ? "dial" : "set");
        result.put("gpws", data.gpws());
        result.put("bankAngle", data.bankAngle());
        result.put("systems", data.systemsChime() ? "chime" : "off");
        return Map.copyOf(result);
    }

    /**
     * Sets the minimums (blocks above ground, 0 turns them off) of every Aural Warning Module on this panel; they stop
     * following a Minimums dial. Returns how many modules took it.
     */
    @LuaFunction(mainThread = true)
    public int setMinimums(int blocks) throws LuaException {
        if (blocks < 0 || blocks > com.radaeli.aeronauticsflybyinstruments.panel.AuralWarningData.MAX_MINIMUMS) {
            throw new LuaException("Minimums must be between 0 and "
                    + com.radaeli.aeronauticsflybyinstruments.panel.AuralWarningData.MAX_MINIMUMS + " blocks");
        }
        int count = 0;
        for (var placed : TablePanel.of(table).modules()) {
            if (!placed.module().type().equals(ModularTableBlockEntity.AURAL_WARNING)) continue;
            if (placed.owner().changeAuralWarning(placed.module().column(), placed.module().row(), data -> {
                boolean changed = data.minimums() != blocks || data.minimumsFromDial();
                data.setMinimums(blocks);
                data.setMinimumsFromDial(false);
                return changed;
            })) count++;
        }
        return count;
    }

    @LuaFunction(mainThread = true)
    public int applyBasicSetup() { return TablePanel.of(table).applyBasicSetup(); }

    @LuaFunction(mainThread = true)
    public boolean testPanel() { TablePanel.of(table).testPanel(); return true; }

    @LuaFunction(mainThread = true)
    public boolean setMuted(boolean muted) {
        // Silencing is the master-warning press: it acknowledges the systems alerts of the CAS as well.
        if (muted && table.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            com.radaeli.aeronauticsflybyinstruments.panel.PanelInputActions.acknowledge(serverLevel,
                    TablePanel.of(table));
        } else {
            TablePanel.of(table).setMuted(muted);
        }
        return true;
    }

    // --- EICAS screens. x, y: any cell of the screen, counted like the other cells but from this table's corner, so
    // a screen that reaches over joined tables has cells outside 1..3. Pages and slots count from 1.

    private com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel.Screen requireEicasScreen(int x, int y)
            throws LuaException {
        var panel = TablePanel.of(table);
        return com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel
                .screenAt(panel, x - 1 + panel.originColumn(table), y - 1 + panel.originRow(table))
                .orElseThrow(() -> new LuaException("There is no EICAS screen at that cell"));
    }

    private static com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData eicasData(
            com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel.Screen screen) {
        var data = screen.owner().eicasData(screen.cell());
        return data == null ? com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.EMPTY : data;
    }

    /**
     * Every EICAS screen of the panel: {@code column}, {@code row} (top-left cell), {@code width}, {@code height} in
     * cells, {@code page} (the one showing), {@code pages} (how many) and {@code autoPage}.
     */
    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getEicasScreens() {
        var panel = TablePanel.of(table);
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (var screen : com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel.of(panel)) {
            var data = eicasData(screen);
            Map<String, Object> entry = new java.util.LinkedHashMap<>();
            entry.put("column", screen.column() - panel.originColumn(table) + 1);
            entry.put("row", screen.row() - panel.originRow(table) + 1);
            entry.put("width", screen.width());
            entry.put("height", screen.height());
            entry.put("page", data.activePage() + 1);
            entry.put("pages", data.pages().size());
            entry.put("autoPage", data.autoPage());
            result.add(entry);
        }
        return result;
    }

    /** The layout of the screen at this cell: {@code activePage}, {@code autoPage}, {@code mode} and {@code pages}. */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getEicasLayout(int x, int y) throws LuaException {
        return com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLua.layout(eicasData(requireEicasScreen(x, y)));
    }

    /** Replaces the layout of the screen at this cell: {@code true}, or {@code false} and the reason. */
    @LuaFunction(mainThread = true)
    public dan200.computercraft.api.lua.MethodResult setEicasLayout(int x, int y, Map<?, ?> layout)
            throws LuaException {
        var screen = requireEicasScreen(x, y);
        var parsed = com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLua.parse(layout, eicasData(screen));
        if (!parsed.ok()) return dan200.computercraft.api.lua.MethodResult.of(false, parsed.error());
        var verdict = parsed.data().validate(com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel.limits());
        if (!verdict.ok()) return dan200.computercraft.api.lua.MethodResult.of(false, verdict.reason());
        screen.owner().applyEicasEdit(screen.master().column(), screen.master().row(), parsed.data());
        return dan200.computercraft.api.lua.MethodResult.of(true);
    }

    /** Shows page {@code page} (from 1) of the screen at this cell. Returns whether the page changed. */
    @LuaFunction(mainThread = true)
    public boolean setEicasPage(int x, int y, int page) throws LuaException {
        var screen = requireEicasScreen(x, y);
        var data = eicasData(screen);
        if (page < 1 || page > data.pages().size()) {
            throw new LuaException("Page must be between 1 and " + data.pages().size());
        }
        if (data.activePage() == page - 1) return false;
        return screen.owner().setEicasPage(screen.master().column(), screen.master().row(), page - 1,
                com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasPageCause.LUA);
    }

    /**
     * What the visible widgets of the active page read: a list of {@code {index, type, readings}}, {@code index}
     * counting the widgets of the page from 1 and {@code readings} one table per source ({@code status},
     * {@code kind}, {@code label}, {@code ratio}, {@code value}, {@code capacity}, {@code unit}, {@code severity}).
     */
    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getEicasReadings(int x, int y) throws LuaException {
        var screen = requireEicasScreen(x, y);
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        if (!(table.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel)) return result;
        var data = eicasData(screen);
        var slots = screen.slots();
        var sample = com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling.build(data, slots.width(),
                slots.height(), screen.owner().systemSources(serverLevel, serverLevel.getGameTime()),
                com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling.Cas.NO_COMPUTER);
        for (int index = 0; index < sample.readings().size(); index++) {
            var readings = sample.readings().get(index);
            if (readings.isEmpty()) continue;
            Map<String, Object> entry = new java.util.LinkedHashMap<>();
            entry.put("index", index + 1);
            entry.put("type", data.page().widgets().get(index).type());
            entry.put("readings", readings.stream()
                    .map(com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLua::reading).toList());
            result.add(entry);
        }
        return result;
    }

    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getFmsWaypoints(int column, int row) throws LuaException {
        validateCell(column, row);
        FmsModuleData data = table.fmsAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no FMS module at that cell")).data();
        return data.waypoints().stream().map(waypoint -> describeWaypoint(waypoint,
                data.selectedWaypointId().filter(waypoint.id()::equals).isPresent())).toList();
    }

    @LuaFunction(mainThread = true)
    public Map<String, Object> getFmsSignals(int column, int row) throws LuaException {
        validateCell(column, row);
        var snapshot = table.fmsSignals(column - 1, row - 1);
        if (snapshot == null) throw new LuaException("There is no FMS module at that cell");
        return describeSignals(snapshot);
    }

    @LuaFunction(mainThread = true)
    public List<Map<String, Object>> getNetworkSignals() {
        if (!(table.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return List.of();
        // A cable on any joined table (or on the Table Holder under one) feeds the whole panel, so read it from
        // wherever the panel is connected; offsets stay relative to this table.
        var source = ModularTableBlockEntity.connectedSource(level, TablePanel.of(table)).position();
        return AvionicsNetworkManager.connectedSignals(level, source).stream()
                .map(signal -> {
                    var result = new java.util.HashMap<>(describeReading(signal.channel().reading()));
                    var device = relativeTo(signal.device(), source, table.getBlockPos());
                    result.put("type", device.type());
                    result.put("x", device.x());
                    result.put("y", device.y());
                    result.put("z", device.z());
                    result.put("channel", signal.channel().name());
                    result.putAll(signal.channel().metadata());
                    return Map.copyOf(result);
                }).toList();
    }

    /** A device found from {@code source} (offsets relative to it) as seen from the table at {@code table}. */
    public static com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice relativeTo(
            com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice device, net.minecraft.core.BlockPos source,
            net.minecraft.core.BlockPos table) {
        var shift = source.subtract(table);
        return new com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice(device.type(),
                device.x() + shift.getX(), device.y() + shift.getY(), device.z() + shift.getZ());
    }

    @LuaFunction(mainThread = true)
    public boolean createWaypoint(int column, int row, String name, double x, double y, double z) throws LuaException {
        validateFmsCoordinates(column, row, x, y, z);
        return table.addFmsWaypoint(column - 1, row - 1, name, x, y, z);
    }

    @LuaFunction(mainThread = true)
    public boolean updateWaypoint(int column, int row, String waypointId, String name,
                                 double x, double y, double z) throws LuaException {
        validateFmsCoordinates(column, row, x, y, z);
        return table.updateFmsWaypoint(column - 1, row - 1, parseId(waypointId), name, x, y, z);
    }

    @LuaFunction(mainThread = true)
    public boolean deleteWaypoint(int column, int row, String waypointId) throws LuaException {
        validateCell(column, row);
        return table.deleteFmsWaypoint(column - 1, row - 1, parseId(waypointId));
    }

    @LuaFunction(mainThread = true)
    public boolean selectWaypoint(int column, int row, String waypointId) throws LuaException {
        validateCell(column, row);
        return table.selectFmsWaypoint(column - 1, row - 1, parseId(waypointId));
    }

    @LuaFunction(mainThread = true)
    public boolean clearWaypointSelection(int column, int row) throws LuaException {
        validateCell(column, row);
        return table.selectFmsWaypoint(column - 1, row - 1, null);
    }

    private static void validateCell(int column, int row) throws LuaException {
        if (column < 1 || column > PanelGrid.SIZE || row < 1 || row > PanelGrid.SIZE) {
            throw new LuaException("Column and row must be between 1 and 3");
        }
    }

    /** Display palette of the Attitude Indicator covering this cell: {@code auto}, {@code day} or {@code night}. */
    @LuaFunction(mainThread = true)
    public String getAttitudeDisplayMode(int column, int row) throws LuaException {
        validateCell(column, row);
        return table.attitudeIndicatorAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no attitude indicator at that cell"))
                .displayMode().id();
    }

    /**
     * Holds the display of the Attitude Indicator covering this cell on {@code day} or {@code night}, or gives it
     * back to the sky with {@code auto}. Returns whether the setting changed.
     */
    @LuaFunction(mainThread = true)
    public boolean setAttitudeDisplayMode(int column, int row, String mode) throws LuaException {
        validateCell(column, row);
        var resolved = com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData.DisplayMode
                .byId(mode == null ? "" : mode.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new LuaException("Display mode must be auto, day, or night"));
        var current = table.attitudeIndicatorAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no attitude indicator at that cell"));
        if (current.displayMode() == resolved) return false;
        return table.setAttitudeDisplayMode(column - 1, row - 1, resolved);
    }

    /**
     * The Navigation Display covering this cell: its settings ({@code mode} rose or arc, {@code range} in blocks,
     * {@code orientation}, {@code cdiScale}, {@code display}) and what it reads now ({@code status}, {@code heading},
     * and with a selected FMS waypoint its {@code waypoint} name, {@code distance}, {@code eta} in seconds,
     * {@code crossTrack} in blocks, positive when right of the {@code course}, and {@code groundSpeed}). Readings
     * that are unknown are left out of the table. The terrain map: {@code terrain} (on or off),
     * {@code terrainSource} ({@code none}, {@code basic} or {@code advanced}) and {@code terrainAlert} ({@code none},
     * {@code caution} or {@code warning}).
     */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getNavDisplay(int column, int row) throws LuaException {
        validateCell(column, row);
        var data = table.navDisplayAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no navigation display at that cell"));
        return describeNavDisplay(data, table.navSample(column - 1, row - 1));
    }

    static Map<String, Object> describeNavDisplay(com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData data,
                                                  com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.Sample sample) {
        Map<String, Object> result = new HashMap<>();
        result.put("mode", data.mode().id());
        result.put("range", data.range());
        result.put("orientation", data.orientation().id());
        result.put("cdiScale", data.cdiScale());
        result.put("display", data.displayMode().id());
        result.put("terrain", data.terrain());
        result.put("terrainSource", sample.terrainSource().name().toLowerCase(Locale.ROOT));
        result.put("terrainAlert", sample.terrainAlert().name().toLowerCase(Locale.ROOT));
        result.put("status", sample.status().id());
        result.put("fms", sample.fms().id());
        if (sample.status() == com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.Status.OK) {
            result.put("heading", sample.heading());
        }
        var active = sample.active();
        if (active != null) {
            result.put("waypoint", active.name());
            result.put("distance", active.distance());
            result.put("bearing", active.bearing());
        }
        putFinite(result, "eta", sample.eta());
        putFinite(result, "crossTrack", sample.crossTrack());
        putFinite(result, "course", sample.course());
        putFinite(result, "groundSpeed", sample.groundSpeed());
        return Map.copyOf(result);
    }

    private static void putFinite(Map<String, Object> result, String key, double value) {
        if (Double.isFinite(value)) result.put(key, value);
    }

    /** Sets the page of the Navigation Display covering this cell: {@code rose} or {@code arc}. Returns whether it changed. */
    @LuaFunction(mainThread = true)
    public boolean setNavMode(int column, int row, String mode) throws LuaException {
        validateCell(column, row);
        var resolved = com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData.Mode
                .byId(mode == null ? "" : mode.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new LuaException("Navigation mode must be rose or arc"));
        var current = table.navDisplayAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no navigation display at that cell"));
        if (current.mode() == resolved) return false;
        return table.setNavMode(column - 1, row - 1, resolved);
    }

    /** Sets the map range of the Navigation Display covering this cell: 125, 250, 500, 1000 or 2000 blocks. Returns whether it changed. */
    @LuaFunction(mainThread = true)
    public boolean setNavRange(int column, int row, int blocks) throws LuaException {
        validateCell(column, row);
        if (!com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData.RANGES.contains(blocks)) {
            throw new LuaException("Navigation range must be 125, 250, 500, 1000, or 2000 blocks");
        }
        var current = table.navDisplayAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no navigation display at that cell"));
        if (current.range() == blocks) return false;
        return table.setNavRange(column - 1, row - 1, blocks);
    }

    /**
     * Turns the terrain map (TAWS) of the Navigation Display covering this cell on or off. It draws only with a
     * Terrain Scanner on the aircraft's network. Returns whether it changed.
     */
    @LuaFunction(mainThread = true)
    public boolean setNavTerrain(int column, int row, boolean terrain) throws LuaException {
        validateCell(column, row);
        var current = table.navDisplayAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no navigation display at that cell"));
        if (current.terrain() == terrain) return false;
        return table.setNavTerrain(column - 1, row - 1, terrain);
    }

    /**
     * Where the altitude tape of the Attitude Indicator covering this cell reads from: {@code radio} (the Radar
     * Altimeter), {@code baro} (the Reference Unit's altitude) or {@code auto}.
     */
    @LuaFunction(mainThread = true)
    public String getAttitudeAltitudeSource(int column, int row) throws LuaException {
        validateCell(column, row);
        return table.attitudeIndicatorAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no attitude indicator at that cell"))
                .altitudeSource().id();
    }

    /** Chooses where the tape reads from: {@code radio}, {@code baro} or {@code auto}. Returns whether it changed. */
    @LuaFunction(mainThread = true)
    public boolean setAttitudeAltitudeSource(int column, int row, String source) throws LuaException {
        validateCell(column, row);
        var resolved = com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData.AltitudeSource
                .byId(source == null ? "" : source.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new LuaException("Altitude source must be radio, baro, or auto"));
        var current = table.attitudeIndicatorAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no attitude indicator at that cell"));
        if (current.altitudeSource() == resolved) return false;
        return table.setAttitudeAltitudeSource(column - 1, row - 1, resolved);
    }

    /**
     * The Altimeter Module covering this cell: its settings ({@code reference} sea, field, raw or agl, {@code fieldElevation},
     * {@code selectedAltitude}, {@code alertEnabled}, {@code display}) and what it reads now ({@code status},
     * {@code alert} off, approaching or deviation, and with an Attitude Reference Unit the {@code altitude} in its
     * reference, the world {@code raw} height and the {@code verticalSpeed}). Unknown readings are left out.
     */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getAltimeter(int column, int row) throws LuaException {
        return describeAltitudeModule(column, row, com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind.ALTIMETER);
    }

    /**
     * The Vertical Speed Indicator covering this cell: {@code unit} (bps or bpm), {@code display}, {@code status} and
     * with an Attitude Reference Unit the {@code verticalSpeed} in blocks per second and {@code verticalSpeedShown} in
     * its unit.
     */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getVsi(int column, int row) throws LuaException {
        return describeAltitudeModule(column, row, com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind.VSI);
    }

    private Map<String, Object> describeAltitudeModule(int column, int row,
            com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind kind) throws LuaException {
        var data = requireAltitudeModule(column, row, kind);
        return describeAltitudeModule(data, table.altitudeSample(column - 1, row - 1));
    }

    static Map<String, Object> describeAltitudeModule(
            com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData data,
            com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleFeed.Sample sample) {
        Map<String, Object> result = new HashMap<>();
        result.put("display", data.displayMode().id());
        result.put("status", sample.status().id());
        if (data.kind() == com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind.ALTIMETER) {
            result.put("reference", data.reference().id());
            result.put("fieldElevation", data.fieldElevation());
            result.put("selectedAltitude", data.selectedAltitude());
            result.put("alertEnabled", data.alertEnabled());
            result.put("alert", sample.alert().id());
            putFinite(result, "altitude", sample.altitude());
            putFinite(result, "raw", sample.rawAltitude());
        } else {
            result.put("unit", data.unit().id());
            if (Double.isFinite(sample.verticalSpeed())) {
                result.put("verticalSpeedShown", data.unit().convert(sample.verticalSpeed()));
            }
        }
        putFinite(result, "verticalSpeed", sample.verticalSpeed());
        return Map.copyOf(result);
    }

    private com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData requireAltitudeModule(int column, int row,
            com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind kind) throws LuaException {
        validateCell(column, row);
        return table.altitudeModuleAt(column - 1, row - 1).filter(found -> found.kind() == kind)
                .orElseThrow(() -> new LuaException("There is no "
                        + (kind == com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind.ALTIMETER
                        ? "altimeter" : "vertical speed indicator") + " at that cell"));
    }

    /** Sets the altitude bug of the Altimeter Module covering this cell, in its reference. Returns whether it changed. */
    @LuaFunction(mainThread = true)
    public boolean setSelectedAltitude(int column, int row, int altitude) throws LuaException {
        var data = requireAltitudeModule(column, row,
                com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind.ALTIMETER);
        if (!com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.validAltitude(altitude)) {
            throw new LuaException("Selected altitude must be within +/-"
                    + com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.LIMIT + " blocks");
        }
        if (data.selectedAltitude() == altitude) return false;
        return table.setAltitudeSelected(column - 1, row - 1, altitude);
    }

    /**
     * Sets the zero of the Altimeter Module covering this cell: {@code sea}, {@code field}, {@code raw} or
     * {@code agl} (height above the ground from a Radar Altimeter). For
     * {@code field} the optional {@code fieldY} is the Y of the field (the elevation is kept without it). Returns
     * whether anything changed.
     */
    @LuaFunction(mainThread = true)
    public boolean setAltitudeReference(int column, int row, String reference, Optional<Integer> fieldY)
            throws LuaException {
        var data = requireAltitudeModule(column, row,
                com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind.ALTIMETER);
        var resolved = com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Reference
                .byId(reference == null ? "" : reference.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new LuaException("Altitude reference must be sea, field, raw, or agl"));
        if (fieldY.isPresent() && !com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData
                .validAltitude(fieldY.get())) {
            throw new LuaException("Field elevation must be within +/-"
                    + com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.LIMIT + " blocks");
        }
        boolean changed = false;
        if (fieldY.isPresent() && data.fieldElevation() != fieldY.get()) {
            changed = table.setAltitudeFieldElevation(column - 1, row - 1, fieldY.get());
        }
        if (data.reference() != resolved) changed = table.setAltitudeReference(column - 1, row - 1, resolved) || changed;
        return changed;
    }

    /** Switches the altitude alert of the Altimeter Module covering this cell on or off. Returns whether it changed. */
    @LuaFunction(mainThread = true)
    public boolean setAltitudeAlert(int column, int row, boolean enabled) throws LuaException {
        var data = requireAltitudeModule(column, row,
                com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind.ALTIMETER);
        if (data.alertEnabled() == enabled) return false;
        return table.setAltitudeAlert(column - 1, row - 1, enabled);
    }

    /** Sets the unit of the Vertical Speed Indicator covering this cell: {@code bps} or {@code bpm}. Returns whether it changed. */
    @LuaFunction(mainThread = true)
    public boolean setVsiUnit(int column, int row, String unit) throws LuaException {
        var data = requireAltitudeModule(column, row,
                com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind.VSI);
        var resolved = com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Unit
                .byId(unit == null ? "" : unit.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new LuaException("Vertical speed unit must be bps or bpm"));
        if (data.unit() == resolved) return false;
        return table.setAltitudeUnit(column - 1, row - 1, resolved);
    }

    /**
     * The Turn Coordinator covering this cell: {@code standardRate} (degrees per second), {@code display},
     * {@code status} (ok, degraded or no_data) and what it reads now: {@code turnRate} (degrees per second, positive
     * right; absent while degraded or without data), {@code slip} (degrees, positive when the force points right),
     * {@code wingAngle} (degrees, positive right wing down) and {@code ball} (-1 left stop to 1 right stop).
     * Unknown readings are left out.
     */
    @LuaFunction(mainThread = true)
    public Map<String, Object> getTurnCoordinator(int column, int row) throws LuaException {
        var data = requireTurnCoordinator(column, row);
        return describeTurnCoordinator(data, table.turnCoordinatorSample(column - 1, row - 1));
    }

    static Map<String, Object> describeTurnCoordinator(
            com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorData data,
            com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorFeed.Sample sample) {
        Map<String, Object> result = new HashMap<>();
        result.put("standardRate", data.standardRate());
        result.put("display", data.displayMode().id());
        result.put("status", sample.status().id());
        putFinite(result, "turnRate", sample.turnRate());
        putFinite(result, "slip", sample.slip());
        putFinite(result, "wingAngle", com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath
                .wingAngle(sample.turnRate(), data.standardRate()));
        putFinite(result, "ball", com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath
                .ballOffset(sample.slip()));
        return Map.copyOf(result);
    }

    private com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorData requireTurnCoordinator(int column, int row)
            throws LuaException {
        validateCell(column, row);
        return table.turnCoordinatorAt(column - 1, row - 1)
                .orElseThrow(() -> new LuaException("There is no turn coordinator at that cell"));
    }

    /**
     * Sets the standard rate of the Turn Coordinator covering this cell, in degrees per second: 1.5 to 6, snapped to
     * steps of 0.5 (3 is the default: a 360 in two minutes). Returns whether it changed.
     */
    @LuaFunction(mainThread = true)
    public boolean setStandardRate(int column, int row, double rate) throws LuaException {
        var data = requireTurnCoordinator(column, row);
        if (!com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorData.validStandardRate(rate)) {
            throw new LuaException("Standard rate must be between "
                    + com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath.MIN_STANDARD_RATE + " and "
                    + com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath.MAX_STANDARD_RATE
                    + " degrees per second");
        }
        double snapped = com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath.clampStandardRate(rate);
        if (data.standardRate() == snapped) return false;
        return table.setTurnStandardRate(column - 1, row - 1, snapped);
    }

    private PanelGrid.Module requireLuaLamp(int column, int row) throws LuaException {
        validateCell(column, row);
        var module = table.grid().at(column - 1, row - 1).filter(ModularTableBlockEntity::isLampModule)
                .orElseThrow(() -> new LuaException("There is no lamp module at that cell"));
        if (!LampIndication.SOURCE_LUA.equals(module.outputSource())) {
            throw new LuaException("Lamp module at (" + column + ", " + row + ") is not in lua mode");
        }
        return module;
    }

    private static LampIndication.Color parseLampColor(String value) throws LuaException {
        if (value == null) throw new LuaException("Lamp color must be amber or red");
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "amber" -> LampIndication.Color.AMBER;
            case "red" -> LampIndication.Color.RED;
            default -> throw new LuaException("Lamp color must be amber or red");
        };
    }

    private Map<String, Object> describeInput(PanelGrid.Module module) {
        var data = table.inputDataAt(module.column(), module.row()).orElseGet(PanelInputData::new);
        Map<String, Object> result = new HashMap<>();
        result.put("type", module.type());
        result.put("column", module.column() + 1);
        result.put("row", module.row() + 1);
        switch (module.type()) {
            case PanelInputData.SWITCH -> {
                result.put("mode", data.switchAction().name().toLowerCase(Locale.ROOT));
                result.put("state", data.switchOn());
            }
            case PanelInputData.BUTTON -> {
                result.put("mode", data.buttonAction().name().toLowerCase(Locale.ROOT));
                result.put("state", table.isButtonPressed(module));
            }
            case PanelInputData.DIAL -> {
                result.put("mode", data.dialAction().name().toLowerCase(Locale.ROOT));
                result.put("value", data.dialValue());
                result.put("maxSteps", data.effectiveDialSteps());
            }
            default -> { }
        }
        return Map.copyOf(result);
    }

    private void validateFmsCoordinates(int column, int row, double x, double y, double z) throws LuaException {
        validateCell(column, row);
        if (table.fmsAt(column - 1, row - 1).isEmpty()) throw new LuaException("There is no FMS module at that cell");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || Math.abs(x) > FmsWaypoint.MAX_COORDINATE || Math.abs(y) > FmsWaypoint.MAX_COORDINATE
                || Math.abs(z) > FmsWaypoint.MAX_COORDINATE) throw new LuaException("Coordinates are outside the supported range");
    }

    private static java.util.UUID parseId(String id) throws LuaException {
        try {
            if (id == null || id.isBlank()) throw new IllegalArgumentException();
            return java.util.UUID.fromString(id);
        }
        catch (IllegalArgumentException invalid) { throw new LuaException("Invalid waypoint id"); }
    }

    public static Map<String, Object> describeWaypoint(FmsWaypoint waypoint, boolean selected) {
        return Map.of("id", waypoint.id().toString(), "name", waypoint.name(), "dimension", waypoint.dimension(),
                "x", waypoint.x(), "y", waypoint.y(), "z", waypoint.z(), "selected", selected);
    }

    public static Map<String, Object> describeSignals(FmsSignalSnapshot snapshot) {
        return Map.of(FmsSignalSnapshot.WAYPOINT_SELECTED, describeReading(snapshot.waypointSelected()),
                FmsSignalSnapshot.DISTANCE_TO_WAYPOINT, describeReading(snapshot.distanceToWaypoint()));
    }

    private static Map<String, Object> describeReading(com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading<?> reading) {
        var result = new java.util.HashMap<String, Object>();
        result.put("status", reading.status().name().toLowerCase(java.util.Locale.ROOT));
        result.put("unit", reading.unit());
        result.put("gameTime", reading.gameTime());
        reading.value().ifPresent(value -> result.put("value", value));
        return Map.copyOf(result);
    }

    public static Map<String, Object> describe(PanelGrid.Module module) {
        return Map.ofEntries(Map.entry("occupied", true), Map.entry("type", module.type()),
                Map.entry("column", module.column() + 1), Map.entry("row", module.row() + 1),
                Map.entry("width", module.width()), Map.entry("height", module.height()),
                Map.entry("channel", module.channel()), Map.entry("threshold", module.threshold()),
                Map.entry("source", module.outputSource()), Map.entry("alertChannel", module.alertChannel()),
                Map.entry("minimumSeverity", module.minimumSeverity()), Map.entry("buzzerVolume", module.buzzerVolume()),
                Map.entry("variant", module.variant()));
    }

    public void moduleChanged(String action, PanelGrid.Module module) {
        for (var computer : computers) {
            computer.queueEvent("modular_table_changed", computer.getAttachmentName(), action, describe(module));
        }
    }

    public void testSignalChanged(String channel, double value) {
        for (var computer : computers) {
            computer.queueEvent("modular_table_signal_changed", computer.getAttachmentName(), channel, value);
        }
    }

    public void alertOutputsChanged() {
        for (var computer : computers)
            computer.queueEvent("modular_table_alert_outputs_changed", computer.getAttachmentName(),
                    getPanelStatus(), getOutputs());
    }

    public void panelStateChanged(String state, boolean value) {
        for (var computer : computers)
            computer.queueEvent("modular_table_panel_state_changed", computer.getAttachmentName(), state, value);
    }

    public void fmsWaypointChanged(String action, PanelGrid.Module module, FmsWaypoint waypoint, boolean selected) {
        Map<String, Object> waypointData = waypoint == null ? Map.of() : describeWaypoint(waypoint, selected);
        for (var computer : computers) {
            computer.queueEvent("modular_table_fms_waypoint_changed", computer.getAttachmentName(), action,
                    module.column() + 1, module.row() + 1, waypointData);
        }
    }

    public void fmsSignalChanged(ModularTableBlockEntity.FmsModuleAt module, FmsSignalSnapshot previous,
                                 FmsSignalSnapshot snapshot) {
        for (String channel : List.of(FmsSignalSnapshot.WAYPOINT_SELECTED, FmsSignalSnapshot.DISTANCE_TO_WAYPOINT)) {
            var reading = channel.equals(FmsSignalSnapshot.WAYPOINT_SELECTED)
                    ? snapshot.waypointSelected() : snapshot.distanceToWaypoint();
            var oldReading = previous == null ? null : channel.equals(FmsSignalSnapshot.WAYPOINT_SELECTED)
                    ? previous.waypointSelected() : previous.distanceToWaypoint();
            if (oldReading != null && oldReading.status() == reading.status()
                    && oldReading.value().equals(reading.value()) && oldReading.unit().equals(reading.unit())) continue;
            var state = describeReading(reading);
            for (var computer : computers) {
                computer.queueEvent("modular_table_fms_signal_changed", computer.getAttachmentName(),
                        module.column() + 1, module.row() + 1, channel, state);
            }
        }
    }

    @Override
    public void switchToggled(int column, int row, boolean state) {
        for (var computer : computers) {
            computer.queueEvent(SWITCH_EVENT, computer.getAttachmentName(), column, row, state);
        }
    }

    @Override
    public void buttonPressed(int column, int row) {
        for (var computer : computers) {
            computer.queueEvent(BUTTON_EVENT, computer.getAttachmentName(), column, row);
        }
    }

    @Override
    public void dialChanged(int column, int row, int value, int maxSteps) {
        for (var computer : computers) {
            computer.queueEvent(DIAL_EVENT, computer.getAttachmentName(), column, row, value, maxSteps);
        }
    }

    @Override
    public void eicasPageChanged(int column, int row, int page, String cause) {
        for (var computer : computers) {
            computer.queueEvent(EICAS_PAGE_EVENT, computer.getAttachmentName(), column, row, page, cause);
        }
    }
}
