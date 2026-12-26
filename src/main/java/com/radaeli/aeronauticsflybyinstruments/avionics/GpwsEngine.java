package com.radaeli.aeronauticsflybyinstruments.avionics;

import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * Pure, tick-driven GPWS function of the Avionics Computer. It consumes sensor snapshots and never
 * performs world queries. Always active: there is no arming; envelopes are fixed and only the
 * sensitivity and per-function inhibits come from the player.
 */
public final class GpwsEngine {
    private static final long TAKEOFF_PEAK_WINDOW_TICKS = 20L * 5L;
    private static final double GROUND_CLEARANCE = 1.5;
    private static final double GROUND_VERTICAL_SPEED = 0.5;
    private static final double TAKEOFF_VERTICAL_SPEED = 1.0;
    private static final double LEVEL_VERTICAL_SPEED = 0.5;
    /** An aircraft this still and this low is parked, even if its gear holds the altimeter above the ground clearance. */
    private static final double PARKED_SPEED = 0.5;
    private static final double PARKED_CLEARANCE = 4;
    /** Blocks above where it rested at which the aircraft counts as airborne. */
    private static final double LIFTOFF_HEIGHT = 2;
    /** DON'T SINK covers a departure only: until this many blocks above where it rested, or this long after liftoff. */
    private static final double CLIMB_OUT_HEIGHT = 24;
    private static final long DEPARTURE_WINDOW_TICKS = 20L * 30L;
    private static final double PULL_UP_CONE_HALF_ANGLE = 22.5;
    /** Below this closing speed (blocks/s) a contact is not being approached, so it has no time to contact. */
    private static final double MIN_CLOSING_SPEED = 0.5;
    /** Fixed distances (blocks) for contacts whose closing speed is unknown. */
    private static final double STATIC_PULL_UP_DISTANCE = 8;
    private static final double STATIC_TERRAIN_DISTANCE = 32;
    private static final double STATIC_TERRAIN_DISTANCE_APPROACH = 8;

    private final EnumMap<AlertChannel, AlertLatch> latches = new EnumMap<>(AlertChannel.class);
    private FlightPhase automaticPhase = FlightPhase.UNKNOWN;
    private FlightPhase candidatePhase;
    private int candidateSamples;
    private long groundCandidateSince = -1;
    private boolean groundQualificationActive;
    private Double previousClearance;
    private long previousClearanceTime = -1;
    private Double verticalSpeed;
    private Double takeoffPeak;
    private long takeoffPeakTime = -1;
    /** Between resting on the ground and having climbed out: the only time DON'T SINK applies. */
    private boolean departing;
    private double restHeight;
    private long liftoffTime = -1;
    private GpwsSensitivity sensitivityForCurrentEvaluation = GpwsSensitivity.NORMAL;
    /** Tests only: pins the internal phase, which players can no longer select. */
    FlightPhase phaseOverride;

    public GpwsEngine() {
        for (AlertChannel channel : AlertChannel.values()) latches.put(channel, new AlertLatch());
    }

    public Evaluation evaluate(GpwsSample sample, GpwsConfiguration configuration, boolean testing,
                               int sampleIntervalTicks) {
        if (sampleIntervalTicks < 1) throw new IllegalArgumentException("sampleIntervalTicks must be positive");
        sensitivityForCurrentEvaluation = configuration.sensitivity();
        updateVerticalSpeed(sample, sampleIntervalTicks);
        updateAutomaticPhase(sample);
        FlightPhase phase = phaseOverride == null ? automaticPhase : phaseOverride;
        updateDeparture(sample, phase);

        EnumMap<AlertChannel, AlertReading> alerts = new EnumMap<>(AlertChannel.class);
        EnumMap<AlertChannel, String> reasons = new EnumMap<>(AlertChannel.class);
        if (testing) {
            for (AlertChannel channel : AlertChannel.values()) {
                alerts.put(channel, new AlertReading(channel, AlertState.ACTIVE, AlertSeverity.WARNING,
                        sample.gameTime()));
            }
        } else {
            EnumMap<AlertChannel, Candidate> candidates = evaluateCandidates(sample, phase);
            for (AlertChannel channel : AlertChannel.values()) {
                if (configuration.inhibited(channel)) {
                    latches.get(channel).forceInactive();
                    alerts.put(channel, new AlertReading(channel, AlertState.INHIBITED, AlertSeverity.ADVISORY,
                            sample.gameTime()));
                    continue;
                }
                Candidate candidate = candidates.get(channel);
                AlertReading reading = updateLatch(channel, candidate, configuration.rule(channel, phase),
                        sample.gameTime());
                if (reading.state() == AlertState.UNAVAILABLE && candidate.reason() != null) {
                    reasons.put(channel, candidate.reason());
                }
                alerts.put(channel, reading);
            }
        }
        return new Evaluation(phase, automaticPhase, optional(verticalSpeed), Map.copyOf(alerts),
                Map.copyOf(reasons));
    }

