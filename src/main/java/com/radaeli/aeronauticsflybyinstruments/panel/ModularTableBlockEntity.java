package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralBinding;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsEndpoint;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsLocation;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleIndex;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsMountedPose;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsSignalLogic;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsSignalSnapshot;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsDataChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsSignalProvider;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.item.FmsModuleItem;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatModelData;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatPart;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.sound.PanelAudio;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSources;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasAutoPage;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasPageCause;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;

public final class ModularTableBlockEntity extends BlockEntity implements AvionicsEndpoint, AvionicsSignalProvider {
    private PanelGrid grid = new PanelGrid();
    private final UUID interactionToken = UUID.randomUUID();
    private final Map<Integer, UUID> installationTokens = new HashMap<>();

    public UUID interactionToken() { return interactionToken; }
    public UUID moduleToken(int column, int row) {
        return grid.at(column, row).map(m -> installationTokens.computeIfAbsent(
                cellKey(m.column(), m.row()), ignored -> UUID.randomUUID())).orElse(null);
    }
    /** The id each module keeps on the avionics network, by origin cell; given on first use. An FMS has its own. */
    private final Map<Integer, UUID> deviceIds = new HashMap<>();
    private final ModuleCommands moduleCommands = new ModuleCommands();

    /** The id flows know a module by, kept through reloads and schematics. Server thread only. */
    public UUID deviceId(PanelGrid.Module module) {
        int key = cellKey(module.column(), module.row());
        if (module.type().equals("fms")) {
            return fmsModules.computeIfAbsent(key, ignored -> new FmsModuleData()).id();
        }
        return deviceIds.computeIfAbsent(key, ignored -> {
            setChanged();
            return UUID.randomUUID();
        });
    }

    public java.util.Optional<PanelGrid.Module> moduleByDeviceId(UUID id) {
        return grid.modules().stream().filter(module -> deviceId(module).equals(id)).findFirst();
    }

    public ModuleCommands moduleCommands() { return moduleCommands; }

    /** What a flow or an autopilot tells this lamp or buzzer, or null while it follows its own indication. */
    @org.jetbrains.annotations.Nullable
    public Object commanded(PanelGrid.Module module, String id) {
        return moduleCommands.value(cellKey(module.column(), module.row()), id);
    }

    /** A command to one of this table's modules; false when someone else has it. */
    public boolean commandModule(PanelGrid.Module module, String id, Object value,
                                 com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner who) {
        boolean taken = moduleCommands.send(cellKey(module.column(), module.row()), id, value, who, level.getGameTime());
        showCommands();
        return taken;
    }

    public void releaseModule(PanelGrid.Module module, String id,
                              com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner who) {
        moduleCommands.release(cellKey(module.column(), module.row()), id, who, level.getGameTime());
        showCommands();
    }

    @org.jetbrains.annotations.Nullable
    public com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner moduleOwner(PanelGrid.Module module, String id) {
        return moduleCommands.owner(cellKey(module.column(), module.row()), id);
    }

    private void showCommands() {
        if (!moduleCommands.takeChanged()) return;
        syncClient();
        peripheral.events().alertOutputsChanged();
    }

    /** What a module is being told to do, lit or sounding; null while nobody commands it. */
    @org.jetbrains.annotations.Nullable
    private Boolean commandedOn(PanelGrid.Module module) {
        return (Boolean) commanded(module, isLampModule(module) ? ModuleCommands.LIT : ModuleCommands.SOUND);
    }

    private LuaLampState.BlinkMode commandedBlink(PanelGrid.Module module) {
        return LuaLampState.BlinkMode.parse((String) commanded(module, ModuleCommands.BLINK)).orElse(LuaLampState.BlinkMode.SOLID);
    }

    private final Map<String, Double> testSignals = new HashMap<>();
    private final Map<Integer, Integer> lampTestIntensities = new HashMap<>();
    private final Map<Integer, LampLinkData> lampLinkData = new HashMap<>();
    private final Map<Integer, Integer> lampLinkPowers = new HashMap<>();
    private final Map<Integer, LuaLampState> luaLampStates = new HashMap<>();
    private final Map<Integer, PanelInputData> inputModules = new HashMap<>();
    private final Map<Integer, Long> buttonPressedUntil = new HashMap<>();
    private final PanelLinkBridge linkBridge = new PanelLinkBridge(this, this::onLampLinkStrength);
    private final Map<Integer, FmsModuleData> fmsModules = new HashMap<>();
    /** Settings of each Attitude Indicator, by origin cell; created on first use. */
    private final Map<Integer, AttitudeIndicatorData> attitudeModules = new HashMap<>();
    /** Settings of each Navigation Display, by origin cell; created on first use. */
    private final Map<Integer, NavDisplayData> navModules = new HashMap<>();
    /** What each Navigation Display's clients were last told, and when (game time). Server only, not saved. */
    private final Map<Integer, SentNav> navSent = new HashMap<>();
    /** Settings of each Aural Warning Module, by origin cell; created on first use. */
    private final Map<Integer, AuralWarningData> auralModules = new HashMap<>();
    /** Settings of each Altimeter Module and Vertical Speed Indicator, by origin cell; created on first use. */
    private final Map<Integer, AltitudeModuleData> altitudeModules = new HashMap<>();
    /** What each of them's clients were last told, and when (game time). Server only, not saved. */
    private final Map<Integer, SentAltitude> altitudeSent = new HashMap<>();
    /** The altitude alert of each Altimeter Module, by origin cell. Server only, not saved. */
    private final Map<Integer, AltitudeAlert> altitudeAlerts = new HashMap<>();
    /** The phase each Altimeter Module's alert has reached at its last sample. Server only, not saved. */
    private final Map<Integer, AltitudeAlert.Phase> altitudePhases = new HashMap<>();
    /** Settings of each Turn Coordinator, by origin cell; created on first use. */
    private final Map<Integer, TurnCoordinatorData> turnModules = new HashMap<>();
    /** What each Turn Coordinator's clients were last told, and when (game time). Server only, not saved. */
    private final Map<Integer, SentTurn> turnSent = new HashMap<>();
    /** What each Attitude Indicator's clients were last told, and when (game time). Server only, not saved. */
    private final Map<Integer, SentAttitude> attitudeSent = new HashMap<>();
    private final Map<java.util.UUID, FmsSignalSnapshot> fmsSignals = new HashMap<>();
    private long lastFmsSignalUpdate = Long.MIN_VALUE;
    /** Nose of the connected Reference Unit, for the FMS. Derived on the server and synced, never saved. */
    private Direction aircraftNose;
    /** Alert severities read from the cable: {@code gpws.*}, {@code system.*} and the derived {@code alert.any}. */
    private Map<String, Integer> gpwsSeverities = Map.of();
    private java.util.List<String> probeLabels = java.util.List.of();
    /** What each Gauge Module follows, by origin cell ({@link GaugeModuleLogic} keys); absent means auto. */
    private final Map<Integer, String> gaugeSources = new HashMap<>();
    /** What each Gauge Module shows, by origin cell: sampled on the server, synced to the clients. */
    private final Map<Integer, GaugeModuleLogic.Display> gaugeDisplays = new HashMap<>();
    /** Sources the gauges could follow, relative to this table (server, refreshed at each sample). */
    private java.util.List<GaugeModuleLogic.Option> gaugeOptions = java.util.List.of();
    private long lastGaugeSample = Long.MIN_VALUE;
    /** Layout of each EICAS screen master tile, by origin cell. Server and disk only: the clients get revisions. */
    private final Map<Integer, EicasScreenData> eicasScreens = new HashMap<>();
    /** Revision of each layout, as the update tag tells the clients (they never hold the layout here). */
    private final Map<Integer, Integer> eicasRevisions = new HashMap<>();
    /** Set while the update tag is written: layouts go out as revisions only. */
    private boolean syncingToClients;
    /** Counts changes to this table's modules; with the world version it keys the fusion cache. */
    private int moduleRevision;
    /** Fusion cache of the panel this table leads, owned by {@link EicasPanel}. */
    EicasPanel.Cache eicasCache;
    /** World version and tile signature at the last reflow of the panel this table leads. Server only. */
    long eicasReflowMarker = Long.MIN_VALUE;
    /** Screens this table mastered at the last reflow, to tell which one a new master takes its layout from. */
    private java.util.List<EicasPanel.Mastered> eicasMastered = java.util.List.of();
    /** What each screen's clients were last told, and when (game time). Server only, not saved. */
    private final Map<Integer, SentEicas> eicasSent = new HashMap<>();
    private long lastEicasSample = Long.MIN_VALUE;
    /** One gathering of the systems sources per tick, shared by the gauges and the EICAS screens. */
    private long sourcesTick = Long.MIN_VALUE;
    private java.util.List<SystemSource> sourcesCache = java.util.List.of();
    private NetworkStatus alertNetworkStatus = NetworkStatus.DISCONNECTED;
    private boolean gpwsAvailable;
    private boolean muted;
    /** The rim and top materials of a Copycat Modular Table; {@link CopycatTableData#EMPTY} on normal tables. */
    private CopycatTableData copycat = CopycatTableData.EMPTY;
    private long testPanelUntil;
    /** What a silence of this panel already covers; kept by the panel leader. */
    private final PanelSilence silence = new PanelSilence();
    private final PeripheralBinding<PeripheralEvents.Table> peripheral =
            new PeripheralBinding<>(new PeripheralEvents.Table() {});
    /** Joined-panel cache, owned by TablePanel.of. */
    TablePanel panel;
    int panelVersion = -1;
    /** Ball-joint tilt of the panel this table belongs to (every member carries the same). */
    private final PanelTiltState tiltState = new PanelTiltState();

    public PanelTiltState tiltState() { return tiltState; }

    /** The collision of a tilted table: its tilted slab inside its own cell. */
    public net.minecraft.world.phys.shapes.VoxelShape tiltCollision() {
        return tiltState.collision(getBlockState().getValue(ModularTableBaseBlock.FACING), worldPosition);
    }

    /** Sets the panel tilt of this table (the server does it for every member at once) and sends it. */
    void applyTilt(PanelTilt target, long now, long signature, java.util.List<BlockPos> holders) {
        tiltState.set(target, now, signature, holders, worldPosition);
        setChanged();
        syncClient();
    }
    private int footprintVersion = -1;

