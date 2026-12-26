package com.radaeli.aeronauticsflybyinstruments.avionics;

import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralBinding;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import com.mojang.logging.LogUtils;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReferenceUnitBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.block.AvionicsComputerBlock;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.panel.LampIndication;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelAlertLogic;
import com.radaeli.aeronauticsflybyinstruments.sensor.AbstractTerrainScannerBlock;
import com.radaeli.aeronauticsflybyinstruments.sensor.RadarAltimeterBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanContact;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanGeometry;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanSnapshot;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScannerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.sensor.terrain.LevelTerrainColumns;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSources;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.velocity_sensor.VelocitySensorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Avionics Computer: the aircraft's single avionics hub. It reads every sensor on the cable,
 * assigns them roles, runs the GPWS function on their cached snapshots (no scans of its own) and is
 * the CC:Tweaked gateway for the whole network. Always active while placed: there is no arming.
 */
public final class AvionicsComputerBlockEntity extends BlockEntity implements AvionicsEndpoint, AvionicsSignalProvider {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Self-test length: every function and the screen show WARNING for three seconds. */
    public static final int TEST_TICKS = 60;

    private GpwsConfiguration configuration = new GpwsConfiguration();
    private final GpwsEngine engine = new GpwsEngine();
    private final PeripheralBinding<PeripheralEvents.Computer> peripheral =
            new PeripheralBinding<>(new PeripheralEvents.Computer() {});
    /** How far ahead in time the heightmap look-ahead follows the path: the TERRAIN caution time with margin. */
    private static final double LOOKAHEAD_SECONDS = 24;
    private GpwsSample latestSample = emptySample(0, NetworkStatus.DISCONNECTED);
    private GpwsEngine.Evaluation latestEvaluation = initialEvaluation();
    private List<AvionicsSensor> sensors = List.of();
    private AvionicsComputerStatus lastStatus = new AvionicsComputerStatus(AvionicsComputerStatus.Level.INOP,
            AlertChannel.SENSOR_FAIL);
    private long testUntil;
    private boolean testingOverride;
    private boolean loggedEvaluationFailure;
    /** Where the bank angle of the last sample came from: an Attitude Reference Unit or the computer's own pose. */
    private String bankSource = "computer";
    /** Systems alerts the player switched off; kept apart from the GPWS inhibits. */
    private final EnumSet<SystemAlertChannel> systemInhibited = EnumSet.noneOf(SystemAlertChannel.class);
    private List<SystemSource> systemSources = List.of();
    private SystemAlerts.Evaluation systemEvaluation = SystemAlerts.Evaluation.EMPTY;
    /** Which systems alerts the pilot acknowledged (EICAS CAS); never saved. */
    private final com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertLatch systemLatch =
            new com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertLatch();
    /** Spoken callouts through the network's Aural Warning Module (server only, never saved). */
    private final com.radaeli.aeronauticsflybyinstruments.sound.CalloutService callouts =
            new com.radaeli.aeronauticsflybyinstruments.sound.CalloutService();