    private void updateVerticalSpeed(GpwsSample sample, int sampleIntervalTicks) {
        if (sample.clearance().isEmpty()) {
            previousClearance = null;
            previousClearanceTime = -1;
            verticalSpeed = null;
            return;
        }

        if (sample.motion().isPresent()) {
            // The aircraft's own vertical speed: hills and trees passing underneath are not a climb or a dive.
            previousClearance = null;
            previousClearanceTime = -1;
            verticalSpeed = sample.motion().get().verticalSpeed();
            return;
        }

        double current = sample.clearance().getAsDouble();
        long measurementTime = sample.clearanceGameTime();
        if (previousClearance != null && measurementTime > previousClearanceTime) {
            long elapsed = measurementTime - previousClearanceTime;
            if (elapsed <= sampleIntervalTicks * 2L) {
                verticalSpeed = (current - previousClearance) * 20.0 / elapsed;
            } else {
                verticalSpeed = null;
            }
            previousClearance = current;
            previousClearanceTime = measurementTime;
        } else if (previousClearance == null || measurementTime < previousClearanceTime) {
            previousClearance = current;
            previousClearanceTime = measurementTime;
            verticalSpeed = null;
        }
    }

    private void updateAutomaticPhase(GpwsSample sample) {
        groundQualificationActive = false;
        if (sample.clearance().isEmpty()) {
            automaticPhase = FlightPhase.UNKNOWN;
            candidatePhase = null;
            candidateSamples = 0;
            groundCandidateSince = -1;
            return;
        }

        double clearance = sample.clearance().getAsDouble();
        if (verticalSpeed == null) {
            groundCandidateSince = -1;
            return;
        }
        FlightPhase next = inferPhase(clearance, verticalSpeed);
        if (next == FlightPhase.GROUND) {
            groundQualificationActive = true;
            candidatePhase = null;
            candidateSamples = 0;
            if (automaticPhase == FlightPhase.GROUND) return;
            if (groundCandidateSince < 0) groundCandidateSince = sample.gameTime();
            if (sample.gameTime() - groundCandidateSince >= 20) {
                automaticPhase = FlightPhase.GROUND;
                groundCandidateSince = -1;
            }
            return;
        }

        groundCandidateSince = -1;
        if (next == automaticPhase) {
            candidatePhase = null;
            candidateSamples = 0;
            return;
        }
        if (candidatePhase == next) candidateSamples++;
        else {
            candidatePhase = next;
            candidateSamples = 1;
        }
        if (candidateSamples >= 2) {
            automaticPhase = next;
            candidatePhase = null;
            candidateSamples = 0;
        }
    }

    private static FlightPhase inferPhase(double clearance, double verticalSpeed) {
        if (clearance <= GROUND_CLEARANCE && Math.abs(verticalSpeed) <= GROUND_VERTICAL_SPEED) {
            return FlightPhase.GROUND;
        }
        if (verticalSpeed > TAKEOFF_VERTICAL_SPEED && clearance < 8) return FlightPhase.TAKEOFF;
        if (verticalSpeed > LEVEL_VERTICAL_SPEED) return FlightPhase.CLIMB;
        if (verticalSpeed < -LEVEL_VERTICAL_SPEED) {
            return clearance <= 32 ? FlightPhase.APPROACH : FlightPhase.DESCENT;
        }
        if (clearance > 8) return FlightPhase.CRUISE;
        return FlightPhase.UNKNOWN;
    }