    public ModularTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MODULAR_TABLE_ENTITY.get(), pos, state);
    }

    public PanelGrid grid() { return grid; }
    public PeripheralBinding<PeripheralEvents.Table> peripheral() { return peripheral; }
    @Override public String avionicsType() { return "modular_table"; }
    public boolean configureModule(int column, int row, String channel, double threshold) {
        if (channel == null || channel.isBlank() || channel.length() > 64 || !Double.isFinite(threshold)) return false;
        if (grid.at(column, row).filter(ModularTableBlockEntity::isLampModule).isEmpty()) return false;
        if (!grid.configureAt(column, row, channel, threshold)) return false;
        var module = grid.at(column, row).orElseThrow();
        luaLampStates.remove(cellKey(module.column(), module.row()));
        changed("configured", module);
        return true;
    }

    public boolean setTestSignal(String channel, double value) {
        if (channel == null || channel.isBlank() || channel.length() > 64 || !Double.isFinite(value)) return false;
        Map<Integer, Integer> previousOutputs = outputLevels();
        testSignals.put(channel, value);
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            peripheral.events().testSignalChanged(channel, value);
            if (!previousOutputs.equals(outputLevels())) peripheral.events().alertOutputsChanged();
        }
        return true;
    }

    public double testSignal(String channel) { return testSignals.getOrDefault(channel, 0.0); }
    public boolean isModuleActive(PanelGrid.Module module) {
        if (!isLampModule(module) && !module.type().equals("buzzer")) return false;
        if (testPanelUntil > (level == null ? 0 : level.getGameTime())) return true;
        Boolean commanded = commandedOn(module);
        if (commanded != null) return commanded;
        if (module.outputSource().equals("test")) return testSignal(module.channel()) >= module.threshold();
        if (module.outputSource().equals(LampIndication.SOURCE_REDSTONE_LINK)) {
            if (!isLampModule(module)) return false;
            var link = lampLinkData.get(cellKey(module.column(), module.row()));
            return link != null && link.frequencies().enabled()
                    && lampLinkPowers.getOrDefault(cellKey(module.column(), module.row()), 0) >= link.minPower();
        }
        if (module.outputSource().equals(LampIndication.SOURCE_LUA)) {
            if (!isLampModule(module)) return false;
            var lua = luaLampStates.get(cellKey(module.column(), module.row()));
            return lua != null && lua.lit();
        }
        if (module.alertChannel().equals(INOP_CHANNEL)) return inopActive();
        int severity = alertSeverity(module.alertChannel());
        boolean active = com.radaeli.aeronauticsflybyinstruments.panel.PanelAlertLogic.active(
                severity, module.minimumSeverity());
        // An approaching altitude blinks (severity 1); a deviation (2) is steady.
        if (active && module.alertChannel().equals(ALT_ALERT_CHANNEL) && severity == AltitudeAlert.Phase.APPROACHING.severity()) {
            return altitudeBlinkOn();
        }
        return active;
    }

    /** Severity of an alert channel on the panel now; probe labels match whatever their case. */
    public int alertSeverity(String channel) {
        return gpwsSeverities.getOrDefault(alertKey(channel), 0);
    }

    /** Key of an alert channel in {@link #gpwsSeverities}: System Probe labels are case-insensitive. */
    static String alertKey(String channel) {
        return channel.startsWith(com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.PROBE_PREFIX)
                ? channel.toLowerCase(java.util.Locale.ROOT) : channel;
    }

    /** System Probe labels on the panel's network, as their probes spell them (server side). */
    public java.util.List<String> probeLabels() { return probeLabels; }

    private static final String INOP_CHANNEL = "gpws.sensor_fail";

    /** GPWS INOP: the computer reports INOP, or no computer answers on a complete cable network. */
    private boolean inopActive() {
        return gpwsSeverities.getOrDefault(INOP_CHANNEL, 0) >= 1 || !gpwsAvailable
                || alertNetworkStatus != NetworkStatus.CONNECTED;
    }

    public String indication(PanelGrid.Module module) { return LampIndication.of(module); }

    /** Lens colour now (plan §6): fixed by the indication, or by severity for single-function lamps. */
    public LampIndication.Color lampColor(PanelGrid.Module module) {
        String indication = LampIndication.of(module);
        Object color = commanded(module, ModuleCommands.COLOR);
        if (color != null) return color.equals("red") ? LampIndication.Color.RED : LampIndication.Color.AMBER;
        if (commandedOn(module) != null) return LampIndication.color(indication, 0);
        if (LampIndication.REDSTONE_LINK.equals(indication)) {
            return lampLinkDataAt(module.column(), module.row()).color();
        }
        if (LampIndication.LUA.equals(indication)) {
            return luaLampStateAt(module.column(), module.row()).color();
        }
        return LampIndication.color(indication, moduleSeverity(module));
    }

    /** Applies one indication from the screen, the wrench scroll or Lua; false when not offered. */
    public boolean setIndication(int column, int row, String indication) {
        var target = grid.at(column, row);
        if (target.isEmpty() || !(isLampModule(target.get()) || target.get().type().equals("buzzer"))) return false;
        String type = isLampModule(target.get()) ? "lamp" : "buzzer";
        if (!LampIndication.offered(type, indication) || !LampIndication.available(indication)) return false;
        var fields = LampIndication.fields(indication).orElseThrow();
        return configureAlertModule(column, row, fields.source(), fields.alertChannel(), fields.minimumSeverity());
    }

    public int moduleSeverity(PanelGrid.Module module) {
        if (!isModuleActive(module)) return 0;
        if (testPanelUntil > (level == null ? 0 : level.getGameTime())) return 3;
        if (commandedOn(module) != null) {
            return isLampModule(module) ? lampColor(module) == LampIndication.Color.RED ? 3 : 2
                    : "warning".equals(commanded(module, ModuleCommands.TONE)) ? 3 : 2;
        }
        if (module.outputSource().equals("test")) return 3;
        if (module.outputSource().equals(LampIndication.SOURCE_REDSTONE_LINK)
                || module.outputSource().equals(LampIndication.SOURCE_LUA)) {
            return lampColor(module) == LampIndication.Color.RED ? 3 : 2;
        }
        if (module.alertChannel().equals(INOP_CHANNEL)) return 2;
        return alertSeverity(module.alertChannel());
    }

    public NetworkStatus alertNetworkStatus() { return alertNetworkStatus; }
    public String alertStatusId() {
        return alertNetworkStatus == NetworkStatus.CONNECTED && !gpwsAvailable
                ? "no_gpws" : alertNetworkStatus.name().toLowerCase(java.util.Locale.ROOT);
    }
    public boolean gpwsAvailable() { return gpwsAvailable; }

    /** Avionics Computer state for the general panel: ok, inop, no_gpws or the cable network status. */
    public String panelStatusId() {
        if (alertNetworkStatus != NetworkStatus.CONNECTED) return alertStatusId();
        if (!gpwsAvailable) return "no_gpws";
        return gpwsSeverities.getOrDefault(INOP_CHANNEL, 0) >= 1 ? "inop" : "ok";
    }
    public boolean muted() { return muted; }

    public boolean configureAlertModule(int column, int row, String source, String channel, int severity) {
        return configureAlertModule(column, row, source, channel, severity, channel, 0.5);
    }

    public boolean configureAlertModule(int column, int row, String source, String channel, int severity,
                                        String localChannel, double localThreshold) {
        var target = grid.at(column, row);
        if (target.isEmpty() || !(isLampModule(target.get()) || target.get().type().equals("buzzer"))) return false;
        PanelGrid.Module previous = target.orElseThrow();
        if (!grid.configureAlertAt(column, row, source, channel, severity, localChannel, localThreshold)) return false;
        var current = grid.at(column, row).orElseThrow();
        if (!LampIndication.SOURCE_LUA.equals(current.outputSource())) {
            luaLampStates.remove(cellKey(current.column(), current.row()));
        }
        if (previous.equals(current)) return true;
        changed("configured", current);
        return true;
    }

    public boolean setBuzzerVolume(int column, int row, int volume) {
        var previous = grid.at(column, row);
        if (!grid.setBuzzerVolumeAt(column, row, volume)) return false;
        if (previous.equals(grid.at(column, row))) return true;
        changed("volume_changed", grid.at(column, row).orElseThrow());
        return true;
    }

    /** Apply one validated UI draft and publish only one configuration event. */
    public boolean saveAlertDraft(int column, int row, String source, String channel, int severity,
                                  String localChannel, double localThreshold, int volume) {
        var previous = grid.at(column, row).orElse(null);
        if (previous == null || !(isLampModule(previous) || previous.type().equals("buzzer"))
                || volume < 0 || volume > 100) return false;
        if (!grid.configureAlertAt(column, row, source, channel, severity, localChannel, localThreshold)) return false;
        if (previous.type().equals("buzzer")) grid.setBuzzerVolumeAt(column, row, volume);
        var current = grid.at(column, row).orElseThrow();
        if (!LampIndication.SOURCE_LUA.equals(current.outputSource())) {
            luaLampStates.remove(cellKey(current.column(), current.row()));
        }
        if (!previous.equals(current)) changed("configured", current);
        return true;
    }

    // --- Copycat materials -----------------------------------------------------------------

    public CopycatTableData copycat() { return copycat; }

    /**
     * Dresses one part of the table in {@code material}, paid with {@code item}.
     *
     * @return the item that part held before (empty when it was bare), for the caller to give back
     */
    public ItemStack setCopycatMaterial(CopycatPart part, BlockState material, ItemStack item) {
        var previous = copycat.item(part);
        updateCopycat(copycat.with(part, material, item));
        return previous;
    }

    /** Strips one part back to the bare look; returns the item it held (empty when it was bare). */
    public ItemStack clearCopycatMaterial(CopycatPart part) {
        if (copycat.material(part) == null) return ItemStack.EMPTY;
        var previous = copycat.item(part);
        updateCopycat(copycat.without(part));
        return previous;
    }

    /**
     * Takes the items of both parts out, to drop them when the table goes. The materials stay, so a repeated teardown
     * callback finds nothing left to drop and the table keeps its look until it is gone.
     */
    public java.util.List<ItemStack> drainCopycatItems() {
        var items = copycat.items();
        if (items.isEmpty()) return items;
        copycat = new CopycatTableData(copycat.rimMaterial(), ItemStack.EMPTY, copycat.topMaterial(), ItemStack.EMPTY);
        setChanged();
        return items;
    }

    private void updateCopycat(CopycatTableData updated) {
        if (updated.equals(copycat)) return;
        copycat = updated;
        setChanged();
        refreshCopycatLook();
    }

    /** Tells the clients (and the chunk mesh, on the client) that the table looks different now. */
    private void refreshCopycatLook() {
        if (level == null) return;
        if (level.isClientSide) {
            requestModelDataUpdate();
        }
        // Server: the update packet carries the materials. Client: redraw the chunk section.
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public ModelData getModelData() {
        if (copycat.isEmpty()) return ModelData.EMPTY;
        var builder = ModelData.builder();
        if (copycat.rimMaterial() != null) builder.with(CopycatModelData.RIM_MATERIAL, copycat.rimMaterial());
        if (copycat.topMaterial() != null) builder.with(CopycatModelData.TOP_MATERIAL, copycat.topMaterial());
        return builder.build();
    }

    /** Drain before dropping, making repeated teardown callbacks harmless. */
    public java.util.List<ItemStack> drainModuleStacks() {
        var stacks = moduleStacks();
        grid = new PanelGrid();
        installationTokens.clear();
        deviceIds.clear();
        moduleCommands.clear();
        fmsModules.clear();
        attitudeModules.clear();
        navModules.clear();
        auralModules.clear();
        altitudeModules.clear();
        altitudeSent.clear();
        altitudeAlerts.clear();
        altitudePhases.clear();
        turnModules.clear();
        turnSent.clear();
        attitudeSent.clear();
        navSent.clear();
        fmsSignals.clear();
        lampTestIntensities.clear();
        lampLinkData.clear();
        lampLinkPowers.clear();
        luaLampStates.clear();
        inputModules.clear();
        buttonPressedUntil.clear();
        linkBridge.unregisterAll(level);
        return stacks;
    }

    // --- Lamp Redstone Link ----------------------------------------------------------------

    public LampLinkData lampLinkDataAt(int column, int row) {
        var module = grid.at(column, row).filter(ModularTableBlockEntity::isLampModule);
        if (module.isEmpty()) return new LampLinkData();
        var found = module.orElseThrow();
        var data = lampLinkData.get(cellKey(found.column(), found.row()));
        return data == null ? new LampLinkData() : data.copy();
    }

    public int lampLinkPower(int column, int row) {
        var module = grid.at(column, row).filter(ModularTableBlockEntity::isLampModule);
        if (module.isEmpty()) return 0;
        var found = module.orElseThrow();
        return lampLinkPowers.getOrDefault(cellKey(found.column(), found.row()), 0);
    }

    public boolean setLampLinkConfig(int column, int row, SensorOutputConfig.FrequencyPair pair, int minPower,
                                     LampIndication.Color color) {
        var module = grid.at(column, row).filter(ModularTableBlockEntity::isLampModule);
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        int key = cellKey(found.column(), found.row());
        LampLinkData updated = new LampLinkData(pair, minPower, color);
        LampLinkData previous = lampLinkData.get(key);
        if (updated.equals(previous)) return true;
        lampLinkData.put(key, updated);
        if (!updated.frequencies().enabled()) lampLinkPowers.remove(key);
        refreshLinkBridge();
        setChanged();
        if (level != null && !level.isClientSide) {
            syncClient();
            peripheral.events().alertOutputsChanged();
        }
        return true;
    }

    void onLampLinkStrength(int cellKey, int power) {
        int clamped = Math.clamp(power, 0, 15);
        int previous = lampLinkPowers.getOrDefault(cellKey, 0);
        if (previous == clamped) return;
        int col = cellKey % PanelGrid.SIZE;
        int row = cellKey / PanelGrid.SIZE;
        var module = grid.at(col, row).filter(ModularTableBlockEntity::isLampModule).orElse(null);
        boolean wasActive = module != null && isModuleActive(module);
        if (clamped == 0) lampLinkPowers.remove(cellKey);
        else lampLinkPowers.put(cellKey, clamped);
        boolean nowActive = module != null && isModuleActive(module);
        if (wasActive != nowActive && level != null && !level.isClientSide) {
            syncClient();
            peripheral.events().alertOutputsChanged();
        }
    }

    // --- Lamp Lua Mode ---------------------------------------------------------------------

    public LuaLampState luaLampStateAt(int column, int row) {
        var module = grid.at(column, row).filter(ModularTableBlockEntity::isLampModule);
        if (module.isEmpty()) return LuaLampState.OFF;
        var found = module.orElseThrow();
        return luaLampStates.getOrDefault(cellKey(found.column(), found.row()), LuaLampState.OFF);
    }

    public boolean setLuaLampState(int column, int row, LuaLampState updated) {
        if (updated == null) return false;
        var module = grid.at(column, row).filter(ModularTableBlockEntity::isLampModule);
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        if (!LampIndication.SOURCE_LUA.equals(found.outputSource())) return false;
        int key = cellKey(found.column(), found.row());
        LuaLampState previous = luaLampStates.getOrDefault(key, LuaLampState.OFF);
        if (updated.equals(previous)) return true;
        luaLampStates.put(key, updated);
        setChanged();
        syncClient();
        if (level == null || !level.isClientSide) {
            peripheral.events().alertOutputsChanged();
        }
        return true;
    }

    public boolean clearLuaLampState(int column, int row) {
        var module = grid.at(column, row).filter(ModularTableBlockEntity::isLampModule);
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        if (!LampIndication.SOURCE_LUA.equals(found.outputSource())) return false;
        int key = cellKey(found.column(), found.row());
        LuaLampState removed = luaLampStates.remove(key);
        if (removed != null && !removed.equals(LuaLampState.OFF)) {
            setChanged();
            syncClient();
            if (level == null || !level.isClientSide) {
                peripheral.events().alertOutputsChanged();
            }
        }
        return true;
    }

    // --- Input Modules (switch, button, dial) ----------------------------------------------

    public boolean placeSwitch(int column, int row) {
        return placeModule(new PanelGrid.Module(PanelInputData.SWITCH, column, row, 1, 1));
    }

    public boolean placeButton(int column, int row) {
        return placeModule(new PanelGrid.Module(PanelInputData.BUTTON, column, row, 1, 1));
    }

    public boolean placeDial(int column, int row) {
        return placeModule(new PanelGrid.Module(PanelInputData.DIAL, column, row, 1, 1));
    }

    public java.util.Optional<PanelInputData> inputDataAt(int column, int row) {
        var module = grid.at(column, row).filter(found -> PanelInputData.isInputType(found.type()));
        if (module.isEmpty()) return java.util.Optional.empty();
        var found = module.orElseThrow();
        return java.util.Optional.of(inputModules.computeIfAbsent(cellKey(found.column(), found.row()),
                ignored -> new PanelInputData()).copy());
    }

    public boolean isButtonPressed(PanelGrid.Module module) {
        if (!PanelInputData.BUTTON.equals(module.type())) return false;
        long now = level == null ? 0 : level.getGameTime();
        return buttonPressedUntil.getOrDefault(cellKey(module.column(), module.row()), 0L) > now;
    }

    public boolean configureInputModule(int column, int row, PanelInputData updated) {
        if (updated == null) return false;
        var module = grid.at(column, row).filter(found -> PanelInputData.isInputType(found.type()));
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        int key = cellKey(found.column(), found.row());
        PanelInputData previous = inputModules.get(key);
        PanelInputData stored = updated.copy();
        if (!PanelInputData.BUTTON.equals(found.type()) || stored.buttonAction() != PanelInputData.ButtonAction.REDSTONE_LINK_PULSE) {
            buttonPressedUntil.remove(key);
        }
        inputModules.put(key, stored);
        refreshLinkBridge();
        if (level instanceof ServerLevel serverLevel) {
            if (PanelInputData.SWITCH.equals(found.type())) {
                PanelInputActions.applySwitch(serverLevel, this, key, stored);
            } else if (PanelInputData.DIAL.equals(found.type())) {
                PanelInputActions.applyDial(serverLevel, this, key, stored);
            }
        }
        if (PanelInputData.DIAL.equals(found.type()) && previous != null
                && (previous.dialValue() != stored.dialValue()
                || previous.effectiveDialSteps() != stored.effectiveDialSteps())
                && (level == null || !level.isClientSide)) {
            peripheral.events().dialChanged(found.column() + 1, found.row() + 1, stored.dialValue(),
                    stored.effectiveDialSteps());
        }
        setChanged();
        syncClient();
        return true;
    }

    public boolean activateInputModule(int column, int row, @Nullable ServerPlayer player) {
        var module = grid.at(column, row).filter(found -> PanelInputData.isInputType(found.type()));
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        int key = cellKey(found.column(), found.row());
        PanelInputData data = inputModules.computeIfAbsent(key, ignored -> new PanelInputData());
        switch (found.type()) {
            case PanelInputData.SWITCH -> {
                data.setSwitchOn(!data.switchOn());
                playInputSound(data.switchOn() ? 0.6f : 0.5f);
                if (level instanceof ServerLevel serverLevel) {
                    PanelInputActions.applySwitch(serverLevel, this, key, data);
                }
                if (level == null || !level.isClientSide) {
                    peripheral.events().switchToggled(found.column() + 1, found.row() + 1, data.switchOn());
                }
            }
            case PanelInputData.BUTTON -> {
                long now = level == null ? 0 : level.getGameTime();
                int duration = data.buttonAction() == PanelInputData.ButtonAction.REDSTONE_LINK_PULSE
                        ? data.pulseTicks() : 6;
                buttonPressedUntil.put(key, now + duration);
                playInputSound(0.75f);
                if (level instanceof ServerLevel serverLevel) {
                    if (data.buttonAction() == PanelInputData.ButtonAction.REDSTONE_LINK_PULSE) {
                        notifyLinkPowerChanged(key);
                    } else {
                        PanelInputActions.applyButton(serverLevel, this, data, player);
                    }
                }
                if (level == null || !level.isClientSide) {
                    peripheral.events().buttonPressed(found.column() + 1, found.row() + 1);
                }
            }
            case PanelInputData.DIAL -> {
                int steps = data.effectiveDialSteps();
                data.setDialValue((data.dialValue() + 1) % (steps + 1));
                playInputSound(0.6f + 0.35f * (data.dialValue() / (float) Math.max(1, steps)));
                if (level instanceof ServerLevel serverLevel) {
                    PanelInputActions.applyDial(serverLevel, this, key, data);
                }
                if (level == null || !level.isClientSide) {
                    peripheral.events().dialChanged(found.column() + 1, found.row() + 1, data.dialValue(), steps);
                }
            }
            default -> { return false; }
        }
        setChanged();
        syncClient();
        return true;
    }

    public boolean stepDialModule(int column, int row, int delta) {
        if (delta == 0) return false;
        var module = grid.at(column, row).filter(found -> PanelInputData.DIAL.equals(found.type()));
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        int key = cellKey(found.column(), found.row());
        PanelInputData data = inputModules.computeIfAbsent(key, ignored -> new PanelInputData());
        int steps = data.effectiveDialSteps();
        int next = Math.clamp(data.dialValue() + (delta > 0 ? 1 : -1), 0, steps);
        if (next == data.dialValue()) return true;
        data.setDialValue(next);
        playInputSound(0.6f + 0.35f * (next / (float) Math.max(1, steps)));
        if (level instanceof ServerLevel serverLevel) {
            PanelInputActions.applyDial(serverLevel, this, key, data);
        }
        if (level == null || !level.isClientSide) {
            peripheral.events().dialChanged(found.column() + 1, found.row() + 1, next, steps);
        }
        setChanged();
        syncClient();
        return true;
    }

    void notifyLinkPowerChanged(int cellKey) {
        linkBridge.notifyPowerChanged(level, cellKey);
    }

    private void playInputSound(float pitch) {
        if (level != null && !level.isClientSide) {
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, pitch);
        }
    }

    private void tickInputModules(long now) {
        if (buttonPressedUntil.isEmpty()) return;
        boolean expired = false;
        var iterator = buttonPressedUntil.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (now >= entry.getValue()) {
                int key = entry.getKey();
                iterator.remove();
                notifyLinkPowerChanged(key);
                expired = true;
            }
        }
        if (expired) syncClient();
    }

    void refreshLinkBridge() {
        if (level == null || level.isClientSide) return;
        Map<Integer, PanelLinkBridge.LinkSpec> desired = new HashMap<>();
        for (PanelGrid.Module module : grid.modules()) {
            int key = cellKey(module.column(), module.row());
            if (isLampModule(module) && LampIndication.SOURCE_REDSTONE_LINK.equals(module.outputSource())) {
                LampLinkData data = lampLinkData.get(key);
                if (data != null && data.frequencies().enabled()) {
                    desired.put(key, new PanelLinkBridge.LinkSpec(true, data.frequencies(), () -> 0));
                }
            } else if (PanelInputData.isInputType(module.type())) {
                PanelInputData data = inputModules.get(key);
                if (data != null && data.transmitsLink(module.type())) {
                    String moduleType = module.type();
                    desired.put(key, new PanelLinkBridge.LinkSpec(false, data.frequencies(), () -> {
                        PanelInputData live = inputModules.get(key);
                        if (live == null) return 0;
                        boolean pressed = PanelInputData.BUTTON.equals(moduleType)
                                && buttonPressedUntil.getOrDefault(key, 0L) > (level == null ? 0 : level.getGameTime());
                        return live.transmittedPower(moduleType, pressed);
                    }));
                }
            }
        }
        linkBridge.sync(level, desired);
    }

    public void setMuted(boolean value) {
        if (muted == value) return;
        muted = value;
        if (level != null && !level.isClientSide) {
            syncClient();
            peripheral.events().panelStateChanged("mute", muted);
        }
    }

    public void testPanel() {
        if (level == null || level.isClientSide) return;
        testPanelUntil = level.getGameTime() + 60;
        syncClient();
        peripheral.events().panelStateChanged("test", true);
        peripheral.events().alertOutputsChanged();
    }

    /** Plays one immediate test beep from a specific buzzer without activating the whole panel. */
    public boolean testBuzzer(int column, int row) {
        return grid.at(column, row).filter(m -> m.type().equals("buzzer"))
                .map(m -> testBuzzer(column, row, m.buzzerVolume())).orElse(false);
    }

    public boolean testBuzzer(int column, int row, int draftVolume) {
        if (!(level instanceof ServerLevel serverLevel)) return false;
        var module = grid.at(column, row).filter(value -> value.type().equals("buzzer"));
        if (module.isEmpty() || draftVolume <= 0 || draftVolume > 100) return false;
        PanelAudio.play(serverLevel, this, module.get(), 3, draftVolume);
        return true;
    }

    public int applyBasicSetup() {
        int configured = 0;
        for (PanelGrid.Module module : grid.modules()) {
            if (!isLampModule(module) && !module.type().equals("buzzer")) continue;
            if (configureAlertModule(module.column(), module.row(), "gpws", "gpws.any", 2)) configured++;
            if (module.type().equals("buzzer")) setBuzzerVolume(module.column(), module.row(), 100);
        }
        return configured;
    }

    public static boolean isLampModule(PanelGrid.Module module) {
        return module.type().equals("lamp") || module.type().equals("lamp_2x1");
    }

    public int lampRenderIntensity(PanelGrid.Module module) {
        if (testPanelUntil > (level == null ? 0 : level.getGameTime())) return 15;
        int key = cellKey(module.column(), module.row());
        Integer override = lampTestIntensities.get(key);
        if (override != null) return override;
        if (commandedOn(module) != null) {
            return isModuleActive(module) && commandedBlink(module).visibleAt(level == null ? 0 : level.getGameTime()) ? 15 : 0;
        }
        if (LampIndication.SOURCE_LUA.equals(module.outputSource())) {
            var lua = luaLampStates.get(key);
            return lua == null ? 0 : lua.renderIntensity(level == null ? 0 : level.getGameTime());
        }
        return isModuleActive(module) ? 15 : 0;
    }

    private int lampSteadyIntensity(PanelGrid.Module module) {
        if (testPanelUntil > (level == null ? 0 : level.getGameTime())) return 15;
        int key = cellKey(module.column(), module.row());
        Integer override = lampTestIntensities.get(key);
        if (override != null) return override;
        if (commandedOn(module) != null) return isModuleActive(module) ? 15 : 0;
        if (LampIndication.SOURCE_LUA.equals(module.outputSource())) {
            var lua = luaLampStates.get(key);
            return lua == null || !lua.lit() ? 0 : lua.intensity();
        }
        return isModuleActive(module) ? 15 : 0;
    }

    public boolean setLampTestIntensity(int column, int row, int intensity) {
        var module = grid.at(column, row).filter(ModularTableBlockEntity::isLampModule);
        if (intensity < 0 || intensity > 15 || module.isEmpty()) return false;
        var lamp = module.orElseThrow();
        lampTestIntensities.put(cellKey(lamp.column(), lamp.row()), intensity);
        syncLampTestIntensities();
        return true;
    }

    public boolean clearLampTestIntensity(int column, int row) {
        var module = grid.at(column, row).filter(ModularTableBlockEntity::isLampModule);
        if (module.isEmpty()) return false;
        var lamp = module.orElseThrow();
        if (lampTestIntensities.remove(cellKey(lamp.column(), lamp.row())) == null) return false;
        syncLampTestIntensities();
        return true;
    }

    static int cellKey(int column, int row) {
        return row * PanelGrid.SIZE + column;
    }

    private void syncLampTestIntensities() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public boolean placeLamp(int column, int row) {
        return placeModule(defaultAlertModule("lamp", column, row, 1, 1));
    }

    public boolean placeBuzzer(int column, int row) {
        return placeModule(defaultAlertModule("buzzer", column, row, 1, 1));
    }

    private static PanelGrid.Module defaultAlertModule(String type, int column, int row, int width, int height) {
        return defaultAlertModule(type, column, row, width, height, Direction.NORTH);
    }

    private static PanelGrid.Module defaultAlertModule(String type, int column, int row, int width, int height,
                                                       Direction view) {
        return new PanelGrid.Module(type, column, row, width, height,
                "test", 0.5, "gpws", "gpws.any", 2, 100, view, ModuleRotation.implied(type, width, height));
    }

    public boolean placeFmsModule(int column, int row, FmsModuleData data) {
        return placeFms(column, row, 0, Direction.NORTH, data, false, ModuleVariants.DEFAULT);
    }

    private boolean placeFms(int column, int row, int rotation, Direction view, FmsModuleData data,
                             boolean spanning, String variant) {
        if (data == null) return false;
        var size = ModuleRotation.footprint("fms", rotation);
        var module = new PanelGrid.Module("fms", column, row, size.width(), size.height(),
                "test", 0.5, "test", "gpws.any", 2, 100, view, rotation,
                ModuleVariants.resolve("fms", variant));
        if (!spanning && !grid.canFit(column, row, size.width(), size.height())) return false;
        FmsModuleData installed = data.copy();
        if (level != null && FmsModuleIndex.hasIdentity(level, installed.id())) {
            installed.replaceIdentity(java.util.UUID.randomUUID());
        }
        if (!(spanning ? grid.placeAnchored(module) : grid.place(module))) return false;
        fmsModules.put(cellKey(column, row), installed);
        sampleFmsSignals(true);
        changed("placed", grid.at(column, row).orElseThrow());
        return true;
    }

    public boolean placeLamp2x1(int column, int row, boolean vertical) {
        var module = vertical
                ? defaultAlertModule("lamp_2x1", column, row, 1, 2)
                : defaultAlertModule("lamp_2x1", column, row, 2, 1);
        return placeModule(module);
    }

    /**
     * Places a module whose top-left cell is in this table and whose footprint may run into the
     * joined tables after it. Callers check the whole footprint with {@link TablePanel#canFit} first.
     */
    public boolean placeSpanning(String type, int column, int row, int width, int height, FmsModuleData fms) {
        return placeSpanning(type, column, row, width, height, fms, Direction.NORTH);
    }

    /** As above; {@code view} is the horizontal direction the player looks when placing (see {@link PanelGrid.Module#view()}). */
    public boolean placeSpanning(String type, int column, int row, int width, int height, FmsModuleData fms,
                                 Direction view) {
        if (type.equals("fms")) {
            return width == 2 && height == 3 && placeFms(column, row, 0, view, fms, true, ModuleVariants.DEFAULT);
        }
        return placeModule(defaultAlertModule(type, column, row, width, height, view), true);
    }

    /**
     * Places a module the way the player turned it ({@link ModuleRotation}): the footprint follows the
     * rotation and, as in {@link #placeSpanning}, may run into the joined tables after this one.
     */
    public boolean placeRotated(String type, int column, int row, int rotation, FmsModuleData fms, Direction view) {
        return placeRotated(type, column, row, rotation, fms, view, ModuleVariants.DEFAULT);
    }

    /** As above, with the visual variant of the item being mounted (an id the type does not offer mounts the default). */
    public boolean placeRotated(String type, int column, int row, int rotation, FmsModuleData fms, Direction view,
                                String variant) {
        if (type.equals("fms")) return placeFms(column, row, rotation, view, fms, true, variant);
        var size = ModuleRotation.footprint(type, rotation);
        return placeModule(new PanelGrid.Module(type, column, row, size.width(), size.height(),
                "test", 0.5, "gpws", "gpws.any", 2, 100, view, rotation, ModuleVariants.resolve(type, variant)), true);
    }

    // --- Module variants -------------------------------------------------------------------

    /** Visual variant of the module covering this cell of this table, or empty without one. */
    public java.util.Optional<String> moduleVariantAt(int column, int row) {
        return grid.at(column, row).map(PanelGrid.Module::variant);
    }

    /**
     * Changes the look of the module covering this cell in place: footprint, indication, links, waypoints and every
     * other setting stay. False when there is no module or its type does not offer the variant.
     */
    public boolean setModuleVariant(int column, int row, String variant) {
        var previous = grid.at(column, row).orElse(null);
        if (previous == null || !grid.setVariantAt(column, row, variant)) return false;
        var current = grid.at(column, row).orElseThrow();
        if (previous.equals(current)) return true;
        moduleRevision++;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            peripheral.events().moduleChanged("variant_changed", current);
        }
        return true;
    }

    private boolean placeModule(PanelGrid.Module module) {
        return placeModule(module, false);
    }

    private boolean placeModule(PanelGrid.Module module, boolean spanning) {
        if (!(spanning ? grid.placeAnchored(module) : grid.place(module))) return false;
        lampTestIntensities.remove(cellKey(module.column(), module.row()));
        changed("placed", module);
        return true;
    }

    // --- Aural Warning Module -----------------------------------------------------------------

    public static final String AURAL_WARNING = "aural_warning";

    public boolean placeAuralWarning(int column, int row) {
        return placeModule(defaultAlertModule(AURAL_WARNING, column, row, 1, 1));
    }

    /** An Aural Warning Module and its settings, by its origin cell in this table. */
    public record AuralWarningAt(PanelGrid.Module module, AuralWarningData data) {}

    /** Settings of the Aural Warning Module covering this cell (a copy), or empty when there is none. */
    public java.util.Optional<AuralWarningData> auralWarningAt(int column, int row) {
        return grid.at(column, row).filter(found -> found.type().equals(AURAL_WARNING))
                .map(found -> auralModules.computeIfAbsent(cellKey(found.column(), found.row()),
                        ignored -> new AuralWarningData()).copy());
    }

    /** Every Aural Warning Module of this table with a copy of its settings, in grid order. */
    public java.util.List<AuralWarningAt> auralWarnings() {
        java.util.List<AuralWarningAt> result = new java.util.ArrayList<>();
        for (var module : grid.modules()) {
            if (!module.type().equals(AURAL_WARNING)) continue;
            result.add(new AuralWarningAt(module, auralModules.computeIfAbsent(cellKey(module.column(), module.row()),
                    ignored -> new AuralWarningData()).copy()));
        }
        return result;
    }

    /**
     * Applies a change to the Aural Warning Module covering this cell; {@code change} says whether anything changed.
     * False when there is no such module.
     */
    public boolean changeAuralWarning(int column, int row, java.util.function.Predicate<AuralWarningData> change) {
        var module = grid.at(column, row).filter(found -> found.type().equals(AURAL_WARNING));
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        var data = auralModules.computeIfAbsent(cellKey(found.column(), found.row()), ignored -> new AuralWarningData());
        if (!change.test(data)) return true;
        changed("configured", found);
        return true;
    }

    /**
     * Minimums the module uses now: the first Dial Knob set to Minimums on its panel when it follows one (panel
     * order: tables by position, then each grid), else the height typed in. No such dial falls back to the typed one.
     */
    public int effectiveMinimums(AuralWarningData data) {
        if (!data.minimumsFromDial()) return data.minimums();
        return minimumsDial().map(AuralWarningData::dialMinimums).orElse(data.minimums());
    }

    /** Position of the first Dial Knob set to Minimums on this table's panel, if there is one. */
    public java.util.Optional<Integer> minimumsDial() {
        for (var placed : TablePanel.of(this).modules()) {
            if (!PanelInputData.DIAL.equals(placed.module().type())) continue;
            var input = placed.owner().inputDataAt(placed.module().column(), placed.module().row());
            if (input.isPresent() && input.get().dialAction() == PanelInputData.DialAction.MINIMUMS) {
                return java.util.Optional.of(input.get().dialValue());
            }
        }
        return java.util.Optional.empty();
    }

    // --- Gauge Module -------------------------------------------------------------------------

    public static final String GAUGE = "gauge";

    public boolean placeGauge(int column, int row, boolean vertical) {
        return placeModule(new PanelGrid.Module(GAUGE, column, row, vertical ? 1 : 2, vertical ? 2 : 1, "test", 0.5,
                "gpws", "gpws.any", 2, 100, Direction.NORTH, vertical ? 1 : 0), true);
    }

    private java.util.Optional<PanelGrid.Module> gaugeModule(int column, int row) {
        return grid.at(column, row).filter(found -> found.type().equals(GAUGE));
    }

    /** The source key of the Gauge Module covering this cell ({@code ""} for auto), or empty without one. */
    public java.util.Optional<String> gaugeSourceAt(int column, int row) {
        return gaugeModule(column, row).map(module -> gaugeSources.getOrDefault(cellKey(module.column(), module.row()),
                GaugeModuleLogic.AUTO));
    }

    /** What the Gauge Module covering this cell shows now (the synced state on clients). */
    public GaugeModuleLogic.Display gaugeDisplayAt(int column, int row) {
        return gaugeModule(column, row).map(module -> gaugeDisplays.getOrDefault(cellKey(module.column(), module.row()),
                GaugeModuleLogic.Display.NO_SOURCE)).orElse(GaugeModuleLogic.Display.NO_SOURCE);
    }

    /** Sources the gauges of this table may follow, keys relative to it (server side). */
    public java.util.List<GaugeModuleLogic.Option> gaugeOptions() { return gaugeOptions; }

    public boolean setGaugeSource(int column, int row, String key) {
        if (!GaugeModuleLogic.validKey(key)) return false;
        var module = gaugeModule(column, row).orElse(null);
        if (module == null) return false;
        int cell = cellKey(module.column(), module.row());
        String previous = gaugeSources.getOrDefault(cell, GaugeModuleLogic.AUTO);
        if (previous.equals(key)) return true;
        if (key.isEmpty()) gaugeSources.remove(cell); else gaugeSources.put(cell, key);
        lastGaugeSample = Long.MIN_VALUE;
        if (level instanceof ServerLevel serverLevel) sampleGauges(serverLevel, serverLevel.getGameTime(), true);
        changed("configured", module);
        return true;
    }

    /** Reads the gauges' sources now (a player opened a gauge screen). */
    public void refreshGauges() {
        if (level instanceof ServerLevel serverLevel) sampleGauges(serverLevel, serverLevel.getGameTime(), true);
    }

    /** Reads the network for every gauge at the scan interval; clients hear only of visible changes. */
    private void sampleGauges(ServerLevel serverLevel, long now, boolean force) {
        var gauges = grid.modules().stream().filter(module -> module.type().equals(GAUGE)).toList();
        if (gauges.isEmpty()) {
            gaugeOptions = java.util.List.of();
            if (!gaugeDisplays.isEmpty()) gaugeDisplays.clear();
            return;
        }
        int interval = ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get();
        if (!force && lastGaugeSample != Long.MIN_VALUE && now - lastGaugeSample < interval) return;
        lastGaugeSample = now;
        java.util.List<SystemSource> sources = systemSources(serverLevel, now);
        // A gauge is a fill bar: an I/O channel without a scale has nothing to fill it with.
        gaugeOptions = GaugeModuleLogic.options(sources.stream()
                .filter(source -> !source.io() || Double.isFinite(source.capacity())).toList());
        boolean changed = false;
        Map<Integer, GaugeModuleLogic.Display> updated = new HashMap<>();
        for (var module : gauges) {
            int cell = cellKey(module.column(), module.row());
            var display = GaugeModuleLogic.display(gaugeSources.getOrDefault(cell, GaugeModuleLogic.AUTO), sources);
            var previous = gaugeDisplays.get(cell);
            // Keep what the clients have while the change is too small to see.
            updated.put(cell, display.differsVisibly(previous) ? display : previous);
            if (display.differsVisibly(previous)) changed = true;
        }
        if (!updated.keySet().equals(gaugeDisplays.keySet())) changed = true;
        gaugeDisplays.clear();
        gaugeDisplays.putAll(updated);
        if (changed) syncClient();
    }

    /** The systems sources of this tick, gathered once for the gauges and the EICAS screens. */
    public java.util.List<SystemSource> systemSources(ServerLevel serverLevel, long now) {
        if (sourcesTick != now) {
            sourcesCache = gaugeSources(serverLevel);
            sourcesTick = now;
        }
        return sourcesCache;
    }

    /** Systems sources on the panel's cable network, coordinates relative to this table. */
    private java.util.List<SystemSource> gaugeSources(ServerLevel serverLevel) {
        var network = connectedSource(serverLevel, TablePanel.of(this));
        if (network.topology().status() != NetworkStatus.CONNECTED) return java.util.List.of();
        BlockPos origin = network.position();
        int dx = origin.getX() - worldPosition.getX(), dy = origin.getY() - worldPosition.getY(),
                dz = origin.getZ() - worldPosition.getZ();
        return java.util.stream.Stream.concat(
                        SystemSources.gather(serverLevel, origin, network.topology().devices(), this).stream(),
                        SystemSources.ports(serverLevel, origin, network.topology().devices(), this).stream())
                .map(source -> source.offset(dx, dy, dz)).toList();
    }

    // --- EICAS Screen Tile --------------------------------------------------------------------

    private record SentEicas(EicasSampling.Sample sample, long gameTime) {}

    public int moduleRevision() { return moduleRevision; }

    /** The layout stored at this origin cell (server and disk), or null. Dormant ones stay stored. */
    public EicasScreenData eicasData(int cell) { return eicasScreens.get(cell); }

    /** The layout stored in the EICAS tile at this origin cell, or empty. */
    public java.util.Optional<EicasScreenData> eicasDataAt(int column, int row) {
        return java.util.Optional.ofNullable(eicasScreens.get(cellKey(column, row)));
    }

    /**
     * Revision of the layout at this origin cell: the stored one on the server, the one the update tag told on a
     * client; -1 without a layout.
     */
    public int eicasRevision(int column, int row) {
        int cell = cellKey(column, row);
        var data = eicasScreens.get(cell);
        return data != null ? data.revision() : eicasRevisions.getOrDefault(cell, -1);
    }

    java.util.List<EicasPanel.Mastered> eicasMastered() { return eicasMastered; }

    void setEicasMastered(java.util.List<EicasPanel.Mastered> value) { eicasMastered = java.util.List.copyOf(value); }

    /** Stores a layout at an origin cell, and tells the clients its revision moved. */
    void storeEicasData(int cell, EicasScreenData data) {
        eicasScreens.put(cell, data);
        eicasSent.remove(cell);
        setChanged();
        syncClient();
    }

    /** A validated edit of the screen mastered at this origin cell: stored one revision on. */
    public EicasScreenData applyEicasEdit(int column, int row, EicasScreenData edited) {
        var previous = eicasScreens.get(cellKey(column, row));
        int revision = previous == null ? EicasPanel.freshRevision(level) : previous.revision() + 1;
        var stored = edited.withRevision(revision);
        storeEicasData(cellKey(column, row), stored);
        return stored;
    }

    /** The tile just placed at this cell carries a layout: a screen it anchors that has none takes it. */
    public void adoptEicasLayout(int column, int row, CompoundTag layout) {
        if (layout == null || layout.isEmpty()) return;
        var panel = TablePanel.of(this);
        if (EicasPanel.masteredAt(panel, this, column, row).isEmpty()) return;
        var existing = eicasScreens.get(cellKey(column, row));
        if (existing != null && existing.hasContent()) return;
        var data = EicasScreenData.load(layout, EicasPanel.limits());
        storeEicasData(cellKey(column, row), data.withRevision(EicasPanel.freshRevision(level)));
    }

    /** Selects a page of the screen mastered at this origin cell, as a player clicking its header would. */
    public boolean setEicasPage(int column, int row, int page) {
        return setEicasPage(column, row, page, EicasPageCause.PLAYER);
    }

    /** Selects a page of the screen mastered at this origin cell; the readings of the new page follow at once. */
    public boolean setEicasPage(int column, int row, int page, EicasPageCause cause) {
        if (!changeEicasPage(column, row, page, cause)) return false;
        resampleEicas();
        return true;
    }

    /** Switches the page and tells the scripts; false for a page the screen does not have. */
    private boolean changeEicasPage(int column, int row, int page, EicasPageCause cause) {
        var data = eicasScreens.get(cellKey(column, row));
        if (data == null || page < 0 || page >= data.pages().size()) return false;
        if (data.activePage() != page) {
            eicasScreens.put(cellKey(column, row), data.withActivePage(page));
            setChanged();
            publishEicasPage(column, row, page, cause);
        }
        return true;
    }

    /** Tells every table of the panel (a screen may reach over several) which page the screen is on, in its frame. */
    private void publishEicasPage(int column, int row, int page, EicasPageCause cause) {
        if (level == null || level.isClientSide) return;
        var panel = TablePanel.of(this);
        var screen = EicasPanel.masteredAt(panel, this, column, row).orElse(null);
        if (screen == null) {
            peripheral.events().eicasPageChanged(column + 1, row + 1, page + 1, cause.id());
            return;
        }
        for (var member : panel.members()) {
            member.peripheral.events().eicasPageChanged(screen.column() - panel.originColumn(member) + 1,
                    screen.row() - panel.originRow(member) + 1, page + 1, cause.id());
        }
    }

    /** The auto-page of the screens mastered here: the ids of the systems alerts seen at the last sample. */
    private java.util.Set<String> eicasAlertsSeen;

    /**
     * Moves the screens with auto-page on to the page of each new systems alert (docs/eicas-plan.md §5.2). Only the
     * transition counts: the alerts seen at this sample are remembered, so a page the pilot picks afterwards stays.
     * Runs before the sample, so the new page is what gets sent.
     */
    private void autoPageEicas(ServerLevel serverLevel, TablePanel panel, java.util.List<EicasPanel.Screen> screens,
                               java.util.List<SystemSource> sources) {
        boolean wanted = screens.stream().anyMatch(screen -> eicasScreens.get(screen.cell()).autoPage());
        if (!wanted) {
            eicasAlertsSeen = null;
            return;
        }
        var computer = PanelInputActions.findAvionicsComputer(serverLevel, panel).orElse(null);
        var alerts = computer == null ? java.util.List.<SystemAlerts.Alert>of() : computer.systemEvaluation().alerts();
        var appeared = EicasAutoPage.appeared(eicasAlertsSeen, alerts,
                id -> computer != null && computer.systemAlertAcknowledged(id));
        eicasAlertsSeen = new java.util.HashSet<>();
        for (var alert : alerts) eicasAlertsSeen.add(alert.id());
        if (appeared.isEmpty()) return;
        for (var screen : screens) {
            int page = EicasAutoPage.target(eicasScreens.get(screen.cell()), appeared, sources);
            if (page >= 0) changeEicasPage(screen.master().column(), screen.master().row(), page, EicasPageCause.AUTO);
        }
    }

    public boolean setEicasAutoPage(int column, int row, boolean enabled) {
        var data = eicasScreens.get(cellKey(column, row));
        if (data == null) return false;
        if (data.autoPage() != enabled) storeEicasData(cellKey(column, row), data.withAutoPage(enabled).bumped());
        return true;
    }

    public boolean setEicasMode(int column, int row, EicasScreenData.DisplayMode mode) {
        var data = eicasScreens.get(cellKey(column, row));
        if (data == null) return false;
        if (data.mode() != mode) storeEicasData(cellKey(column, row), data.withMode(mode).bumped());
        return true;
    }

    /** Turns the master tile at this origin cell one quarter (the Wrench on any tile of its screen). */
    boolean turnEicasMaster(int column, int row) { return turnEicasMaster(column, row, 1); }

    /** Turns the master tile at this origin cell by {@code quarters} (+1 clockwise, -1 counter-clockwise). */
    public boolean turnEicasMaster(int column, int row, int quarters) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isEicasTile(found.type())).orElse(null);
        if (module == null || !grid.setRotationAt(module.column(), module.row(), module.rotation() + quarters)) {
            return false;
        }
        eicasMasterChanged(module);
        return true;
    }

    /**
     * Points the master tile at this origin cell the way the player who placed the last tile faces: its {@code view}
     * becomes {@code view} and its rotation 0, so the top of the display points away from that player.
     */
    boolean faceEicasMaster(int column, int row, Direction view) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isEicasTile(found.type())).orElse(null);
        if (module == null) return false;
        if (module.view() == view && module.rotation() == 0) return true;
        if (!grid.setViewAt(module.column(), module.row(), view, 0)) return false;
        eicasMasterChanged(module);
        return true;
    }

    private void eicasMasterChanged(PanelGrid.Module module) {
        moduleRevision++;
        eicasSent.remove(cellKey(module.column(), module.row()));
        setChanged();
        syncClient();
        resampleEicas();
    }

    private void resampleEicas() {
        lastEicasSample = Long.MIN_VALUE;
        if (level instanceof ServerLevel serverLevel) sampleEicas(serverLevel, serverLevel.getGameTime());
    }

    /**
     * Reads the sources of every screen mastered here at the scan interval and tells the players watching what the
     * visible widgets of its active page show: when it looks different, and as a heartbeat otherwise.
     */
    private void sampleEicas(ServerLevel serverLevel, long now) {
        if (eicasScreens.isEmpty()) {
            if (!eicasSent.isEmpty()) eicasSent.clear();
            return;
        }
        int interval = ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get();
        if (lastEicasSample != Long.MIN_VALUE && now - lastEicasSample < interval) return;
        lastEicasSample = now;
        var panel = TablePanel.of(this);
        var screens = EicasPanel.mastered(panel, this).stream()
                .filter(screen -> eicasScreens.containsKey(screen.cell())).toList();
        java.util.Set<Integer> live = new java.util.HashSet<>();
        if (!screens.isEmpty()) {
            var sources = systemSources(serverLevel, now);
            autoPageEicas(serverLevel, panel, screens, sources);
            boolean needCas = false, needGpws = false;
            for (var screen : screens) {
                var data = eicasScreens.get(screen.cell());
                var slots = screen.slots();
                needCas |= EicasSampling.showsCas(data, slots.width(), slots.height());
                needGpws |= EicasSampling.showsGpws(data, slots.width(), slots.height());
            }
            var withCas = needCas ? casOf(serverLevel, panel, needGpws) : EicasSampling.Cas.NO_COMPUTER;
            for (var screen : screens) {
                int cell = screen.cell();
                live.add(cell);
                var data = eicasScreens.get(cell);
                var slots = screen.slots();
                var cas = EicasSampling.showsCas(data, slots.width(), slots.height()) ? withCas
                        : new EicasSampling.Cas(true, java.util.List.of(), java.util.List.of());
                if (cas.computer() && !EicasSampling.showsGpws(data, slots.width(), slots.height())) {
                    cas = new EicasSampling.Cas(true, cas.systems(), java.util.List.of());
                }
                var sample = EicasSampling.build(data, slots.width(), slots.height(), sources, cas);
                var last = eicasSent.get(cell);
                if (!EicasSampling.due(last == null ? null : last.sample(), last == null ? 0 : last.gameTime(), sample,
                        now)) continue;
                eicasSent.put(cell, new SentEicas(sample, now));
                com.radaeli.aeronauticsflybyinstruments.network.EicasNetwork.broadcast(serverLevel, worldPosition,
                        screen.master().column(), screen.master().row(), sample);
            }
        }
        eicasSent.keySet().retainAll(live);
    }

    /** What the CAS shows: the Avionics Computer's systems alerts (never evaluated here) and, asked, the GPWS ones. */
    private EicasSampling.Cas casOf(ServerLevel serverLevel, TablePanel panel, boolean gpws) {
        var computer = PanelInputActions.findAvionicsComputer(serverLevel, panel).orElse(null);
        if (computer == null) return EicasSampling.Cas.NO_COMPUTER;
        var systems = EicasSampling.systemMessages(computer.systemEvaluation(), computer::systemAlertAcknowledged);
        if (!gpws) return new EicasSampling.Cas(true, systems, java.util.List.of());
        Map<String, Integer> severities = new HashMap<>();
        var network = connectedSource(serverLevel, panel);
        for (var signal : AvionicsNetworkManager.connectedSignals(serverLevel, network.position())) {
            String name = signal.channel().name();
            var reading = signal.channel().reading();
            if (!name.startsWith("gpws.") || reading.status() != ReadingStatus.VALID) continue;
            reading.value().filter(Integer.class::isInstance).map(Integer.class::cast)
                    .ifPresent(severity -> severities.merge(name, severity, Math::max));
        }
        return new EicasSampling.Cas(true, systems, EicasSampling.gpwsMessages(severities));
    }

    // --- Attitude Indicator ----------------------------------------------------------------

    /** Ticks between samples of the attitude feed (10 Hz): the clients smooth between them. */
    static final int ATTITUDE_SAMPLE_TICKS = 2;
    /** An unchanged feed is still repeated this often, so a player who just came into range gets it. */
    static final int ATTITUDE_HEARTBEAT_TICKS = 20;

    private record SentAttitude(AttitudeIndicatorFeed.Sample sample, long gameTime) {}

    /** Settings of the Attitude Indicator at this origin cell, or empty when there is none. */
    public java.util.Optional<AttitudeIndicatorData> attitudeIndicatorAt(int column, int row) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isAttitudeIndicator(found.type()));
        if (module.isEmpty()) return java.util.Optional.empty();
        var found = module.orElseThrow();
        return java.util.Optional.of(attitudeModules.computeIfAbsent(cellKey(found.column(), found.row()),
                ignored -> new AttitudeIndicatorData()).copy());
    }

    public boolean setAttitudeAltitudeTape(int column, int row, boolean shown) {
        return changeAttitudeModule(column, row, data -> {
            if (data.altitudeTape() == shown) return false;
            data.setAltitudeTape(shown);
            return true;
        });
    }

    public boolean setAttitudeSpeedTape(int column, int row, boolean shown) {
        return changeAttitudeModule(column, row, data -> {
            if (data.speedTape() == shown) return false;
            data.setSpeedTape(shown);
            return true;
        });
    }

    /** Chooses where the altitude tape of the Attitude Indicator at this origin cell reads from. */
    public boolean setAttitudeAltitudeSource(int column, int row, AttitudeIndicatorData.AltitudeSource source) {
        return changeAttitudeModule(column, row, data -> {
            if (data.altitudeSource() == source) return false;
            data.setAltitudeSource(source);
            return true;
        });
    }

    /**
     * The world Y that reads zero on a barometric altitude tape of this panel: the reference of the first Altimeter
     * Module on the panel (panel order), so the tape and the instrument agree; sea level without one.
     */
    private double baroZero(ServerLevel serverLevel) {
        for (var placed : TablePanel.of(this).modules()) {
            if (!PanelCoordinates.isAltimeter(placed.module().type())) continue;
            var data = placed.owner().altitudeModuleAt(placed.module().column(), placed.module().row());
            if (data.isPresent()) return data.get().reference().zero(serverLevel.getSeaLevel(), data.get().fieldElevation());
        }
        return serverLevel.getSeaLevel();
    }

    /** Holds the display of the Attitude Indicator at this origin cell on day or night, or gives it back to the sky. */
    public boolean setAttitudeDisplayMode(int column, int row, AttitudeIndicatorData.DisplayMode mode) {
        return changeAttitudeModule(column, row, data -> {
            if (data.displayMode() == mode) return false;
            data.setDisplayMode(mode);
            return true;
        });
    }

    /** Applies a setting to the module at this origin cell; {@code change} says whether anything changed. */
    private boolean changeAttitudeModule(int column, int row, java.util.function.Predicate<AttitudeIndicatorData> change) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isAttitudeIndicator(found.type()));
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        var data = attitudeModules.computeIfAbsent(cellKey(found.column(), found.row()),
                ignored -> new AttitudeIndicatorData());
        if (!change.test(data)) return true;
        setChanged();
        syncClient();
        // The displays redraw at once instead of waiting for the next sample.
        attitudeSent.remove(cellKey(found.column(), found.row()));
        return true;
    }

    /** The feed of the Attitude Indicator at this origin cell as of now; server only. */
    public AttitudeIndicatorFeed.Sample attitudeSample(int column, int row) {
        var data = attitudeIndicatorAt(column, row);
        if (data.isEmpty() || !(level instanceof ServerLevel serverLevel)) return AttitudeIndicatorFeed.Sample.DISCONNECTED;
        var source = connectedSource(serverLevel, TablePanel.of(this));
        return AttitudeIndicatorSampler.sample(serverLevel, this, source.position(), source.topology(),
                data.get().altitudeTape(), data.get().speedTape(), data.get().altitudeSource(), baroZero(serverLevel),
                serverLevel.getGameTime());
    }

    /** Samples every Attitude Indicator of this table and tells the players watching it what changed. */
    private void sampleAttitudeIndicators(ServerLevel serverLevel, long now) {
        var indicators = grid.modules().stream()
                .filter(module -> PanelCoordinates.isAttitudeIndicator(module.type())).toList();
        if (indicators.isEmpty()) {
            attitudeSent.clear();
            return;
        }
        // Tables take turns, so a big panel does not sample everything in one tick.
        if (Math.floorMod(now + worldPosition.asLong(), (long) ATTITUDE_SAMPLE_TICKS) != 0) return;
        var source = connectedSource(serverLevel, TablePanel.of(this));
        double baroZero = baroZero(serverLevel);
        for (var module : indicators) {
            int key = cellKey(module.column(), module.row());
            var settings = attitudeModules.computeIfAbsent(key, ignored -> new AttitudeIndicatorData());
            var sample = AttitudeIndicatorSampler.sample(serverLevel, this, source.position(), source.topology(),
                    settings.altitudeTape(), settings.speedTape(), settings.altitudeSource(), baroZero,
                    now);
            var last = attitudeSent.get(key);
            if (last != null && !sample.differsFrom(last.sample()) && now - last.gameTime() < ATTITUDE_HEARTBEAT_TICKS) {
                continue;
            }
            attitudeSent.put(key, new SentAttitude(sample, now));
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingChunk(serverLevel,
                    new net.minecraft.world.level.ChunkPos(worldPosition),
                    com.radaeli.aeronauticsflybyinstruments.network.AttitudeDisplayPayload.of(worldPosition,
                            module.column(), module.row(), sample));
        }
        attitudeSent.keySet().removeIf(key -> indicators.stream()
                .noneMatch(module -> cellKey(module.column(), module.row()) == key));
    }

    // --- Navigation Display ----------------------------------------------------------------

    private record SentNav(NavDisplayFeed.Sample sample, long gameTime) {}

    /** Settings of the Navigation Display at this origin cell (a copy), or empty when there is none. */
    public java.util.Optional<NavDisplayData> navDisplayAt(int column, int row) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isNavDisplay(found.type()));
        if (module.isEmpty()) return java.util.Optional.empty();
        var found = module.orElseThrow();
        return java.util.Optional.of(navModules.computeIfAbsent(cellKey(found.column(), found.row()),
                ignored -> new NavDisplayData()).copy());
    }

    public boolean setNavMode(int column, int row, NavDisplayData.Mode mode) {
        return changeNavModule(column, row, data -> {
            if (data.mode() == mode) return false;
            data.setMode(mode);
            return true;
        });
    }

    public boolean setNavOrientation(int column, int row, NavDisplayData.Orientation orientation) {
        return changeNavModule(column, row, data -> {
            if (data.orientation() == orientation) return false;
            data.setOrientation(orientation);
            return true;
        });
    }

    /** Sets the range in blocks; false for a value the display does not offer (see {@link NavDisplayData#RANGES}). */
    public boolean setNavRange(int column, int row, int blocks) {
        if (!NavDisplayData.RANGES.contains(blocks)) return false;
        return changeNavModule(column, row, data -> data.setRange(blocks));
    }

    /** Sets the blocks per dot of the deviation bar; false for a value the display does not offer. */
    public boolean setNavCdiScale(int column, int row, int blocksPerDot) {
        if (!NavDisplayData.CDI_SCALES.contains(blocksPerDot)) return false;
        return changeNavModule(column, row, data -> data.setCdiScale(blocksPerDot));
    }

    /** Links the display to the FMS with this identity, or to the first one found when {@code id} is null. */
    public boolean setNavFmsLink(int column, int row, java.util.UUID id) {
        return changeNavModule(column, row, data -> {
            if (java.util.Objects.equals(data.fmsLink().orElse(null), id)) return false;
            data.setFmsLink(id);
            return true;
        });
    }

    public boolean setNavDisplayMode(int column, int row, AttitudeIndicatorData.DisplayMode mode) {
        return changeNavModule(column, row, data -> {
            if (data.displayMode() == mode) return false;
            data.setDisplayMode(mode);
            return true;
        });
    }

    /** Turns the terrain map (TAWS) of the display at this origin cell on or off. */
    public boolean setNavTerrain(int column, int row, boolean terrain) {
        return changeNavModule(column, row, data -> {
            if (data.terrain() == terrain) return false;
            data.setTerrain(terrain);
            return true;
        });
    }

    /** Applies a setting to the module at this origin cell; {@code change} says whether anything changed. */
    private boolean changeNavModule(int column, int row, java.util.function.Predicate<NavDisplayData> change) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isNavDisplay(found.type()));
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        var data = navModules.computeIfAbsent(cellKey(found.column(), found.row()), ignored -> new NavDisplayData());
        var before = data.copy();
        change.test(data);
        if (data.equals(before)) return true;
        setChanged();
        syncClient();
        navSent.remove(cellKey(found.column(), found.row()));
        return true;
    }

    /** The feed of the Navigation Display at this origin cell as of now; server only. */
    public NavDisplayFeed.Sample navSample(int column, int row) {
        var data = navDisplayAt(column, row);
        if (data.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
            return NavDisplayFeed.Sample.DISCONNECTED;
        }
        var source = connectedSource(serverLevel, TablePanel.of(this));
        return NavDisplaySampler.sample(serverLevel, this, source, data.get(), serverLevel.getGameTime());
    }

    /** An FMS module a Navigation Display can be linked to, for its screen. */
    public record NavFmsChoice(java.util.UUID id, BlockPos table, int column, int row, String waypoint,
                               boolean onPanel) {}

    /** The FMS modules the display at this origin cell can follow, own panel first; server only. */
    public java.util.List<NavFmsChoice> navFmsChoices() {
        if (!(level instanceof ServerLevel serverLevel)) return java.util.List.of();
        var source = connectedSource(serverLevel, TablePanel.of(this));
        return NavDisplaySampler.candidates(serverLevel, this, source).stream()
                .map(candidate -> new NavFmsChoice(candidate.id(), candidate.owner().getBlockPos(),
                        candidate.module().column(), candidate.module().row(),
                        candidate.data().selectedWaypoint().map(FmsWaypoint::name).orElse(""), candidate.onPanel()))
                .toList();
    }

    /** Samples every Navigation Display of this table and tells the players watching it what changed. */
    private void sampleNavDisplays(ServerLevel serverLevel, long now) {
        var displays = grid.modules().stream().filter(module -> PanelCoordinates.isNavDisplay(module.type())).toList();
        if (displays.isEmpty()) {
            navSent.clear();
            return;
        }
        if (Math.floorMod(now + worldPosition.asLong(), (long) ATTITUDE_SAMPLE_TICKS) != 0) return;
        var source = connectedSource(serverLevel, TablePanel.of(this));
        for (var module : displays) {
            int key = cellKey(module.column(), module.row());
            var settings = navModules.computeIfAbsent(key, ignored -> new NavDisplayData());
            var sample = NavDisplaySampler.sample(serverLevel, this, source, settings, now);
            var last = navSent.get(key);
            if (last != null && !sample.differsFrom(last.sample()) && now - last.gameTime() < ATTITUDE_HEARTBEAT_TICKS) {
                continue;
            }
            navSent.put(key, new SentNav(sample, now));
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingChunk(serverLevel,
                    new net.minecraft.world.level.ChunkPos(worldPosition),
                    com.radaeli.aeronauticsflybyinstruments.network.NavDisplayPayload.of(worldPosition,
                            module.column(), module.row(), sample));
        }
        navSent.keySet().removeIf(key -> displays.stream()
                .noneMatch(module -> cellKey(module.column(), module.row()) == key));
    }

    // --- Turn Coordinator -------------------------------------------------------------------------

    private record SentTurn(TurnCoordinatorFeed.Sample sample, long gameTime) {}

    /** Settings of the Turn Coordinator at this origin cell (a copy), or empty. */
    public java.util.Optional<TurnCoordinatorData> turnCoordinatorAt(int column, int row) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isTurnCoordinator(found.type()));
        if (module.isEmpty()) return java.util.Optional.empty();
        var found = module.orElseThrow();
        return java.util.Optional.of(turnModules.computeIfAbsent(cellKey(found.column(), found.row()),
                ignored -> new TurnCoordinatorData()).copy());
    }

    /** Sets the standard rate (degrees per second, snapped to its step); false for a rate out of range. */
    public boolean setTurnStandardRate(int column, int row, double rate) {
        if (!TurnCoordinatorData.validStandardRate(rate)) return false;
        return changeTurnCoordinator(column, row, data -> data.setStandardRate(rate));
    }

    public boolean setTurnDisplayMode(int column, int row, AttitudeIndicatorData.DisplayMode mode) {
        return changeTurnCoordinator(column, row, data -> {
            if (data.displayMode() == mode) return false;
            data.setDisplayMode(mode);
            return true;
        });
    }

    /** Applies a setting to the module at this origin cell; false when there is no Turn Coordinator there. */
    private boolean changeTurnCoordinator(int column, int row, java.util.function.Predicate<TurnCoordinatorData> change) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isTurnCoordinator(found.type()));
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        var data = turnModules.computeIfAbsent(cellKey(found.column(), found.row()),
                ignored -> new TurnCoordinatorData());
        var before = data.copy();
        change.test(data);
        if (data.equals(before)) return true;
        setChanged();
        syncClient();
        turnSent.remove(cellKey(found.column(), found.row()));
        return true;
    }

    /** The feed of the Turn Coordinator at this origin cell as of now; server only. */
    public TurnCoordinatorFeed.Sample turnCoordinatorSample(int column, int row) {
        var data = turnCoordinatorAt(column, row);
        if (data.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
            return TurnCoordinatorFeed.Sample.DISCONNECTED;
        }
        var source = connectedSource(serverLevel, TablePanel.of(this));
        return TurnCoordinatorSampler.sample(serverLevel, this, source, data.get(), serverLevel.getGameTime());
    }

    /** Samples every Turn Coordinator of this table and tells the players watching it what changed. */
    private void sampleTurnCoordinators(ServerLevel serverLevel, long now) {
        var instruments = grid.modules().stream()
                .filter(module -> PanelCoordinates.isTurnCoordinator(module.type())).toList();
        if (instruments.isEmpty()) {
            turnSent.clear();
            return;
        }
        if (Math.floorMod(now + worldPosition.asLong(), (long) ATTITUDE_SAMPLE_TICKS) != 0) return;
        var source = connectedSource(serverLevel, TablePanel.of(this));
        for (var module : instruments) {
            int key = cellKey(module.column(), module.row());
            var settings = turnModules.computeIfAbsent(key, ignored -> new TurnCoordinatorData());
            var sample = TurnCoordinatorSampler.sample(serverLevel, this, source, settings, now);
            var last = turnSent.get(key);
            if (last != null && !sample.differsFrom(last.sample()) && now - last.gameTime() < ATTITUDE_HEARTBEAT_TICKS) {
                continue;
            }
            turnSent.put(key, new SentTurn(sample, now));
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingChunk(serverLevel,
                    new net.minecraft.world.level.ChunkPos(worldPosition),
                    com.radaeli.aeronauticsflybyinstruments.network.TurnCoordinatorDisplayPayload.of(worldPosition,
                            module.column(), module.row(), sample));
        }
        turnSent.keySet().removeIf(key -> instruments.stream()
                .noneMatch(module -> cellKey(module.column(), module.row()) == key));
    }

    // --- Altimeter Module and Vertical Speed Indicator ------------------------------------------

    private record SentAltitude(AltitudeModuleFeed.Sample sample, long gameTime) {}

    /**
     * Alert channel the table derives from its Altimeter Modules, for the lamps: severity 1 while a module's altitude
     * alert is approaching (the lamp blinks), 2 while it deviates (steady). Not GPWS and not heard by any buzzer.
     */
    public static final String ALT_ALERT_CHANNEL = LampIndication.ALT_ALERT_CHANNEL;

    /** Whether the altitude alert blinks now: 2 Hz, from the game time so the server and the clients agree. */
    private boolean altitudeBlinkOn() {
        return level == null || (level.getGameTime() / 5) % 2 == 0;
    }

    /** Settings of the Altimeter Module or Vertical Speed Indicator at this origin cell (a copy), or empty. */
    public java.util.Optional<AltitudeModuleData> altitudeModuleAt(int column, int row) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isAltitudeModule(found.type()));
        if (module.isEmpty()) return java.util.Optional.empty();
        var found = module.orElseThrow();
        return java.util.Optional.of(altitudeModules.computeIfAbsent(cellKey(found.column(), found.row()),
                ignored -> new AltitudeModuleData(AltitudeModuleData.Kind.ofType(found.type()))).copy());
    }

    public boolean setAltitudeReference(int column, int row, AltitudeModuleData.Reference reference) {
        return changeAltitudeModule(column, row, data -> {
            if (data.reference() == reference) return false;
            data.setReference(reference);
            return true;
        });
    }

    /** Sets the field elevation (a Y); false for a value out of range. */
    public boolean setAltitudeFieldElevation(int column, int row, int elevation) {
        if (!AltitudeModuleData.validAltitude(elevation)) return false;
        return changeAltitudeModule(column, row, data -> data.setFieldElevation(elevation));
    }

    /** Sets the altitude bug, in the module's reference; false for a value out of range. */
    public boolean setAltitudeSelected(int column, int row, int altitude) {
        if (!AltitudeModuleData.validAltitude(altitude)) return false;
        return changeAltitudeModule(column, row, data -> data.setSelectedAltitude(altitude));
    }

    public boolean setAltitudeAlert(int column, int row, boolean enabled) {
        return changeAltitudeModule(column, row, data -> {
            if (data.alertEnabled() == enabled) return false;
            data.setAlertEnabled(enabled);
            return true;
        });
    }

    public boolean setAltitudeUnit(int column, int row, AltitudeModuleData.Unit unit) {
        return changeAltitudeModule(column, row, data -> {
            if (data.unit() == unit) return false;
            data.setUnit(unit);
            return true;
        });
    }

    public boolean setAltitudeDisplayMode(int column, int row, AttitudeIndicatorData.DisplayMode mode) {
        return changeAltitudeModule(column, row, data -> {
            if (data.displayMode() == mode) return false;
            data.setDisplayMode(mode);
            return true;
        });
    }

    /** Applies a setting to the module at this origin cell; {@code change} says whether anything changed. */
    private boolean changeAltitudeModule(int column, int row, java.util.function.Predicate<AltitudeModuleData> change) {
        var module = grid.at(column, row).filter(found -> PanelCoordinates.isAltitudeModule(found.type()));
        if (module.isEmpty()) return false;
        var found = module.orElseThrow();
        var data = altitudeModules.computeIfAbsent(cellKey(found.column(), found.row()),
                ignored -> new AltitudeModuleData(AltitudeModuleData.Kind.ofType(found.type())));
        var before = data.copy();
        change.test(data);
        if (data.equals(before)) return true;
        setChanged();
        syncClient();
        altitudeSent.remove(cellKey(found.column(), found.row()));
        return true;
    }

    /** The feed of the Altimeter Module or VSI at this origin cell as of now; server only. */
    public AltitudeModuleFeed.Sample altitudeSample(int column, int row) {
        var data = altitudeModuleAt(column, row);
        if (data.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
            return AltitudeModuleFeed.Sample.DISCONNECTED;
        }
        var source = connectedSource(serverLevel, TablePanel.of(this));
        var sample = AltitudeModuleSampler.sample(serverLevel, this, source, data.get(), serverLevel.getGameTime());
        return sample.withAlert(altitudePhases.getOrDefault(cellKey(column, row), AltitudeAlert.Phase.OFF));
    }

    /** Highest alert severity of this table's Altimeter Modules on {@link #ALT_ALERT_CHANNEL} now (0 for none). */
    int altitudeAlertSeverity() {
        int severity = 0;
        for (var phase : altitudePhases.values()) severity = Math.max(severity, phase.severity());
        return severity;
    }

    /** Samples every Altimeter Module and VSI of this table and tells the players watching it what changed. */
    private void sampleAltitudeModules(ServerLevel serverLevel, long now) {
        var instruments = grid.modules().stream()
                .filter(module -> PanelCoordinates.isAltitudeModule(module.type())).toList();
        if (instruments.isEmpty()) {
            altitudeSent.clear();
            altitudeAlerts.clear();
            altitudePhases.clear();
            return;
        }
        if (Math.floorMod(now + worldPosition.asLong(), (long) ATTITUDE_SAMPLE_TICKS) != 0) return;
        var source = connectedSource(serverLevel, TablePanel.of(this));
        for (var module : instruments) {
            int key = cellKey(module.column(), module.row());
            var settings = altitudeModules.computeIfAbsent(key,
                    ignored -> new AltitudeModuleData(AltitudeModuleData.Kind.ofType(module.type())));
            var sample = AltitudeModuleSampler.sample(serverLevel, this, source, settings, now);
            if (PanelCoordinates.isAltimeter(module.type())) {
                var phase = altitudeAlerts.computeIfAbsent(key, ignored -> new AltitudeAlert())
                        .update(settings.alertEnabled(), sample.altitude(), settings.selectedAltitude());
                altitudePhases.put(key, phase);
                sample = sample.withAlert(phase);
            }
            var last = altitudeSent.get(key);
            if (last != null && !sample.differsFrom(last.sample()) && now - last.gameTime() < ATTITUDE_HEARTBEAT_TICKS) {
                continue;
            }
            altitudeSent.put(key, new SentAltitude(sample, now));
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingChunk(serverLevel,
                    new net.minecraft.world.level.ChunkPos(worldPosition),
                    com.radaeli.aeronauticsflybyinstruments.network.AltitudeDisplayPayload.of(worldPosition,
                            module.column(), module.row(), sample));
        }
        altitudeSent.keySet().removeIf(key -> instruments.stream()
                .noneMatch(module -> cellKey(module.column(), module.row()) == key));
        altitudeAlerts.keySet().removeIf(key -> instruments.stream()
                .noneMatch(module -> cellKey(module.column(), module.row()) == key));
        altitudePhases.keySet().removeIf(key -> instruments.stream()
                .noneMatch(module -> cellKey(module.column(), module.row()) == key));
    }

    /**
     * The panel's Selected Altitude dial: sets the altitude bug of every Altimeter Module on the panel, in each
     * module's own reference.
     */
    void applySelectedAltitudeDial(int dialValue) {
        int altitude = Math.clamp(dialValue, 0, AltitudeModuleData.DIAL_STEPS) * AltitudeModuleData.DIAL_STEP;
        for (var placed : TablePanel.of(this).modules()) {
            if (PanelCoordinates.isAltimeter(placed.module().type())) {
                placed.owner().setAltitudeSelected(placed.module().column(), placed.module().row(), altitude);
            }
        }
    }

    public record FmsModuleAt(int column, int row, FmsModuleData data) {}

    public java.util.List<FmsModuleAt> fmsModules() {
        return grid.modules().stream().filter(module -> module.type().equals("fms"))
                .map(module -> new FmsModuleAt(module.column(), module.row(),
                        fmsModules.computeIfAbsent(cellKey(module.column(), module.row()), ignored -> new FmsModuleData()).copy()))
                .toList();
    }

    public java.util.Optional<FmsModuleAt> findFmsById(java.util.UUID id) {
        return fmsModules().stream().filter(module -> module.data().id().equals(id)).findFirst();
    }

    public java.util.Optional<FmsModuleAt> fmsAt(int column, int row) {
        var module = grid.at(column, row).filter(found -> found.type().equals("fms"));
        if (module.isEmpty()) return java.util.Optional.empty();
        var found = module.orElseThrow();
        FmsModuleData data = fmsModules.computeIfAbsent(cellKey(found.column(), found.row()), ignored -> new FmsModuleData());
        return java.util.Optional.of(new FmsModuleAt(found.column(), found.row(), data.copy()));
    }

    public boolean replaceFmsIdentity(int column, int row, java.util.UUID id) {
        FmsModuleData data = fmsModules.get(cellKey(column, row));
        if (data == null || id == null) return false;
        data.replaceIdentity(id);
        setChanged();
        syncClient();
        return true;
    }

    public boolean addFmsWaypoint(int column, int row, String name, double x, double y, double z) {
        FmsModuleData data = mutableFmsAt(column, row);
        if (data == null) return false;
        try {
            var waypoint = new FmsWaypoint(java.util.UUID.randomUUID(), name,
                    level.dimension().location().toString(), x, y, z);
            if (!data.add(waypoint)) return false;
            fmsChanged(column, row, "created", waypoint);
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    public boolean updateFmsWaypoint(int column, int row, java.util.UUID id, String name,
                                     double x, double y, double z) {
        FmsModuleData data = mutableFmsAt(column, row);
        if (data == null || id == null) return false;
        var previous = data.find(id).orElse(null);
        if (previous == null) return false;
        try {
            var updated = new FmsWaypoint(id, name, previous.dimension(), x, y, z);
            if (!data.update(updated)) return false;
            fmsChanged(column, row, "updated", updated);
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    public boolean deleteFmsWaypoint(int column, int row, java.util.UUID id) {
        FmsModuleData data = mutableFmsAt(column, row);
        if (data == null || id == null) return false;
        var deleted = data.find(id).orElse(null);
        if (!data.delete(id)) return false;
        fmsChanged(column, row, "deleted", deleted);
        return true;
    }

    public boolean selectFmsWaypoint(int column, int row, java.util.UUID id) {
        FmsModuleData data = mutableFmsAt(column, row);
        if (data == null) return false;
        // Direct-to: the course starts where the aircraft is now (server only; the world position of the FMS).
        boolean selected = id == null || !(level instanceof ServerLevel)
                ? data.select(id)
                : data.select(id, courseOriginX(column, row), courseOriginZ(column, row));
        if (!selected) return false;
        fmsChanged(column, row, id == null ? "cleared" : "selected", data.selectedWaypoint().orElse(null));
        return true;
    }

    /**
     * Gives a destination selected without a course (a save from before courses) the direct-to course from where the
     * aircraft is now, so the Navigation Display can show it without a new select. Server only; no peripheral event,
     * since the destination itself did not change. True when it captured one.
     */
    public boolean captureMissingFmsCourse(int column, int row) {
        if (!(level instanceof ServerLevel)) return false;
        FmsModuleData data = mutableFmsAt(column, row);
        if (data == null || !data.captureMissingCourse(courseOriginX(column, row), courseOriginZ(column, row))) {
            return false;
        }
        setChanged();
        syncClient();
        return true;
    }

    private double courseOriginX(int column, int row) {
        var module = grid.at(column, row).orElse(null);
        return module == null ? Double.NaN : FmsMountedPose.ofWorld(this, module).position().x;
    }

    private double courseOriginZ(int column, int row) {
        var module = grid.at(column, row).orElse(null);
        return module == null ? Double.NaN : FmsMountedPose.ofWorld(this, module).position().z;
    }

    /** Screen preference only: waypoints and signals do not change, so no peripheral event. */
    public boolean setFmsRelativeBearing(int column, int row, boolean relative) {
        FmsModuleData data = mutableFmsAt(column, row);
        if (data == null || !data.setRelativeBearing(relative)) return false;
        setChanged();
        syncClient();
        return true;
    }

    /** Nose of the aircraft as told by a connected Reference Unit, in the aircraft's frame, or null. */
    public Direction aircraftNose() { return aircraftNose; }

    void setAircraftNose(Direction nose) {
        if (aircraftNose == nose) return;
        aircraftNose = nose;
        syncClient();
    }

    /** Destination selected on the FMS at this origin cell (synced to clients), or null; no copy. */
    public FmsWaypoint fmsTarget(int column, int row) {
        FmsModuleData data = fmsModules.get(cellKey(column, row));
        return data == null ? null : data.selectedWaypoint().orElse(null);
    }

    private FmsModuleData mutableFmsAt(int column, int row) {
        var module = grid.at(column, row).filter(found -> found.type().equals("fms"));
        if (module.isEmpty() || level == null) return null;
        var found = module.orElseThrow();
        return fmsModules.computeIfAbsent(cellKey(found.column(), found.row()), ignored -> new FmsModuleData());
    }

    private void fmsChanged(int column, int row, String action, FmsWaypoint waypoint) {
        var module = grid.at(column, row).orElseThrow();
        setChanged();
        sampleFmsSignals(true);
        syncClient();
        boolean selected = waypoint != null && fmsAt(column, row)
                .flatMap(found -> found.data().selectedWaypointId())
                .filter(waypoint.id()::equals).isPresent();
        peripheral.events().fmsWaypointChanged(action, module, waypoint, selected);
    }

    public FmsSignalSnapshot fmsSignals(int column, int row) {
        var data = fmsAt(column, row).map(FmsModuleAt::data).orElse(null);
        return data == null ? null : FmsSignalLogic.sample(data, dimensionId(), FmsLocation.forBlockEntity(this),
                level == null ? 0 : level.getGameTime());
    }

    @Override
    public java.util.List<AvionicsDataChannel<?>> avionicsSignals() {
        java.util.List<AvionicsDataChannel<?>> channels = new java.util.ArrayList<>();
        for (var module : fmsModules()) {
            var snapshot = fmsSignals.get(module.data().id());
            if (snapshot == null) snapshot = FmsSignalLogic.sample(module.data(), dimensionId(),
                    FmsLocation.forBlockEntity(this), level == null ? 0 : level.getGameTime());
            var metadata = Map.<String, Object>of("module_column", module.column() + 1,
                    "module_row", module.row() + 1);
            channels.add(new AvionicsDataChannel<>(FmsSignalSnapshot.WAYPOINT_SELECTED,
                    snapshot.waypointSelected(), metadata));
            channels.add(new AvionicsDataChannel<>(FmsSignalSnapshot.DISTANCE_TO_WAYPOINT,
                    snapshot.distanceToWaypoint(), metadata));
        }
        return java.util.List.copyOf(channels);
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, ModularTableBlockEntity table) {
        int interval = ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get();
        long now = level.getGameTime();
        if (table.lastFmsSignalUpdate == Long.MIN_VALUE || now - table.lastFmsSignalUpdate >= interval) {
            table.lastFmsSignalUpdate = now;
            if (table.grid.modules().stream().anyMatch(module -> module.type().equals("fms"))) {
                table.sampleFmsSignals(true);
                var network = connectedSource(level, TablePanel.of(table));
                table.setAircraftNose(AttitudeIndicatorSampler.nose(level, table, network.position(),
                        network.topology(), now));
            }
        }
        table.sampleAttitudeIndicators(level, now);
        table.sampleNavDisplays(level, now);
        table.sampleAltitudeModules(level, now);
        table.sampleTurnCoordinators(level, now);
        table.sampleGauges(level, now, false);
        table.tickInputModules(now);
        table.moduleCommands.tick(now);
        table.showCommands();
        var panel = TablePanel.of(table);
        if (table == panel.leader()) EicasPanel.tick(panel);
        table.sampleEicas(level, now);
        PanelTiltControl.tick(level, table, panel, now);
        panel.tickAlerts(table, now, interval, () -> sampleGpwsAlerts(level, panel),
                (owner, module, severity) -> PanelAudio.play(level, owner, module, severity, module.buzzerVolume()));
        int version = TablePanel.version(level);
        if (table.footprintVersion != version) {
            table.footprintVersion = version;
            table.dropUnsupportedModules(level);
        }
        int light = emittedLight(table.brightestLampIntensity(), ModConfig.LAMP_LIGHT_LEVEL.get());
        if (state.hasProperty(ModularTableBaseBlock.LIGHT) && state.getValue(ModularTableBaseBlock.LIGHT) != light) {
            level.setBlock(pos, state.setValue(ModularTableBaseBlock.LIGHT, light), Block.UPDATE_CLIENTS);
        }
    }

    public int brightestLampIntensity() {
        return grid.modules().stream().filter(ModularTableBlockEntity::isLampModule)
                .mapToInt(this::lampSteadyIntensity).max().orElse(0);
    }

    /** Scales a lamp intensity (0-15) to the configured block light ceiling. */
    public static int emittedLight(int intensity, int ceiling) {
        return Math.round(intensity * ceiling / 15.0f);
    }

    /** The cable network a panel is read from: where it was discovered and what it holds. */
    public record NetworkSource(BlockPos position, com.radaeli.aeronauticsflybyinstruments.avionics.NetworkSnapshot topology) {}

    /**
     * A cable on any joined table feeds the whole panel: the leader's network, or else the first member's that is
     * complete. When none is, the leader's incomplete network stands (its status is what the panel reports).
     */
    public static NetworkSource connectedSource(ServerLevel serverLevel, TablePanel panel) {
        return pickSource(panel, position -> AvionicsNetworkManager.snapshot(serverLevel, position));
    }

    /** {@link #connectedSource} over any way of asking for a table's network (tests swap it). */
    static NetworkSource pickSource(TablePanel panel,
            java.util.function.Function<BlockPos, com.radaeli.aeronauticsflybyinstruments.avionics.NetworkSnapshot> snapshots) {
        var leader = panel.leader();
        BlockPos source = leader.worldPosition;
        var topology = snapshots.apply(source);
        for (var member : panel.members()) {
            if (topology.status() == NetworkStatus.CONNECTED) break;
            if (member == leader) continue;
            var candidate = snapshots.apply(member.worldPosition);
            if (candidate.status() == NetworkStatus.CONNECTED) {
                topology = candidate;
                source = member.worldPosition;
            }
        }
        return new NetworkSource(source, topology);
    }

    /**
     * Run by the panel leader for every joined table: a cable on any of them feeds the whole
     * panel, and mute clears on all of them together.
     */
    private static void sampleGpwsAlerts(ServerLevel serverLevel, TablePanel panel) {
        var members = panel.members();
        if (members.stream().noneMatch(member -> member.grid.modules().stream()
                .anyMatch(module -> isLampModule(module) || module.type().equals("buzzer")
                        || module.type().equals(AURAL_WARNING)))) return;
        var leader = panel.leader();
        var network = connectedSource(serverLevel, panel);
        BlockPos source = network.position();
        var topology = network.topology();
        Map<String, Integer> updated = new HashMap<>();
        java.util.TreeSet<String> labels = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        boolean foundGpws = false;
        if (topology.status() == NetworkStatus.CONNECTED) {
            for (AvionicsNetworkManager.ConnectedSignal signal :
                    AvionicsNetworkManager.connectedSignals(serverLevel, source)) {
                String channel = signal.channel().name();
                boolean gpws = channel.startsWith("gpws.");
                boolean system = channel.startsWith(com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.PREFIX);
                boolean mode = channel.equals(LampIndication.LOW_ALTITUDE_CHANNEL);
                if (!gpws && !system && !mode) continue;
                if (gpws) foundGpws = true;
                String probePrefix = com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.PROBE_PREFIX;
                if (channel.startsWith(probePrefix)) labels.add(channel.substring(probePrefix.length()));
                var reading = signal.channel().reading();
                if (reading.status() != ReadingStatus.VALID || reading.value().isEmpty()) continue;
                int severity = reading.value().filter(Integer.class::isInstance).map(Integer.class::cast).orElse(0);
                updated.merge(alertKey(channel), severity, Math::max);
            }
        }
        // The altitude alert comes from the panel's own Altimeter Modules, not from the cable: no computer needed.
        int altitudeAlert = members.stream().mapToInt(ModularTableBlockEntity::altitudeAlertSeverity).max().orElse(0);
        if (altitudeAlert > 0) updated.put(ALT_ALERT_CHANNEL, altitudeAlert);
        updated.put(LampIndication.ALL_CHANNEL, Math.max(updated.getOrDefault("gpws.any", 0),
                updated.getOrDefault(com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.ANY, 0)));
        var probeLabels = java.util.List.copyOf(labels);
        Map<String, Integer> nowActive = new HashMap<>();
        for (var member : members) {
            member.probeLabels = probeLabels;
            member.applyGpws(Map.copyOf(updated), topology.status(), foundGpws, nowActive);
        }
        boolean muted = members.stream().anyMatch(ModularTableBlockEntity::muted);
        if (leader.silence.update(nowActive, muted, serverLevel.getGameTime())) panel.setMuted(false);
    }

    /** Takes the panel's GPWS reading and adds this table's sounding buzzers to {@code nowActive}. */
    private void applyGpws(Map<String, Integer> severities, NetworkStatus status, boolean foundGpws,
                           Map<String, Integer> nowActive) {
        boolean changed = !severities.equals(gpwsSeverities) || alertNetworkStatus != status
                || gpwsAvailable != foundGpws;
        gpwsSeverities = severities;
        alertNetworkStatus = status;
        gpwsAvailable = foundGpws;
        for (PanelGrid.Module module : grid.modules()) {
            if (module.type().equals(AURAL_WARNING)) {
                // A voice keeps and loses the silence as a buzzer does.
                String moduleKey = worldPosition.asLong() + ":" + module.column() + "," + module.row() + "|";
                gpwsSeverities.forEach((channel, severity) -> {
                    if (severity >= 1 && spokenAlert(channel)) nowActive.put(moduleKey + channel, severity);
                });
                continue;
            }
            if (module.type().equals("buzzer") && commandedOn(module) != null) {
                // One a flow sounds is silenced like an alert, and may sound again after it has stopped.
                if (commandedOn(module)) nowActive.put(worldPosition.asLong() + ":" + module.column() + ","
                        + module.row() + "|flow", moduleSeverity(module));
                continue;
            }
            if (module.outputSource().equals("gpws") && module.type().equals("buzzer")
                    && isModuleActive(module)) {
                String moduleKey = worldPosition.asLong() + ":" + module.column() + "," + module.row() + "|";
                if (isAggregate(module.alertChannel())) {
                    // Each alert behind an "any" counts on its own, so a new one sounds even while another holds.
                    gpwsSeverities.forEach((channel, severity) -> {
                        if (!isAggregate(channel) && covers(module.alertChannel(), channel)
                                && severity >= module.minimumSeverity())
                            nowActive.put(moduleKey + channel, severity);
                    });
                } else {
                    nowActive.put(moduleKey + alertKey(module.alertChannel()), moduleSeverity(module));
                }
            }
        }
        if (changed) {
            syncClient();
            peripheral.events().alertOutputsChanged();
        }
    }

    /** Alert channels an Aural Warning Module speaks or chimes for: every single GPWS function but INOP, and systems. */
    static boolean spokenAlert(String channel) {
        if (isAggregate(channel) || channel.equals(INOP_CHANNEL)) return false;
        return channel.startsWith("gpws.") || channel.startsWith(
                com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.PREFIX)
                && !channel.startsWith(com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.PROBE_PREFIX);
    }

    /** An "any" channel: GPWS, systems or both. */
    static boolean isAggregate(String channel) {
        return channel.equals("gpws.any") || channel.equals(LampIndication.ALL_CHANNEL)
                || channel.equals(com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.ANY);
    }

    /**
     * Whether an aggregate takes in one alert channel. Probe labels are left out of the systems groups: they are
     * already in Low Fluid or Low Energy, and counting both would sound one tank twice.
     */
    static boolean covers(String aggregate, String channel) {
        String system = com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.PREFIX;
        boolean probe = channel.startsWith(com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel.PROBE_PREFIX);
        boolean gpws = channel.startsWith("gpws.");
        boolean systems = channel.startsWith(system) && !probe;
        return switch (aggregate) {
            case "gpws.any" -> gpws;
            case LampIndication.ALL_CHANNEL -> gpws || systems;
            default -> systems;
        };
    }

    /** Pops modules whose footprint lost a table under it (a safety net behind onRemove). */
    private void dropUnsupportedModules(ServerLevel serverLevel) {
        for (var module : grid.modules()) {
            if (!PanelGrid.spans(module) || TablePanel.supported(this, module)) continue;
            var stack = removeModuleStack(module.column(), module.row());
            if (!stack.isEmpty()) Block.popResource(serverLevel, worldPosition, stack);
        }
    }

    boolean testingPanel(long now) { return testPanelUntil > now; }

    void expirePanelTest(long now) {
        if (now >= testPanelUntil && testPanelUntil != 0) {
            testPanelUntil = 0;
            syncClient();
            peripheral.events().panelStateChanged("test", false);
            peripheral.events().alertOutputsChanged();
        }
    }

    private void sampleFmsSignals(boolean publish) {
        if (level == null || level.isClientSide) return;
        String dimension = dimensionId();
        var position = FmsLocation.forBlockEntity(this);
        long now = level.getGameTime();
        for (var module : fmsModules()) {
            FmsSignalSnapshot updated = FmsSignalLogic.sample(module.data(), dimension, position, now);
            FmsSignalSnapshot previous = fmsSignals.put(module.data().id(), updated);
            if (publish && !FmsSignalLogic.sameValues(previous, updated)) {
                peripheral.events().fmsSignalChanged(module, previous, updated);
            }
        }
        if (publish) {
            var liveIds = fmsModules().stream().map(module -> module.data().id()).collect(java.util.stream.Collectors.toSet());
            fmsSignals.keySet().removeIf(id -> !liveIds.contains(id));
        }
    }

    String dimensionId() {
        return level == null ? "" : level.dimension().location().toString();
    }

    private void syncClient() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public ItemStack moduleStack(PanelGrid.Module module) {
        if (!module.type().equals("fms")) {
            var plain = com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock.itemStack(module);
            // The layout of a screen goes with the tile that holds it.
            var layout = PanelCoordinates.isEicasTile(module.type())
                    ? eicasScreens.get(cellKey(module.column(), module.row())) : null;
            if (layout != null && layout.hasContent()) plain.set(ModBlocks.EICAS_LAYOUT.get(), layout.save());
            return plain;
        }
        ItemStack stack = new ItemStack(ModBlocks.FMS_MODULE.get());
        var data = fmsModules.get(cellKey(module.column(), module.row()));
        if (data != null) FmsModuleItem.store(stack, data);
        ModuleVariantStacks.write(stack, module.variant());
        return stack;
    }

    public java.util.List<ItemStack> moduleStacks() {
        return grid.modules().stream().map(this::moduleStack).toList();
    }

    public ItemStack removeModuleStack(int column, int row) {
        var module = grid.at(column, row);
        if (module.isEmpty()) return ItemStack.EMPTY;
        ItemStack stack = moduleStack(module.get());
        if (!removeModuleInternal(column, row)) return ItemStack.EMPTY;
        return stack;
    }

    public boolean removeModule(int column, int row) {
        return removeModuleInternal(column, row);
    }

    private boolean removeModuleInternal(int column, int row) {
        var removed = grid.removeAt(column, row);
        removed.ifPresent(module -> {
            installationTokens.remove(cellKey(module.column(), module.row()));
            // Keys are per cell of this table; cells past it would alias other keys.
            for (int y = module.row(); y < Math.min(PanelGrid.SIZE, module.row() + module.height()); y++) {
                for (int x = module.column(); x < Math.min(PanelGrid.SIZE, module.column() + module.width()); x++) {
                    lampTestIntensities.remove(cellKey(x, y));
                }
            }
            if (module.type().equals("fms")) {
                var data = fmsModules.remove(cellKey(module.column(), module.row()));
                if (data != null) fmsSignals.remove(data.id());
            }
            if (PanelCoordinates.isAttitudeIndicator(module.type())) {
                attitudeModules.remove(cellKey(module.column(), module.row()));
                attitudeSent.remove(cellKey(module.column(), module.row()));
            }
            if (PanelCoordinates.isNavDisplay(module.type())) {
                navModules.remove(cellKey(module.column(), module.row()));
                navSent.remove(cellKey(module.column(), module.row()));
            }
            deviceIds.remove(cellKey(module.column(), module.row()));
            moduleCommands.clear(cellKey(module.column(), module.row()));
            if (module.type().equals(AURAL_WARNING)) auralModules.remove(cellKey(module.column(), module.row()));
            if (PanelCoordinates.isAltitudeModule(module.type())) {
                altitudeModules.remove(cellKey(module.column(), module.row()));
                altitudeSent.remove(cellKey(module.column(), module.row()));
                altitudeAlerts.remove(cellKey(module.column(), module.row()));
                altitudePhases.remove(cellKey(module.column(), module.row()));
            }
            if (PanelCoordinates.isTurnCoordinator(module.type())) {
                turnModules.remove(cellKey(module.column(), module.row()));
                turnSent.remove(cellKey(module.column(), module.row()));
            }
            if (module.type().equals(GAUGE)) {
                gaugeSources.remove(cellKey(module.column(), module.row()));
                gaugeDisplays.remove(cellKey(module.column(), module.row()));
            }
            if (PanelCoordinates.isEicasTile(module.type())) {
                eicasScreens.remove(cellKey(module.column(), module.row()));
                eicasRevisions.remove(cellKey(module.column(), module.row()));
                eicasSent.remove(cellKey(module.column(), module.row()));
            }
            if (isLampModule(module)) {
                lampLinkData.remove(cellKey(module.column(), module.row()));
                lampLinkPowers.remove(cellKey(module.column(), module.row()));
                luaLampStates.remove(cellKey(module.column(), module.row()));
            }
            if (PanelInputData.isInputType(module.type())) {
                inputModules.remove(cellKey(module.column(), module.row()));
                buttonPressedUntil.remove(cellKey(module.column(), module.row()));
            }
            changed("removed", module);
        });
        return removed.isPresent();
    }

    private void changed(String action, PanelGrid.Module module) {
        moduleRevision++;
        refreshLinkBridge();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            peripheral.events().moduleChanged(action, module);
            if (isLampModule(module) || module.type().equals("buzzer")) peripheral.events().alertOutputsChanged();
        }
    }

    private Map<Integer, Integer> outputLevels() {
        Map<Integer, Integer> outputs = new HashMap<>();
        for (PanelGrid.Module module : grid.modules()) {
            if (isLampModule(module) || module.type().equals("buzzer"))
                outputs.put(cellKey(module.column(), module.row()), moduleSeverity(module));
        }
        return outputs;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        var list = new ListTag();
        for (var module : grid.modules()) {
            var entry = new CompoundTag();
            entry.putString("Type", module.type());
            entry.putInt("Column", module.column());
            entry.putInt("Row", module.row());
            entry.putInt("Width", module.width());
            entry.putInt("Height", module.height());
            entry.putString("Channel", module.channel());
            entry.putDouble("Threshold", module.threshold());
            entry.putString("OutputSource", module.outputSource());
            entry.putString("AlertChannel", module.alertChannel());
            entry.putInt("MinimumSeverity", module.minimumSeverity());
            entry.putInt("BuzzerVolume", module.buzzerVolume());
            entry.putString("View", module.view().getName());
            entry.putInt("Rotation", module.rotation());
            // Only a look other than the default is written, so old readers and plain saves stay identical.
            if (!ModuleVariants.isDefault(module.variant())) entry.putString("Variant", module.variant());
            UUID deviceId = deviceIds.get(cellKey(module.column(), module.row()));
            if (deviceId != null && !syncingToClients) entry.putUUID("DeviceId", deviceId);
            if (module.type().equals("fms")) {
                var data = fmsModules.get(cellKey(module.column(), module.row()));
                if (data != null) entry.put("FmsData", data.save());
            }
            if (PanelCoordinates.isAttitudeIndicator(module.type())) {
                var data = attitudeModules.get(cellKey(module.column(), module.row()));
                if (data != null) entry.put("AttitudeData", data.save());
            }
            if (PanelCoordinates.isNavDisplay(module.type())) {
                var data = navModules.get(cellKey(module.column(), module.row()));
                if (data != null) entry.put("NavData", data.save());
            }
            if (module.type().equals(AURAL_WARNING)) {
                var data = auralModules.get(cellKey(module.column(), module.row()));
                if (data != null) entry.put("AuralData", data.save());
            }
            if (PanelCoordinates.isAltitudeModule(module.type())) {
                var data = altitudeModules.get(cellKey(module.column(), module.row()));
                if (data != null) entry.put("AltitudeData", data.save());
            }
            if (PanelCoordinates.isTurnCoordinator(module.type())) {
                var data = turnModules.get(cellKey(module.column(), module.row()));
                if (data != null) entry.put("TurnData", data.save());
            }
            if (module.type().equals(GAUGE)) {
                String source = gaugeSources.get(cellKey(module.column(), module.row()));
                if (source != null) entry.putString("GaugeSource", source);
            }
            if (isLampModule(module)) {
                var link = lampLinkData.get(cellKey(module.column(), module.row()));
                if (link != null) entry.put("LampLinkData", link.save(registries));
                var lua = luaLampStates.get(cellKey(module.column(), module.row()));
                if (lua != null) entry.put("LuaLampData", lua.save());
            }
            if (PanelInputData.isInputType(module.type())) {
                var input = inputModules.get(cellKey(module.column(), module.row()));
                if (input != null) entry.put("InputData", input.save(registries));
            }
            list.add(entry);
        }
        tag.put("Modules", list);
        if (!eicasScreens.isEmpty()) {
            var screens = new ListTag();
            eicasScreens.forEach((cell, data) -> {
                var entry = new CompoundTag();
                entry.putInt("Cell", cell);
                // The layout stays off the update tag: the clients ask for it when the revision moves.
                if (syncingToClients) entry.putInt("Revision", data.revision()); else entry.put("Data", data.save());
                screens.add(entry);
            });
            tag.put("EicasScreens", screens);
        }
        copycat.save(tag, registries);
        var signals = new CompoundTag();
        testSignals.forEach(signals::putDouble);
        tag.put("TestSignals", signals);
        tiltState.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        moduleRevision++;
        var loadedCopycat = CopycatTableData.load(tag, registries);
        boolean copycatChanged = !loadedCopycat.equals(copycat);
        copycat = loadedCopycat;
        if (copycatChanged && level != null && level.isClientSide) refreshCopycatLook();
        grid = new PanelGrid();
        installationTokens.clear();
        deviceIds.clear();
        if (level != null && level.isClientSide) moduleCommands.load(tag.getList("Commanded", Tag.TAG_COMPOUND));
        fmsModules.clear();
        attitudeModules.clear();
        navModules.clear();
        auralModules.clear();
        altitudeModules.clear();
        turnModules.clear();
        gaugeSources.clear();
        lampLinkData.clear();
        lampLinkPowers.clear();
        luaLampStates.clear();
        inputModules.clear();
        buttonPressedUntil.clear();
        fmsSignals.clear();
        aircraftNose = Direction.byName(tag.getString("AircraftNose"));
        var list = tag.getList("Modules", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            var entry = list.getCompound(i);
            // Only registered module types and their real footprints may be restored.
            var type = entry.getString("Type");
            int width = entry.getInt("Width");
            int height = entry.getInt("Height");
            boolean validLamp = type.equals("lamp") && width == 1 && height == 1;
            boolean validLamp2x1 = type.equals("lamp_2x1")
                    && (width == 2 && height == 1 || width == 1 && height == 2);
            boolean validBuzzer = type.equals("buzzer") && width == 1 && height == 1;
            boolean validFms = type.equals("fms")
                    && (width == 2 && (height == 3 || height == 2) || width == 3 && height == 2);
            boolean validAttitude = type.equals(PanelCoordinates.ATTITUDE_INDICATOR) && width == 2 && height == 2
                    || type.equals(PanelCoordinates.ATTITUDE_INDICATOR_3X3) && width == 3 && height == 3;
            boolean validNav = type.equals(PanelCoordinates.NAVIGATION_DISPLAY) && width == 2 && height == 2
                    || type.equals(PanelCoordinates.NAVIGATION_DISPLAY_3X3) && width == 3 && height == 3;
            boolean validInput = PanelInputData.isInputType(type) && width == 1 && height == 1;
            boolean validGauge = type.equals(GAUGE) && (width == 2 && height == 1 || width == 1 && height == 2);
            boolean validAural = type.equals(AURAL_WARNING) && width == 1 && height == 1;
            boolean validEicas = PanelCoordinates.isEicasTile(type) && width == 1 && height == 1;
            var altitudeSize = ModuleRotation.baseSize(type);
            boolean validAltitude = PanelCoordinates.isAltitudeModule(type)
                    && (width == altitudeSize.width() && height == altitudeSize.height()
                    || width == altitudeSize.height() && height == altitudeSize.width());
            var turnSize = ModuleRotation.baseSize(type);
            boolean validTurn = PanelCoordinates.isTurnCoordinator(type)
                    && (width == turnSize.width() && height == turnSize.height()
                    || width == turnSize.height() && height == turnSize.width());
            if (validLamp || validLamp2x1 || validBuzzer || validFms || validAttitude || validNav || validInput
                    || validGauge || validAural || validAltitude || validTurn || validEicas) {
                String channel = entry.contains("Channel", Tag.TAG_STRING) ? entry.getString("Channel") : "test";
                double threshold = entry.contains("Threshold", Tag.TAG_DOUBLE) ? entry.getDouble("Threshold") : 0.5;
                String outputSource = entry.contains("OutputSource", Tag.TAG_STRING)
                        ? entry.getString("OutputSource") : "test";
                String alertChannel = entry.contains("AlertChannel", Tag.TAG_STRING)
                        ? entry.getString("AlertChannel") : "gpws.any";
                int minimumSeverity = entry.contains("MinimumSeverity", Tag.TAG_INT)
                        ? entry.getInt("MinimumSeverity") : 2;
                int buzzerVolume = entry.contains("BuzzerVolume", Tag.TAG_INT)
                        ? entry.getInt("BuzzerVolume") : 100;
                // Saves from before the attitude indicator turned had no view: they keep the old north view.
                Direction view = Direction.byName(entry.getString("View"));
                if (view == null || !view.getAxis().isHorizontal()) view = Direction.NORTH;
                // Saves from before modules could be turned keep the look their footprint implies.
                int rotation = entry.contains("Rotation", Tag.TAG_INT)
                        ? ModuleRotation.reconcile(type, width, height, entry.getInt("Rotation"))
                        : ModuleRotation.implied(type, width, height);
                // Saves from before variants have none; one the type no longer offers falls back to the default.
                String variant = ModuleVariants.resolve(type, entry.getString("Variant"));
                if (!channel.isBlank() && channel.length() <= 64 && Double.isFinite(threshold)
                        && (outputSource.equals("test") || outputSource.equals("gpws")
                            || (!validBuzzer && (outputSource.equals(LampIndication.SOURCE_REDSTONE_LINK)
                                || outputSource.equals(LampIndication.SOURCE_LUA))))
                        && !alertChannel.isBlank() && alertChannel.length() <= 64
                        && minimumSeverity >= 1 && minimumSeverity <= 3 && buzzerVolume >= 0 && buzzerVolume <= 100) {
                    int column = entry.getInt("Column");
                    int row = entry.getInt("Row");
                    // Spanning footprints restore as saved; serverTick drops them if a table is gone.
                    boolean restored = grid.placeAnchored(new PanelGrid.Module(type, column, row, width, height,
                            channel, threshold, outputSource, alertChannel, minimumSeverity, buzzerVolume, view,
                            rotation, variant));
                    if (restored && entry.hasUUID("DeviceId")) deviceIds.put(cellKey(column, row), entry.getUUID("DeviceId"));
                    if (restored && validFms) {
                        fmsModules.put(cellKey(column, row), entry.contains("FmsData", Tag.TAG_COMPOUND)
                                ? FmsModuleData.load(entry.getCompound("FmsData")) : new FmsModuleData());
                    } else if (restored && validAttitude && entry.contains("AttitudeData", Tag.TAG_COMPOUND)) {
                        attitudeModules.put(cellKey(column, row),
                                AttitudeIndicatorData.load(entry.getCompound("AttitudeData")));
                    } else if (restored && validNav && entry.contains("NavData", Tag.TAG_COMPOUND)) {
                        navModules.put(cellKey(column, row), NavDisplayData.load(entry.getCompound("NavData")));
                    } else if (restored && (validLamp || validLamp2x1)) {
                        if (entry.contains("LampLinkData", Tag.TAG_COMPOUND)) {
                            lampLinkData.put(cellKey(column, row),
                                    LampLinkData.load(entry.getCompound("LampLinkData"), registries));
                        }
                        if (entry.contains("LuaLampData", Tag.TAG_COMPOUND)) {
                            luaLampStates.put(cellKey(column, row),
                                    LuaLampState.load(entry.getCompound("LuaLampData")));
                        }
                    } else if (restored && validAural && entry.contains("AuralData", Tag.TAG_COMPOUND)) {
                        auralModules.put(cellKey(column, row), AuralWarningData.load(entry.getCompound("AuralData")));
                    } else if (restored && validAltitude && entry.contains("AltitudeData", Tag.TAG_COMPOUND)) {
                        altitudeModules.put(cellKey(column, row), AltitudeModuleData.load(
                                entry.getCompound("AltitudeData"), AltitudeModuleData.Kind.ofType(type)));
                    } else if (restored && validTurn && entry.contains("TurnData", Tag.TAG_COMPOUND)) {
                        turnModules.put(cellKey(column, row), TurnCoordinatorData.load(entry.getCompound("TurnData")));
                    } else if (restored && validGauge) {
                        String source = entry.getString("GaugeSource");
                        if (!source.isEmpty() && GaugeModuleLogic.validKey(source)) {
                            gaugeSources.put(cellKey(column, row), source);
                        }
                    } else if (restored && validInput) {
                        inputModules.put(cellKey(column, row), entry.contains("InputData", Tag.TAG_COMPOUND)
                                ? PanelInputData.load(entry.getCompound("InputData"), registries) : new PanelInputData());
                    }
                }
            }
        }
        eicasScreens.clear();
        eicasRevisions.clear();
        var savedScreens = tag.getList("EicasScreens", Tag.TAG_COMPOUND);
        for (int i = 0; i < savedScreens.size(); i++) {
            var entry = savedScreens.getCompound(i);
            int cell = entry.getInt("Cell");
            if (cell < 0 || cell >= PanelGrid.SIZE * PanelGrid.SIZE) continue;
            int column = cell % PanelGrid.SIZE, row = cell / PanelGrid.SIZE;
            if (grid.at(column, row).filter(found -> PanelCoordinates.isEicasTile(found.type())
                    && found.column() == column && found.row() == row).isEmpty()) continue;
            if (entry.contains("Data", Tag.TAG_COMPOUND)) {
                eicasScreens.put(cell, EicasScreenData.load(entry.getCompound("Data"), EicasPanel.limits()));
            } else if (entry.contains("Revision", Tag.TAG_INT)) {
                eicasRevisions.put(cell, entry.getInt("Revision"));
            }
        }
        // Restore every saved module before growing legacy footprints, so an FMS
        // cannot consume cells belonging to a module later in the saved list.
        for (var module : grid.modules()) {
            if (!module.type().equals("fms") || module.width() != 2 || module.height() != 2) continue;
            grid.removeAt(module.column(), module.row());
            int height = grid.canFit(module.column(), module.row(), 2, 3) ? 3 : 2;
            grid.place(new PanelGrid.Module(module.type(), module.column(), module.row(), 2, height,
                    module.channel(), module.threshold(), module.outputSource(), module.alertChannel(),
                    module.minimumSeverity(), module.buzzerVolume(), module.view(), module.rotation(),
                    module.variant()));
        }
        testSignals.clear();
        if (tag.contains("TestSignals", Tag.TAG_COMPOUND)) {
            var signals = tag.getCompound("TestSignals");
            for (String channel : signals.getAllKeys()) {
                double value = signals.getDouble(channel);
                if (!channel.isBlank() && channel.length() <= 64 && Double.isFinite(value)) testSignals.put(channel, value);
            }
        }
        lampTestIntensities.clear();
        if (tag.contains("LampTestIntensities", Tag.TAG_LIST)) {
            var overrides = tag.getList("LampTestIntensities", Tag.TAG_COMPOUND);
            for (int i = 0; i < overrides.size(); i++) {
                var entry = overrides.getCompound(i);
                int column = entry.getInt("Column");
                int row = entry.getInt("Row");
                int intensity = entry.getInt("Level");
                if (column >= 0 && column < PanelGrid.SIZE && row >= 0 && row < PanelGrid.SIZE
                        && intensity >= 0 && intensity <= 15
                        && grid.at(column, row).filter(ModularTableBlockEntity::isLampModule).isPresent()) {
                    lampTestIntensities.put(cellKey(column, row), intensity);
                }
            }
        }
        if (tag.contains("AlertSeverities", Tag.TAG_COMPOUND)) {
            var alerts = tag.getCompound("AlertSeverities");
            Map<String, Integer> severities = new HashMap<>();
            for (String channel : alerts.getAllKeys()) severities.put(channel, alerts.getInt(channel));
            gpwsSeverities = Map.copyOf(severities);
            try {
                alertNetworkStatus = NetworkStatus.valueOf(tag.getString("AlertNetwork"));
            } catch (IllegalArgumentException ignored) {
                alertNetworkStatus = NetworkStatus.DISCONNECTED;
            }
            gpwsAvailable = tag.getBoolean("AlertAvailable");
            muted = tag.getBoolean("AlertMuted");
        }
        if (level != null && level.isClientSide && tag.contains("PanelTestRemaining", Tag.TAG_LONG)) {
            testPanelUntil = level.getGameTime() + Math.max(0, tag.getLong("PanelTestRemaining"));
        }
        if (tag.contains("LampLinkPowers", Tag.TAG_LIST)) {
            var powers = tag.getList("LampLinkPowers", Tag.TAG_COMPOUND);
            for (int i = 0; i < powers.size(); i++) {
                var entry = powers.getCompound(i);
                int column = entry.getInt("Column");
                int row = entry.getInt("Row");
                int power = entry.getInt("Power");
                if (column >= 0 && column < PanelGrid.SIZE && row >= 0 && row < PanelGrid.SIZE
                        && power >= 1 && power <= 15
                        && grid.at(column, row).filter(ModularTableBlockEntity::isLampModule).isPresent()) {
                    lampLinkPowers.put(cellKey(column, row), power);
                }
            }
        }
        if (level != null && level.isClientSide && tag.contains("ButtonPressRemaining", Tag.TAG_LIST)) {
            var pressed = tag.getList("ButtonPressRemaining", Tag.TAG_COMPOUND);
            for (int i = 0; i < pressed.size(); i++) {
                var entry = pressed.getCompound(i);
                int column = entry.getInt("Column");
                int row = entry.getInt("Row");
                long remaining = Math.max(0, entry.getLong("Ticks"));
                if (column >= 0 && column < PanelGrid.SIZE && row >= 0 && row < PanelGrid.SIZE
                        && remaining > 0
                        && grid.at(column, row).filter(m -> PanelInputData.BUTTON.equals(m.type())).isPresent()) {
                    buttonPressedUntil.put(cellKey(column, row), level.getGameTime() + remaining);
                }
            }
        }
        if (tag.contains("GaugeDisplays", Tag.TAG_LIST)) {
            gaugeDisplays.clear();
            var gauges = tag.getList("GaugeDisplays", Tag.TAG_COMPOUND);
            for (int i = 0; i < gauges.size(); i++) {
                var entry = gauges.getCompound(i);
                int column = entry.getInt("Column"), row = entry.getInt("Row");
                if (column < 0 || column >= PanelGrid.SIZE || row < 0 || row >= PanelGrid.SIZE
                        || gaugeModule(column, row).isEmpty()) continue;
                gaugeDisplays.put(cellKey(column, row), new GaugeModuleLogic.Display(entry.getString("Status"),
                        entry.getString("Kind"), entry.getString("Label"), entry.getFloat("Ratio"),
                        entry.getInt("Severity")));
            }
        }
        tiltState.load(tag);
        if (level != null && !level.isClientSide) refreshLinkBridge();
        if (level != null && level.isClientSide) TiltedTables.track(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        syncingToClients = true;
        CompoundTag tag;
        try {
            tag = saveWithoutMetadata(registries);
        } finally {
            syncingToClients = false;
        }
        if (aircraftNose != null) tag.putString("AircraftNose", aircraftNose.getSerializedName());
        tag.put("Commanded", moduleCommands.save());
        var overrides = new ListTag();
        lampTestIntensities.forEach((key, intensity) -> {
            var entry = new CompoundTag();
            entry.putInt("Column", key % PanelGrid.SIZE);
            entry.putInt("Row", key / PanelGrid.SIZE);
            entry.putInt("Level", intensity);
            overrides.add(entry);
        });
        tag.put("LampTestIntensities", overrides);
        var linkPowers = new ListTag();
        lampLinkPowers.forEach((key, power) -> {
            var entry = new CompoundTag();
            entry.putInt("Column", key % PanelGrid.SIZE);
            entry.putInt("Row", key / PanelGrid.SIZE);
            entry.putInt("Power", power);
            linkPowers.add(entry);
        });
        tag.put("LampLinkPowers", linkPowers);
        var pressedButtons = new ListTag();
        long now = level == null ? 0 : level.getGameTime();
        buttonPressedUntil.forEach((key, until) -> {
            long remaining = until - now;
            if (remaining > 0) {
                var entry = new CompoundTag();
                entry.putInt("Column", key % PanelGrid.SIZE);
                entry.putInt("Row", key / PanelGrid.SIZE);
                entry.putLong("Ticks", remaining);
                pressedButtons.add(entry);
            }
        });
        tag.put("ButtonPressRemaining", pressedButtons);
        tag.putLong("PanelTestRemaining", level == null ? 0
                : Math.max(0, testPanelUntil - level.getGameTime()));
        // Lamps are rendered on the client from the GPWS state: send it with every update.
        var alerts = new CompoundTag();
        gpwsSeverities.forEach(alerts::putInt);
        tag.put("AlertSeverities", alerts);
        var gauges = new ListTag();
        gaugeDisplays.forEach((key, display) -> {
            var entry = new CompoundTag();
            entry.putInt("Column", key % PanelGrid.SIZE);
            entry.putInt("Row", key / PanelGrid.SIZE);
            entry.putString("Status", display.status());
            entry.putString("Kind", display.kind());
            entry.putString("Label", display.label());
            entry.putFloat("Ratio", display.ratio());
            entry.putInt("Severity", display.severity());
            gauges.add(entry);
        });
        tag.put("GaugeDisplays", gauges);
        tag.putString("AlertNetwork", alertNetworkStatus.name());
        tag.putBoolean("AlertAvailable", gpwsAvailable);
        tag.putBoolean("AlertMuted", muted);
        return tag;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        boolean turned = getBlockState().getValue(ModularTableBaseBlock.FACING)
                != state.getValue(ModularTableBaseBlock.FACING);
        super.setBlockState(state);
        if (turned) TablePanel.invalidate(level);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        requestModelDataUpdate();
        TablePanel.invalidate(level);
        FmsModuleIndex.register(this);
        if (level != null && level.isClientSide) TiltedTables.track(this);
        sampleFmsSignals(false);
        refreshLinkBridge();
    }

    @Override
    public void onChunkUnloaded() {
        linkBridge.unregisterAll(level);
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        linkBridge.unregisterAll(level);
        TablePanel.invalidate(level);
        FmsModuleIndex.unregister(this);
        super.setRemoved();
    }
}