    public AvionicsComputerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.AVIONICS_COMPUTER_ENTITY.get(), pos, state);
    }

    @Override public String avionicsType() { return "avionics_computer"; }
    public PeripheralBinding<PeripheralEvents.Computer> peripheral() { return peripheral; }
    public GpwsConfiguration configuration() { return configuration; }
    public GpwsEngine.Evaluation evaluation() { return latestEvaluation; }
    public GpwsSample latestSample() { return latestSample; }
    public List<AvionicsSensor> sensors() { return sensors; }
    /** Every systems source on the network, as of the last evaluation (coordinates relative to this computer). */
    public List<SystemSource> systemSources() { return systemSources; }
    public SystemAlerts.Evaluation systemEvaluation() { return systemEvaluation; }
    public boolean systemAlertAcknowledged(String id) { return systemLatch.acknowledged(id); }

    /** Acknowledges every systems alert active now: the CAS lists them steady until they clear. */
    public void acknowledgeSystemAlerts() { systemLatch.acknowledgeAll(); }
    public boolean systemInhibited(SystemAlertChannel channel) { return systemInhibited.contains(channel); }
    public Set<SystemAlertChannel> systemInhibitedChannels() { return Set.copyOf(systemInhibited); }
    public com.radaeli.aeronauticsflybyinstruments.sound.CalloutService callouts() { return callouts; }

    /** A script's announcement through the speaking Aural Warning Module, queued last; false when refused. */
    public boolean requestCallout(com.radaeli.aeronauticsflybyinstruments.sound.Callout callout) {
        return level != null && !level.isClientSide && callouts.requestCustom(callout, level.getGameTime());
    }

    static boolean isScanner(String type) {
        return type.equals("terrain_scanner") || type.equals("terrain_scanner_advanced");
    }

    public boolean testing() {
        return level == null ? testingOverride : testUntil > level.getGameTime();
    }

    public AvionicsComputerStatus status() {
        return AvionicsComputerStatus.of(latestEvaluation.alerts(), latestSample.networkStatus(), testing());
    }

    @Override
    public List<AvionicsDataChannel<?>> avionicsSignals() {
        List<AvionicsDataChannel<?>> result = new ArrayList<>();
        int maximum = 0;
        boolean anyUsable = false;
        for (AlertChannel channel : AlertChannel.values()) {
            AlertReading reading = latestEvaluation.alerts().get(channel);
            int rank = PanelAlertLogic.severity(reading);
            maximum = Math.max(maximum, rank);
            boolean usable = reading != null && reading.state() != AlertState.UNAVAILABLE;
            anyUsable |= usable;
            var value = !usable
                    ? SensorReading.<Integer>unavailable("severity", latestSample.gameTime())
                    : SensorReading.valid(rank, "severity", reading.gameTime());
            result.add(new AvionicsDataChannel<>("gpws." + channel.id(), value));
        }
        result.add(new AvionicsDataChannel<>("gpws.any", anyUsable
                ? SensorReading.valid(maximum, "severity", latestSample.gameTime())
                : SensorReading.unavailable("severity", latestSample.gameTime())));
        result.add(new AvionicsDataChannel<>(LampIndication.LOW_ALTITUDE_CHANNEL, SensorReading.valid(
                configuration.lowAltitude() ? 2 : 0, "severity", latestSample.gameTime())));
        result.addAll(systemSignals(systemEvaluation, latestSample.gameTime()));
        return List.copyOf(result);
    }

    /**
     * Systems alerts on the cable, beside the GPWS ones: {@code system.<id>} per alert group, {@code system.any}, and
     * {@code system.probe:<label>} per System Probe label. Severity 0, 2 or 3; a group without sources is unavailable.
     */
    static List<AvionicsDataChannel<?>> systemSignals(SystemAlerts.Evaluation evaluation, long gameTime) {
        List<AvionicsDataChannel<?>> result = new ArrayList<>();
        for (SystemAlertChannel channel : SystemAlertChannel.values()) {
            SystemAlerts.ChannelState state = evaluation.channel(channel);
            result.add(new AvionicsDataChannel<>(channel.channel(), state.usable()
                    ? SensorReading.valid(state.severity(), "severity", gameTime)
                    : SensorReading.<Integer>unavailable("severity", gameTime)));
        }
        result.add(new AvionicsDataChannel<>(SystemAlertChannel.ANY, evaluation.anyUsable()
                ? SensorReading.valid(evaluation.maximum(), "severity", gameTime)
                : SensorReading.<Integer>unavailable("severity", gameTime)));
        evaluation.labels().forEach((label, severity) -> result.add(new AvionicsDataChannel<>(
                SystemAlertChannel.probeChannel(label), SensorReading.valid(severity, "severity", gameTime),
                Map.of("label", label))));
        return result;
    }

    public Map<String, Object> statusSnapshot() {
        AvionicsComputerStatus status = status();
        Map<String, Object> result = new HashMap<>();
        result.put("state", status.level().id());
        result.put("alert", status.channelId());
        result.put("testing", testing());
        result.put("sensitivity", lower(configuration.sensitivity()));
        result.put("lowAltitude", configuration.lowAltitude());
        result.put("flightPhase", lower(latestEvaluation.phase()));
        result.put("networkStatus", lower(latestSample.networkStatus()));
        result.put("networkComplete", latestSample.networkStatus() == NetworkStatus.CONNECTED);
        result.put("endpointCount", latestSample.endpointCount());
        result.put("sensorCount", sensors.size());
        result.put("gameTime", latestSample.gameTime());
        result.put("clearance", readingSnapshot(latestSample.clearance(), latestSample.altimeterFault(),
                latestSample.clearanceGameTime(), "blocks"));
        result.put("verticalSpeed", readingSnapshot(latestEvaluation.verticalSpeed(),
                false, latestSample.gameTime(), "blocks_per_second"));
        result.put("bankAngle", readingSnapshot(latestSample.bankAngleDegrees(), false,
                latestSample.gameTime(), "degrees"));
        result.put("bankSource", bankSource);
        result.put("systems", systemEvaluation.level());
        return Map.copyOf(result);
    }

    private static Map<String, Object> readingSnapshot(OptionalDouble value, boolean failed, long gameTime,
                                                        String unit) {
        Map<String, Object> result = new HashMap<>();
        result.put("status", value.isPresent() ? "valid" : failed ? "failed" : "unavailable");
        value.ifPresent(reading -> result.put("value", reading));
        result.put("unit", unit);
        result.put("gameTime", gameTime);
        return Map.copyOf(result);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AvionicsComputerBlockEntity computer) {
        if (level.isClientSide) return;
        if (computer.testUntil != 0 && level.getGameTime() >= computer.testUntil) {
            computer.testUntil = 0;
            computer.evaluate();
        } else {
            int interval = safeScanInterval();
            long offset = Math.floorMod(pos.asLong(), (long) interval);
            if (Math.floorMod(level.getGameTime(), interval) == offset) computer.evaluate();
        }
        // The front screen follows the overall state (blockstate swaps only the screen texture).
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            computer.callouts.tick(serverLevel, computer,
                    callout -> computer.peripheral.events().publishCalloutPlayed(callout.id()));
        }
        var screen = AvionicsComputerBlock.Screen.of(computer.status().level());
        if (state.getValue(AvionicsComputerBlock.SCREEN) != screen) {
            level.setBlock(pos, state.setValue(AvionicsComputerBlock.SCREEN, screen), Block.UPDATE_CLIENTS);
        }
    }

    /** Press-to-test, from the screen, the block's button or Lua. Returns false while a test runs. */
    public boolean startTest() {
        if (level == null || level.isClientSide || testing()) return false;
        testUntil = level.getGameTime() + TEST_TICKS;
        evaluate();
        return true;
    }

    private void evaluate() {
        if (level == null || level.isClientSide) return;
        int interval = safeScanInterval();
        boolean testingNow = testing();
        try {
            List<AvionicsSensor> gathered = new ArrayList<>();
            GpwsSample sample = gatherSample(gathered);
            List<SystemSource> systems = gatherSystems();
            loggedEvaluationFailure = false;
            applySample(sample, List.copyOf(gathered), testingNow, interval);
            applySystems(systems);
            offerCallouts(testingNow);
        } catch (RuntimeException exception) {
            if (!loggedEvaluationFailure) {
                LOGGER.warn("Avionics Computer evaluation failed at {}", worldPosition, exception);
                loggedEvaluationFailure = true;
            }
            applySample(emptySample(level.getGameTime(), NetworkStatus.INCOMPLETE), List.of(), testingNow, interval);
            applySystems(List.of());
            offerCallouts(testingNow);
        }
    }

    /** Hands the evaluation just made to the callout engine: active functions, height and systems alerts. */
    private void offerCallouts(boolean testingNow) {
        Set<String> systemAlerts = new java.util.HashSet<>();
        for (var alert : systemEvaluation.alerts()) systemAlerts.add(alert.id().toLowerCase(Locale.ROOT));
        callouts.offer(new com.radaeli.aeronauticsflybyinstruments.sound.CalloutEngine.Sample(
                com.radaeli.aeronauticsflybyinstruments.sound.CalloutEngine.activeChannels(latestEvaluation.alerts()),
                com.radaeli.aeronauticsflybyinstruments.sound.CalloutEngine.warningChannels(latestEvaluation.alerts()),
                latestSample.clearance(), systemAlerts, testingNow, configuration.lowAltitude()));
    }

    private List<SystemSource> gatherSystems() {
        NetworkSnapshot network = AvionicsNetworkManager.snapshot(level, worldPosition);
        if (network.status() != NetworkStatus.CONNECTED) return List.of();
        return SystemSources.gather(level, worldPosition, network.devices(), this);
    }

    /** Takes the systems sources just gathered and tells Lua which alerts changed. */
    void applySystems(List<SystemSource> sources) {
        SystemAlerts.Evaluation previous = systemEvaluation;
        systemSources = List.copyOf(sources);
        systemEvaluation = SystemAlerts.evaluate(systemSources, systemInhibited);
        systemLatch.update(systemEvaluation.alerts().stream().map(SystemAlerts.Alert::id).toList());
        publishSystemChanges(previous, systemEvaluation);
    }

    private void publishSystemChanges(SystemAlerts.Evaluation previous, SystemAlerts.Evaluation updated) {
        for (SystemAlertChannel channel : SystemAlertChannel.values()) {
            String before = SystemAlerts.severityId(previous.channel(channel).severity());
            String after = SystemAlerts.severityId(updated.channel(channel).severity());
            if (!before.equals(after)) peripheral.events().publishSystemAlertChanged(channel.id(), before, after);
        }
        java.util.Set<String> labels = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        labels.addAll(previous.labels().keySet());
        labels.addAll(updated.labels().keySet());
        for (String label : labels) {
            String before = SystemAlerts.severityId(previous.labels().getOrDefault(label, 0));
            String after = SystemAlerts.severityId(updated.labels().getOrDefault(label, 0));
            if (!before.equals(after)) peripheral.events().publishSystemAlertChanged("probe:" + label, before, after);
        }
    }

    /** Switches one systems alert group off or on; false when nothing changed. */
    public boolean setSystemInhibited(SystemAlertChannel channel, boolean inhibited) {
        if (channel == null || (inhibited ? !systemInhibited.add(channel) : !systemInhibited.remove(channel))) {
            return false;
        }
        configurationChanged();
        if (level != null && !level.isClientSide) evaluate();
        else applySystems(systemSources);
        return true;
    }

    void applySample(GpwsSample sample, List<AvionicsSensor> gathered, boolean testingNow, int interval) {
        GpwsEngine.Evaluation previousEvaluation = latestEvaluation;
        List<AvionicsSensor> previousSensors = sensors;
        testingOverride = testingNow;
        latestSample = sample;
        sensors = List.copyOf(gathered);
        latestEvaluation = engine.evaluate(latestSample, configuration, testingNow, interval);
        publishEvaluationChanges(previousEvaluation, latestEvaluation);
        if (sensorsChanged(previousSensors, sensors)) peripheral.events().publishSensorsChanged();
        AvionicsComputerStatus currentStatus = status();
        if (!lastStatus.equals(currentStatus)) {
            String previousState = lastStatus.level().id();
            String currentState = currentStatus.level().id();
            lastStatus = currentStatus;
            peripheral.events().publishStatusChanged();
            if (!previousState.equals(currentState)) {
                peripheral.events().publishGpwsStateChanged(previousState, currentState);
            }
        }
    }

    private static int safeScanInterval() {
        try {
            return ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get();
        } catch (IllegalStateException unloaded) {
            return ModConfig.SENSOR_SCAN_INTERVAL_TICKS.getDefault();
        }
    }

    static boolean sensorsChanged(List<AvionicsSensor> previous, List<AvionicsSensor> updated) {
        if (previous.size() != updated.size()) return true;
        for (int index = 0; index < previous.size(); index++) {
            if (!previous.get(index).sameIdentityAndHealth(updated.get(index))) return true;
        }
        return false;
    }

    private void publishEvaluationChanges(GpwsEngine.Evaluation previous, GpwsEngine.Evaluation updated) {
        EnumMap<AlertChannel, AlertReading> changed = new EnumMap<>(AlertChannel.class);
        for (AlertChannel channel : AlertChannel.values()) {
            AlertReading oldReading = previous.alerts().get(channel);
            AlertReading newReading = updated.alerts().get(channel);
            if (AlertReading.stateChanged(oldReading, newReading)) changed.put(channel, newReading);
            String previousSeverity = effectiveSeverityId(oldReading);
            String currentSeverity = effectiveSeverityId(newReading);
            if (!previousSeverity.equals(currentSeverity)) {
                peripheral.events().publishGpwsAlertChanged(channel.id(), previousSeverity, currentSeverity);
            }
        }
        if (!changed.isEmpty()) peripheral.events().publishAlertsChanged(changed, updated.reasons());
    }

    public static String effectiveSeverityId(AlertReading reading) {
        if (reading == null || reading.state() != AlertState.ACTIVE) return "none";
        return lower(reading.severity());
    }

    private GpwsSample gatherSample(List<AvionicsSensor> found) {
        long now = level.getGameTime();
        int interval = ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get();
        long maxAge = interval * 2L;
        NetworkSnapshot network = AvionicsNetworkManager.snapshot(level, worldPosition);
        if (network.status() != NetworkStatus.CONNECTED) {
            bankSource = "computer";
            return new GpwsSample(now, network.status(), network.endpointCount(),
                    0, false, OptionalDouble.empty(), now, 0, false, false, false, List.of(),
                    bankAngle(getBlockState().getValue(AvionicsComputerBlock.FACING)));
        }

        int altimeterCount = 0;
        boolean altimeterFault = false;
        boolean noTerrainBelow = false;
        Double minimumClearance = null;
        long minimumTime = now;
        int primaryAltimeter = -1;
        int scannerCount = 0;
        boolean scannerFault = false;
        boolean allScannerCoverageComplete = true;
        boolean pullUpCoverageComplete = false;
        List<GpwsSample.TerrainContact> contacts = new ArrayList<>();
        SubLevel host = containingSubLevel(this);
        Optional<Direction> nose = noseDirection(network, host);
        Vec3 forward = nose.map(direction -> worldDirection(this, direction)).orElse(null);
        // The heightmap look-ahead follows the path from the first fresh front scanner's face.
        Vec3 lookaheadOrigin = null, lookaheadVelocity = null;

        for (NetworkDevice device : network.devices()) {
            // Listed with its reading; it never feeds the GPWS, which only uses the altimeters and scanners.
            if (device.type().equals(VelocitySensorEndpoint.TYPE)) {
                found.add(velocitySensor(device, now, host));
                continue;
            }
            boolean altimeter = device.type().equals("radar_altimeter");
            boolean scanner = isScanner(device.type());
            if (!altimeter && !scanner) continue;
            BlockPos sourcePos = worldPosition.offset(device.x(), device.y(), device.z());
            String unit = "blocks";
            String fallbackRole = altimeter ? "secondary" : "auxiliary";
            if (!level.hasChunkAt(sourcePos)) {
                if (altimeter) altimeterFault = true;
                else { scannerFault = true; allScannerCoverageComplete = false; }
                found.add(sensor(device, fallbackRole, AvionicsSensor.UNLOADED,
                        OptionalDouble.empty(), unit, AvionicsSensor.ISSUE_NONE));
                continue;
            }
            BlockEntity source = level.getBlockEntity(sourcePos);
            if (altimeter) {
                altimeterCount++;
                if (!(source instanceof RadarAltimeterBlockEntity radar) || containingSubLevel(radar) != host) {
                    altimeterFault = true;
                    found.add(sensor(device, "secondary", AvionicsSensor.OTHER_SUBLEVEL, OptionalDouble.empty(),
                            unit, AvionicsSensor.ISSUE_NONE));
                    continue;
                }
                SensorReading<Double> reading = radar.reading();
                GpwsAltimeterReading input = GpwsAltimeterReading.resolve(reading, radar.lastValidReading(),
                        radar.sensorAvailability(),
                        ModConfig.RADAR_ALTIMETER_MAX_RANGE.get(), now, maxAge);
                if (input.fault()) {
                    altimeterFault = true;
                    found.add(sensor(device, "secondary", reading.status() == ReadingStatus.FAILED
                            ? AvionicsSensor.FAILED : AvionicsSensor.STALE, OptionalDouble.empty(), unit,
                            AvionicsSensor.ISSUE_NONE));
                    continue;
                }
                if (input.clearance().isEmpty()) {
                    noTerrainBelow |= input.noTerrainBelow();
                    found.add(sensor(device, "secondary", AvionicsSensor.OK, OptionalDouble.empty(), unit,
                            input.noTerrainBelow() ? AvionicsSensor.ISSUE_NONE : AvionicsSensor.ISSUE_NO_READING));
                    if (primaryAltimeter < 0 && input.noTerrainBelow()) primaryAltimeter = found.size() - 1;
                    continue;
                }
                double value = input.clearance().orElseThrow();
                found.add(sensor(device, "secondary", AvionicsSensor.OK, OptionalDouble.of(value), unit,
                        AvionicsSensor.ISSUE_NONE));
                if (minimumClearance == null || value < minimumClearance
                        || (Double.compare(value, minimumClearance) == 0 && reading.gameTime() > minimumTime)) {
                    minimumClearance = value;
                    minimumTime = reading.gameTime();
                    primaryAltimeter = found.size() - 1;
                }
            } else {
                scannerCount++;
                if (!(source instanceof TerrainScannerBlockEntity terrain) || containingSubLevel(terrain) != host) {
                    scannerFault = true;
                    allScannerCoverageComplete = false;
                    found.add(sensor(device, fallbackRole, AvionicsSensor.OTHER_SUBLEVEL, OptionalDouble.empty(),
                            unit, AvionicsSensor.ISSUE_NONE));
                    continue;
                }
                Direction facing = terrain.getBlockState().getValue(AbstractTerrainScannerBlock.FACING);
                // The role is only what the player chose in the scanner's screen.
                ScannerSide side = terrain.side();
                String role = side.id();
                TerrainScanSnapshot reading = terrain.reading();
                if (!terrain.sensorAvailability().isOperating(now, maxAge) || reading.status() == ReadingStatus.FAILED) {
                    scannerFault = true;
                    allScannerCoverageComplete = false;
                    found.add(sensor(device, role, reading.status() == ReadingStatus.FAILED
                            ? AvionicsSensor.FAILED : AvionicsSensor.STALE, OptionalDouble.empty(), unit,
                            AvionicsSensor.ISSUE_NONE));
                    continue;
                }
                if (!fresh(reading.status(), reading.gameTime(), now, maxAge)) {
                    allScannerCoverageComplete = false;
                    found.add(sensor(device, role, AvionicsSensor.OK, OptionalDouble.empty(), unit,
                            AvionicsSensor.ISSUE_NO_READING));
                    continue;
                }
                boolean complete = reading.sampledRays() == reading.totalRays();
                allScannerCoverageComplete &= complete;
                boolean front = role.equals("front");
                if (front && complete) pullUpCoverageComplete = true;
                String issue = !side.set() ? AvionicsSensor.ISSUE_NO_SIDE
                        : !complete ? AvionicsSensor.ISSUE_PARTIAL_COVERAGE : AvionicsSensor.ISSUE_NONE;
                Vec3 localOrigin = Vec3.atCenterOf(sourcePos).add(facing.getStepX() * 0.501,
                        facing.getStepY() * 0.501, facing.getStepZ() * 0.501);
                Vec3 velocity = host == null ? Vec3.ZERO : Sable.HELPER.getVelocity(level, host, localOrigin);
                if (front && host != null && lookaheadOrigin == null) {
                    lookaheadOrigin = host.logicalPose().transformPosition(localOrigin);
                    lookaheadVelocity = velocity;
                }
                double nearest = Double.POSITIVE_INFINITY;
                for (TerrainScanContact contact : reading.contacts()) {
                    nearest = Math.min(nearest, contact.distance());
                    Vec3 direction = TerrainScanGeometry.toLevelLocal(facing,
                            new TerrainScanGeometry.DirectionVector(contact.directionX(), contact.directionY(),
                                    contact.directionZ()));
                    if (host != null) direction = host.logicalPose().transformNormal(direction).normalize();
                    // Without a known nose no contact counts as ahead (PULL UP cone).
                    double angle = forward == null ? 180
                            : Math.toDegrees(Math.acos(Math.clamp(direction.dot(forward), -1.0, 1.0)));
                    // Terrain is static, so the closing speed is the aircraft's velocity along the line of sight
                    // (blocks/s). Without a sublevel there is no velocity, and the contact keeps fixed distances.
                    OptionalDouble closing = host == null || direction.lengthSqr() < 1.0E-9
                            ? OptionalDouble.empty()
                            : OptionalDouble.of(velocity.dot(direction.normalize()));
                    contacts.add(new GpwsSample.TerrainContact(contact.distance(), angle,
                            GpwsTerrainPath.threatens(direction.scale(contact.distance()), velocity), closing));
                }
                found.add(sensor(device, role, AvionicsSensor.OK, Double.isFinite(nearest)
                        ? OptionalDouble.of(nearest) : OptionalDouble.empty(), unit, issue));
            }
        }
        int lookaheadDistance = ModConfig.TERRAIN_LOOKAHEAD_MAX_DISTANCE.get();
        if (lookaheadOrigin != null && lookaheadDistance > 0) {
            GpwsTerrainLookahead.scan(new LevelTerrainColumns(level), lookaheadOrigin, lookaheadVelocity,
                    LOOKAHEAD_SECONDS, lookaheadDistance).ifPresent(contacts::add);
        }
        if (primaryAltimeter >= 0) {
            AvionicsSensor primary = found.get(primaryAltimeter);
            found.set(primaryAltimeter, new AvionicsSensor(primary.type(), "primary", primary.x(), primary.y(),
                    primary.z(), primary.status(), primary.value(), primary.unit(), primary.issue()));
        }
        // Stable order for the screen and the API: altimeters, then scanners, each by position.
        found.sort(java.util.Comparator.comparing((AvionicsSensor sensor) -> !sensor.type().equals("radar_altimeter"))
                .thenComparing(sensor -> !sensor.role().equals("primary"))
                .thenComparingInt(AvionicsSensor::x).thenComparingInt(AvionicsSensor::y)
                .thenComparingInt(AvionicsSensor::z));

        // A valid Attitude Reference Unit on this aircraft gives the roll (the true bank); otherwise the pose.
        OptionalDouble aruBank = aruRoll(network, host, now, maxAge);
        bankSource = aruBank.isPresent() ? "aru" : "computer";
        return new GpwsSample(now, network.status(), network.endpointCount(),
                altimeterCount, altimeterFault,
                minimumClearance == null ? OptionalDouble.empty() : OptionalDouble.of(minimumClearance),
                minimumTime, scannerCount, scannerFault,
                scannerCount > 0 && allScannerCoverageComplete, scannerCount > 0 && pullUpCoverageComplete,
                contacts, aruBank.isPresent() ? aruBank
                        : bankAngle(nose.orElse(getBlockState().getValue(AvionicsComputerBlock.FACING))),
                noTerrainBelow && minimumClearance == null, ownMotion(host));
    }

    /**
     * How the aircraft itself moves, at its centre of rotation so that rolling and pitching do not read as climbing.
     * Empty outside an aircraft, where the GPWS can only follow the height above ground.
     */
    private Optional<GpwsSample.Motion> ownMotion(SubLevel host) {
        if (host == null) return Optional.empty();
        var pose = host.logicalPose();
        Vec3 centre = new Vec3(pose.rotationPoint().x(), pose.rotationPoint().y(), pose.rotationPoint().z());
        Vec3 velocity = Sable.HELPER.getVelocity(level, host, centre);
        double altitude = pose.position().y();
        if (!Double.isFinite(altitude) || !Double.isFinite(velocity.length())) return Optional.empty();
        return Optional.of(new GpwsSample.Motion(altitude, velocity.y, velocity.length()));
    }

    /**
     * Roll of the nearest Attitude Reference Unit that is valid, fresh and on the same aircraft. Empty
     * when there is none, so the GPWS keeps using the computer's own pose.
     */
    private OptionalDouble aruRoll(NetworkSnapshot network, SubLevel host, long now, long maxAge) {
        if (host == null) return OptionalDouble.empty();
        NetworkDevice nearest = null;
        long nearestDistance = Long.MAX_VALUE;
        for (NetworkDevice device : network.devices()) {
            if (!device.type().equals("attitude_reference_unit")) continue;
            long distance = (long) device.x() * device.x() + (long) device.y() * device.y() + (long) device.z() * device.z();
            if (distance >= nearestDistance) continue;
            BlockPos sourcePos = worldPosition.offset(device.x(), device.y(), device.z());
            if (!level.hasChunkAt(sourcePos)
                    || !(level.getBlockEntity(sourcePos) instanceof AttitudeReferenceUnitBlockEntity unit)
                    || containingSubLevel(unit) != host) continue;
            var reading = unit.reading();
            if (!unit.sensorAvailability().isOperating(now, maxAge)
                    || reading.status() != AttitudeReading.Status.VALID || reading.gameTime() > now
                    || now - reading.gameTime() > maxAge) continue;
            nearest = device;
            nearestDistance = distance;
        }
        if (nearest == null) return OptionalDouble.empty();
        BlockPos sourcePos = worldPosition.offset(nearest.x(), nearest.y(), nearest.z());
        return OptionalDouble.of(((AttitudeReferenceUnitBlockEntity) level.getBlockEntity(sourcePos)).reading().roll());
    }

    public String bankSource() {
        return bankSource;
    }

    /**
     * The nose from the scanners the player gave a side, front first, then rear, left and right,
     * each by position. Empty while no readable scanner on this aircraft has a side.
     */
    private Optional<Direction> noseDirection(NetworkSnapshot network, SubLevel host) {
        List<TerrainScannerBlockEntity> scanners = new ArrayList<>();
        List<NetworkDevice> devices = new ArrayList<>(network.devices());
        devices.sort(java.util.Comparator.comparingInt(NetworkDevice::x).thenComparingInt(NetworkDevice::y)
                .thenComparingInt(NetworkDevice::z));
        for (NetworkDevice device : devices) {
            if (!isScanner(device.type())) continue;
            BlockPos sourcePos = worldPosition.offset(device.x(), device.y(), device.z());
            if (level.hasChunkAt(sourcePos)
                    && level.getBlockEntity(sourcePos) instanceof TerrainScannerBlockEntity terrain
                    && containingSubLevel(terrain) == host && terrain.side().set()) {
                scanners.add(terrain);
            }
        }
        return scanners.stream().min(java.util.Comparator.comparingInt(terrain -> terrain.side().ordinal()))
                .flatMap(terrain -> terrain.side().nose(
                        terrain.getBlockState().getValue(AbstractTerrainScannerBlock.FACING)));
    }

    /** A velocity sensor's signed speed along its face, or why there is none. Role is always {@code auxiliary}. */
    private AvionicsSensor velocitySensor(NetworkDevice device, long now, SubLevel host) {
        String unit = VelocitySensorEndpoint.UNIT;
        BlockPos sourcePos = worldPosition.offset(device.x(), device.y(), device.z());
        if (!level.hasChunkAt(sourcePos)) {
            return sensor(device, "auxiliary", AvionicsSensor.UNLOADED, OptionalDouble.empty(), unit,
                    AvionicsSensor.ISSUE_NONE);
        }
        if (!(level.getBlockEntity(sourcePos) instanceof VelocitySensorBlockEntity sensor)
                || containingSubLevel(sensor) != host) {
            return sensor(device, "auxiliary", AvionicsSensor.OTHER_SUBLEVEL, OptionalDouble.empty(), unit,
                    AvionicsSensor.ISSUE_NONE);
        }
        SensorReading<Double> reading = VelocitySensorEndpoint.reading(sensor, now);
        if (reading.status() == ReadingStatus.VALID) {
            return sensor(device, "auxiliary", AvionicsSensor.OK, OptionalDouble.of(reading.value().orElseThrow()),
                    unit, AvionicsSensor.ISSUE_NONE);
        }
        boolean operating = VelocitySensorEndpoint.availability(reading).isOperating(now, 0);
        return sensor(device, "auxiliary", operating ? AvionicsSensor.OK : AvionicsSensor.FAILED,
                OptionalDouble.empty(), unit, operating ? AvionicsSensor.ISSUE_NO_READING : AvionicsSensor.ISSUE_NONE);
    }

    private static AvionicsSensor sensor(NetworkDevice device, String role, String status, OptionalDouble value,
                                         String unit, String issue) {
        return new AvionicsSensor(device.type(), role, device.x(), device.y(), device.z(), status, value, unit, issue);
    }

    private OptionalDouble bankAngle(Direction nose) {
        if (level == null) return OptionalDouble.empty();
        SubLevel host = containingSubLevel(this);
        if (host == null) return OptionalDouble.of(0);
        Vec3 localForward = new Vec3(nose.getStepX(), nose.getStepY(), nose.getStepZ());
        Vec3 worldForward = host.logicalPose().transformNormal(localForward).normalize();
        Vec3 worldUp = host.logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
        return GpwsAttitude.bankDegrees(worldForward, worldUp);
    }

    private static Vec3 worldDirection(BlockEntity entity, Direction facing) {
        Vec3 direction = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        SubLevel host = containingSubLevel(entity);
        return host == null ? direction : host.logicalPose().transformNormal(direction).normalize();
    }

    private static SubLevel containingSubLevel(BlockEntity entity) {
        var containing = Sable.HELPER.getContaining(entity);
        return containing instanceof SubLevel subLevel ? subLevel : null;
    }

    private static boolean fresh(ReadingStatus status, long readingTime, long now, long maxAge) {
        return status == ReadingStatus.VALID && readingTime <= now && now - readingTime <= maxAge;
    }

    private static GpwsSample emptySample(long gameTime, NetworkStatus status) {
        return new GpwsSample(gameTime, status, 0, 0, false, OptionalDouble.empty(), gameTime,
                0, false, false, false, List.of(), OptionalDouble.empty());
    }

    private static GpwsEngine.Evaluation initialEvaluation() {
        EnumMap<AlertChannel, AlertReading> alerts = new EnumMap<>(AlertChannel.class);
        for (AlertChannel channel : AlertChannel.values()) {
            alerts.put(channel, new AlertReading(channel, AlertState.UNAVAILABLE, AlertSeverity.ADVISORY, 0));
        }
        return new GpwsEngine.Evaluation(FlightPhase.UNKNOWN, FlightPhase.UNKNOWN, OptionalDouble.empty(),
                Map.copyOf(alerts), Map.of());
    }

    public boolean setSensitivity(GpwsSensitivity updated) {
        if (!configuration.setSensitivity(updated)) return false;
        configurationChanged();
        reEvaluate();
        return true;
    }

    public boolean setInhibited(AlertChannel channel, boolean inhibited) {
        if (!configuration.setInhibited(channel, inhibited)) return false;
        configurationChanged();
        reEvaluate();
        return true;
    }

    public boolean setAllInhibited(boolean inhibited) {
        boolean changed = false;
        for (AlertChannel channel : AlertChannel.values()) {
            if (GpwsConfiguration.inhibitable(channel)) {
                changed |= configuration.setInhibited(channel, inhibited);
            }
        }
        if (!changed) return false;
        configurationChanged();
        reEvaluate();
        return true;
    }

    public boolean setLowAltitude(boolean enabled) {
        if (!configuration.setLowAltitude(enabled)) return false;
        configurationChanged();
        reEvaluate();
        return true;
    }

    /** Applies a toggle switch in low altitude mode; the manual setting stays. */
    public boolean setSwitchLowAltitude(boolean enabled) {
        if (!configuration.setSwitchLowAltitude(enabled)) return false;
        configurationChanged();
        reEvaluate();
        return true;
    }

    /** Applies a toggle switch to one function, or to all of them when {@code channel} is null. Manual inhibits stay. */
    public boolean setSwitchInhibited(AlertChannel channel, boolean inhibited) {
        boolean changed = false;
        for (AlertChannel target : AlertChannel.values()) {
            if (channel == null || channel == target) {
                changed |= configuration.setSwitchInhibited(target, inhibited);
            }
        }
        if (!changed) return false;
        configurationChanged();
        reEvaluate();
        return true;
    }

    private void reEvaluate() {
        if (level != null) {
            if (!level.isClientSide) evaluate();
        } else {
            applySample(latestSample, sensors, testingOverride, safeScanInterval());
        }
    }

    private void configurationChanged() {
        setChanged();
        peripheral.events().publishConfigurationChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        configuration.save(tag);
        net.minecraft.nbt.ListTag systems = new net.minecraft.nbt.ListTag();
        systemInhibited.forEach(channel -> systems.add(net.minecraft.nbt.StringTag.valueOf(channel.id())));
        tag.put("SystemInhibited", systems);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        configuration = GpwsConfiguration.load(tag);
        systemInhibited.clear();
        var systems = tag.getList("SystemInhibited", net.minecraft.nbt.Tag.TAG_STRING);
        for (int index = 0; index < systems.size(); index++) {
            SystemAlertChannel.byId(systems.getString(index)).ifPresent(systemInhibited::add);
        }
    }

    static String lower(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