    /**
     * Follows a departure from the ground and the highest point reached in it. Climbs and dives in flight never start
     * one, so manoeuvring low does not call DON'T SINK.
     */
    private void updateDeparture(GpwsSample sample, FlightPhase phase) {
        if (sample.noTerrainBelow()) {
            endDeparture();
            return;
        }
        if (sample.clearance().isEmpty()) {
            expireTakeoffPeak(sample.gameTime());
            return;
        }
        double height = height(sample);
        boolean parked = sample.motion().map(motion -> motion.speed() <= PARKED_SPEED).orElse(false)
                && sample.clearance().getAsDouble() <= PARKED_CLEARANCE;
        if (phase == FlightPhase.GROUND || parked) {
            departing = true;
            restHeight = height;
            liftoffTime = -1;
            forgetTakeoffPeak();
            return;
        }
        if (!departing) return;
        if (liftoffTime < 0 && height - restHeight >= LIFTOFF_HEIGHT) liftoffTime = sample.gameTime();
        if (height - restHeight >= CLIMB_OUT_HEIGHT
                || liftoffTime >= 0 && sample.gameTime() - liftoffTime > DEPARTURE_WINDOW_TICKS) {
            endDeparture();
            return;
        }
        if (phase == FlightPhase.TAKEOFF || phase == FlightPhase.CLIMB) {
            if (takeoffPeak == null || height > takeoffPeak) {
                takeoffPeak = height;
                takeoffPeakTime = sample.gameTime();
            }
        }
        expireTakeoffPeak(sample.gameTime());
    }

    /** World height when the aircraft's motion is known, else height above ground. */
    private static double height(GpwsSample sample) {
        return sample.motion().map(GpwsSample.Motion::altitude).orElseGet(() -> sample.clearance().getAsDouble());
    }

    private void endDeparture() {
        departing = false;
        liftoffTime = -1;
        forgetTakeoffPeak();
    }

    private void expireTakeoffPeak(long now) {
        if (takeoffPeakTime >= 0 && now - takeoffPeakTime > TAKEOFF_PEAK_WINDOW_TICKS) forgetTakeoffPeak();
    }

    private void forgetTakeoffPeak() {
        takeoffPeak = null;
        takeoffPeakTime = -1;
    }

    private EnumMap<AlertChannel, Candidate> evaluateCandidates(GpwsSample sample, FlightPhase phase) {
        EnumMap<AlertChannel, Candidate> result = new EnumMap<>(AlertChannel.class);
        result.put(AlertChannel.SENSOR_FAIL, sensorFail(sample));

        boolean ground = phase == FlightPhase.GROUND || (phaseOverride == null && groundQualificationActive);
        result.put(AlertChannel.TERRAIN, ground ? Candidate.inactive()
                : terrain(sample, phase, GpwsConfiguration.envelope(AlertChannel.TERRAIN, phase)));
        result.put(AlertChannel.PULL_UP, ground ? Candidate.inactive()
                : pullUp(sample, GpwsConfiguration.envelope(AlertChannel.PULL_UP, phase)));
        result.put(AlertChannel.SINK_RATE, ground ? Candidate.inactive()
                : sinkRate(sample, GpwsConfiguration.envelope(AlertChannel.SINK_RATE, phase)));
        result.put(AlertChannel.DONT_SINK, ground ? Candidate.inactive()
                : dontSink(sample, phase, GpwsConfiguration.envelope(AlertChannel.DONT_SINK, phase)));
        result.put(AlertChannel.TOO_LOW, ground ? Candidate.inactive()
                : tooLow(sample, phase, GpwsConfiguration.envelope(AlertChannel.TOO_LOW, phase)));
        result.put(AlertChannel.BANK_ANGLE, ground ? Candidate.inactive()
                : bankAngle(sample, GpwsConfiguration.envelope(AlertChannel.BANK_ANGLE, phase)));
        return result;
    }

    private Candidate terrain(GpwsSample sample, FlightPhase phase, GpwsRule rule) {
        if (sample.terrainScannerCount() == 0) return Candidate.unavailable(REASON_NO_SCANNER);
        GpwsRule staticRule = new GpwsRule(phase == FlightPhase.APPROACH ? STATIC_TERRAIN_DISTANCE_APPROACH
                : STATIC_TERRAIN_DISTANCE, 0, 0, rule.hysteresisPercent(), rule.confirmationSamples());
        AlertSeverity severity = null;
        for (GpwsSample.TerrainContact contact : sample.terrainContacts()) {
            if (!contact.threatensFlightPath()) continue;
            severity = worse(severity, contactSeverity(AlertChannel.TERRAIN, contact, rule, staticRule));
        }
        if (severity != null) return Candidate.active(severity);
        return sample.terrainCoverageComplete() ? Candidate.inactive()
                : Candidate.unavailable(REASON_PARTIAL_COVERAGE);
    }

    /**
     * How urgent one contact is. With a known closing speed the measure is the time to reach it
     * ({@code distance / closing speed}, compared with the rule's thresholds in seconds), so a fast aircraft is warned
     * from farther away than a slow one. A contact that is not being approached is no hazard. Without a known speed
     * it falls back to {@code staticRule}'s fixed distances: unknown motion must not hide a known obstacle.
     */
    private AlertSeverity contactSeverity(AlertChannel channel, GpwsSample.TerrainContact contact, GpwsRule timeRule,
                                          GpwsRule staticRule) {
        if (contact.closingSpeed().isEmpty()) {
            return lowerThresholdSeverity(channel, contact.distance(), staticRule);
        }
        double closing = contact.closingSpeed().getAsDouble();
        if (closing < MIN_CLOSING_SPEED) return null;
        return lowerThresholdSeverity(channel, contact.distance() / closing, timeRule);
    }

    private static AlertSeverity worse(AlertSeverity a, AlertSeverity b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.compareTo(b) >= 0 ? a : b;
    }

    private Candidate pullUp(GpwsSample sample, GpwsRule rule) {
        boolean altitudeTrendAvailable = sample.clearance().isPresent() && verticalSpeed != null;
        boolean terrainCoverageAvailable = sample.terrainScannerCount() > 0
                && sample.pullUpTerrainCoverageComplete();
        GpwsRule staticRule = new GpwsRule(0, STATIC_PULL_UP_DISTANCE, 0, rule.hysteresisPercent(),
                rule.confirmationSamples());
        boolean knownTerrainDanger = sample.terrainContacts().stream()
                .anyMatch(contact -> contact.threatensFlightPath()
                        && contact.angleFromForwardDegrees() <= PULL_UP_CONE_HALF_ANGLE
                        && contactSeverity(AlertChannel.PULL_UP, contact, rule, staticRule) != null);
        double timeThreshold = scaledLowThreshold(rule.secondaryWarningThreshold());
        if (currentSeverity(AlertChannel.PULL_UP) == AlertSeverity.WARNING) {
            timeThreshold *= 1 + rule.hysteresisPercent() / 100.0;
        }
        boolean timeToGroundDanger = altitudeTrendAvailable && verticalSpeed < 0
                && lowerValueAtRisk(sample.clearance().getAsDouble() / -verticalSpeed, timeThreshold);
        if (knownTerrainDanger || timeToGroundDanger) return Candidate.active(AlertSeverity.WARNING);
        if (sample.noTerrainBelow()) return Candidate.inactive();
        if (altitudeTrendAvailable || terrainCoverageAvailable) return Candidate.inactive();
        if (sample.clearance().isEmpty()) return Candidate.unavailable(altimeterReason(sample));
        return Candidate.unavailable(REASON_SETTLING);
    }

    private Candidate sinkRate(GpwsSample sample, GpwsRule rule) {
        if (sample.noTerrainBelow()) return Candidate.inactive();
        if (verticalSpeed == null) {
            return Candidate.unavailable(sample.clearance().isEmpty() ? altimeterReason(sample) : REASON_SETTLING);
        }
        return Candidate.fromSeverity(highThresholdSeverity(AlertChannel.SINK_RATE, Math.max(0, -verticalSpeed), rule));
    }

    private Candidate dontSink(GpwsSample sample, FlightPhase phase, GpwsRule rule) {
        if (sample.noTerrainBelow()) return Candidate.inactive();
        if (sample.clearance().isEmpty()) return Candidate.unavailable(altimeterReason(sample));
        if (!departing) return Candidate.inactive();
        boolean takeoffOrClimb = phase == FlightPhase.TAKEOFF || phase == FlightPhase.CLIMB;
        if (!takeoffOrClimb && (takeoffPeak == null || takeoffPeakTime < 0
                || sample.gameTime() - takeoffPeakTime > TAKEOFF_PEAK_WINDOW_TICKS)) return Candidate.inactive();
        if (takeoffPeak == null) return Candidate.unavailable(REASON_SETTLING);
        double lostHeight = Math.max(0, takeoffPeak - height(sample));
        return Candidate.fromSeverity(highThresholdSeverity(AlertChannel.DONT_SINK, lostHeight, rule));
    }

    private Candidate tooLow(GpwsSample sample, FlightPhase phase, GpwsRule rule) {
        if (sample.noTerrainBelow()) return Candidate.inactive();
        if (sample.clearance().isEmpty()) return Candidate.unavailable(altimeterReason(sample));
        // Climbing out of takeoff is not "too low": the aircraft is gaining height. Losing it again is covered by
        // DON'T SINK, and levelling off low drops the phase to cruise/unknown, where this alert applies again.
        boolean takeoffOrClimb = phase == FlightPhase.TAKEOFF || phase == FlightPhase.CLIMB;
        if (takeoffOrClimb && verticalSpeed != null && verticalSpeed > LEVEL_VERTICAL_SPEED) {
            return Candidate.inactive();
        }
        return Candidate.fromSeverity(lowerThresholdSeverity(AlertChannel.TOO_LOW,
                sample.clearance().getAsDouble(), rule));
    }

    private Candidate bankAngle(GpwsSample sample, GpwsRule rule) {
        if (sample.bankAngleDegrees().isEmpty()) return Candidate.unavailable(REASON_NO_ATTITUDE);
        return Candidate.fromSeverity(highThresholdSeverity(AlertChannel.BANK_ANGLE,
                Math.abs(sample.bankAngleDegrees().getAsDouble()), rule));
    }

    private static Candidate sensorFail(GpwsSample sample) {
        boolean failed = sample.networkStatus() != NetworkStatus.CONNECTED || sample.altimeterCount() == 0
                || sample.altimeterFault() || sample.terrainScannerFault();
        return failed ? Candidate.active(AlertSeverity.CAUTION) : Candidate.inactive();
    }

    private static String altimeterReason(GpwsSample sample) {
        return sample.altimeterCount() > 0 && !sample.altimeterFault() ? REASON_NO_CLEARANCE : REASON_NO_ALTIMETER;
    }

    private AlertSeverity lowerThresholdSeverity(AlertChannel channel, double value, GpwsRule rule) {
        AlertSeverity previous = currentSeverity(channel);
        double warning = scaledLowThreshold(rule.warningThreshold());
        double caution = scaledLowThreshold(rule.cautionThreshold());
        double hysteresis = rule.hysteresisPercent() / 100.0;
        if (warning > 0 && value <= warning * (previous == AlertSeverity.WARNING ? 1 + hysteresis : 1)) {
            return AlertSeverity.WARNING;
        }
        if (caution > 0 && value <= caution * (previous != null ? 1 + hysteresis : 1)) {
            return AlertSeverity.CAUTION;
        }
        return null;
    }

    private AlertSeverity highThresholdSeverity(AlertChannel channel, double value, GpwsRule rule) {
        AlertSeverity previous = currentSeverity(channel);
        double warning = scaledHighThreshold(rule.warningThreshold());
        double caution = scaledHighThreshold(rule.cautionThreshold());
        double hysteresis = rule.hysteresisPercent() / 100.0;
        if (warning > 0 && value >= warning * (previous == AlertSeverity.WARNING ? 1 - hysteresis : 1)) {
            return AlertSeverity.WARNING;
        }
        if (caution > 0 && value >= caution * (previous != null ? 1 - hysteresis : 1)) {
            return AlertSeverity.CAUTION;
        }
        return null;
    }

    private double scaledLowThreshold(double value) {
        return value * sensitivityForCurrentEvaluation.lowValueThresholdScale();
    }

    private double scaledHighThreshold(double value) {
        return value * sensitivityForCurrentEvaluation.highValueThresholdScale();
    }

    private static boolean lowerValueAtRisk(double value, double threshold) {
        return threshold > 0 && value <= threshold;
    }

    private AlertReading updateLatch(AlertChannel channel, Candidate candidate, GpwsRule rule, long gameTime) {
        AlertLatch latch = latches.get(channel);
        int required = channel == AlertChannel.PULL_UP && candidate.severity() != null
                && latch.state != AlertState.ACTIVE ? 1 : rule.confirmationSamples();
        return latch.update(channel, candidate, required, gameTime);
    }

    private AlertSeverity currentSeverity(AlertChannel channel) {
        AlertLatch latch = latches.get(channel);
        return latch.state == AlertState.ACTIVE ? latch.severity : null;
    }

    private static AlertReading inactive(AlertChannel channel, long gameTime) {
        return new AlertReading(channel, AlertState.INACTIVE, AlertSeverity.ADVISORY, gameTime);
    }

    private static OptionalDouble optional(Double value) {
        return value == null ? OptionalDouble.empty() : OptionalDouble.of(value);
    }

    /** {@code reasons} explains each UNAVAILABLE (INOP) function with one of the REASON_* ids. */
    public record Evaluation(FlightPhase phase, FlightPhase automaticPhase, OptionalDouble verticalSpeed,
                             Map<AlertChannel, AlertReading> alerts, Map<AlertChannel, String> reasons) {}

    public static final String REASON_NO_ALTIMETER = "no_altimeter";
    public static final String REASON_NO_CLEARANCE = "no_clearance";
    public static final String REASON_NO_SCANNER = "no_scanner";
    public static final String REASON_NO_FRONT_SCANNER = "no_front_scanner";
    public static final String REASON_PARTIAL_COVERAGE = "partial_coverage";
    public static final String REASON_NO_ATTITUDE = "no_attitude";
    /** Waiting for a second altimeter sample to estimate the vertical speed. */
    public static final String REASON_SETTLING = "settling";

    private record Candidate(boolean available, AlertSeverity severity, String reason) {
        static Candidate unavailable(String reason) { return new Candidate(false, null, reason); }
        static Candidate inactive() { return new Candidate(true, null, null); }
        static Candidate active(AlertSeverity severity) { return new Candidate(true, severity, null); }
        static Candidate fromSeverity(AlertSeverity severity) {
            return severity == null ? inactive() : active(severity);
        }
    }

    private static final class AlertLatch {
        private AlertState state = AlertState.UNAVAILABLE;
        private AlertSeverity severity = AlertSeverity.ADVISORY;
        private AlertSeverity candidateSeverity;
        private int candidateCount;

        AlertReading update(AlertChannel channel, Candidate candidate, int confirmations, long gameTime) {
            if (!candidate.available()) {
                state = AlertState.UNAVAILABLE;
                severity = AlertSeverity.ADVISORY;
                candidateSeverity = null;
                candidateCount = 0;
                return new AlertReading(channel, state, severity, gameTime);
            }
            AlertState desiredState = candidate.severity() == null ? AlertState.INACTIVE : AlertState.ACTIVE;
            AlertSeverity desiredSeverity = candidate.severity() == null
                    ? AlertSeverity.ADVISORY : candidate.severity();
            if (state == desiredState && severity == desiredSeverity) {
                candidateSeverity = null;
                candidateCount = 0;
                return new AlertReading(channel, state, severity, gameTime);
            }
            if (candidateSeverity == desiredSeverity) candidateCount++;
            else {
                candidateSeverity = desiredSeverity;
                candidateCount = 1;
            }
            if (candidateCount >= confirmations) {
                state = desiredState;
                severity = desiredSeverity;
                candidateSeverity = null;
                candidateCount = 0;
            }
            return new AlertReading(channel, state, severity, gameTime);
        }

        void forceInactive() {
            state = AlertState.INACTIVE;
            severity = AlertSeverity.ADVISORY;
            candidateSeverity = null;
            candidateCount = 0;
        }
    }
}
