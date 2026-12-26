package com.radaeli.aeronauticsflybyinstruments.sound;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeSet;

/**
 * Voice of one avionics network, run by the Avionics Computer that owns the GPWS state. Pure logic: it is fed the
 * computer's samples and the game time and answers with what to play or cut, so it is tested without Minecraft.
 *
 * <ul>
 *   <li>One callout at a time. A queued callout of a higher {@link CalloutRank} interrupts the one playing (a
 *       {@link Stop} then a {@link Play}); otherwise it waits for {@link CalloutDurations} to run out.</li>
 *   <li>PULL UP speaks when it starts and every 1.5 s while active. Every other GPWS alert speaks once, and again only
 *       if it gets worse (CAUTION to WARNING). One that clears and comes back within {@link #QUIET_TICKS} is the same
 *       alert. A callout cut short by a more urgent one is said again if it still applies. SENSOR FAIL never speaks.
 *       Inhibited functions are not ACTIVE, so they never speak.</li>
 *   <li>Altitude marks speak when the height above ground falls to the mark, re-arm only after climbing
 *       {@link #MARK_HYSTERESIS} blocks above it, and are not repeated within {@link #MARK_QUIET_TICKS}. Low altitude
 *       mode leaves them out. Minimums: APPROACHING at minimums + {@link #APPROACHING_OFFSET},
 *       then MINIMUMS, once per approach; both re-arm above minimums + offset + {@link #MINIMUMS_HYSTERESIS}.</li>
 *   <li>Height callouts more than {@link #STALE_TICKS} late are dropped.</li>
 *   <li>Panel silence mutes the GPWS alert callouts, but not PULL UP unless the server config says so. An alert first
 *       heard while silenced is announced when the silence ends.</li>
 *   <li>One Master Caution chime per new Systems alert; GPWS TEST OK when the self-test ends.</li>
 * </ul>
 */
public final class CalloutEngine {
    /** Height callouts later than this (about one second) are dropped. */
    public static final int STALE_TICKS = 20;
    /** Blocks above a mark the aircraft must climb before that mark speaks again. */
    public static final int MARK_HYSTERESIS = 5;
    /** APPROACHING MINIMUMS speaks this many blocks above the minimums. */
    public static final int APPROACHING_OFFSET = 10;
    /** Blocks above the approaching height that start a new approach (both minimums callouts re-arm). */
    public static final int MINIMUMS_HYSTERESIS = 5;
    public static final int PULL_UP_REPEAT_TICKS = 30;
    /** How long an alert must stay clear before it counts as a new one. */
    public static final int QUIET_TICKS = 200;
    /** How long an altitude mark stays quiet after it was said. */
    public static final int MARK_QUIET_TICKS = 600;
    /** Most callouts waiting at once; further requests are refused. */
    public static final int MAX_QUEUE = 8;

    /**
     * What the computer saw at one evaluation: the GPWS functions ACTIVE now (see {@link #activeChannels}) and which of
     * them are at WARNING, the height above ground (empty without a reading), the ids of the active Systems alerts,
     * whether a self-test runs and whether low altitude mode is on.
     */
    public record Sample(Set<AlertChannel> active, Set<AlertChannel> warnings, OptionalDouble agl,
                         Set<String> systemAlerts, boolean testing, boolean lowAltitude) {
        public Sample {
            active = copy(active);
            warnings = copy(warnings);
            agl = agl == null ? OptionalDouble.empty() : agl;
            systemAlerts = Set.copyOf(systemAlerts);
        }

        /** Cautions only, outside low altitude mode. */
        public Sample(Set<AlertChannel> active, OptionalDouble agl, Set<String> systemAlerts, boolean testing) {
            this(active, Set.of(), agl, systemAlerts, testing, false);
        }

        private static Set<AlertChannel> copy(Set<AlertChannel> channels) {
            return channels.isEmpty() ? EnumSet.noneOf(AlertChannel.class) : EnumSet.copyOf(channels);
        }
    }

    /** The speaker's settings and the panel state, read every tick. */
    public record Conditions(CalloutSettings settings, boolean silenced, boolean silenceMutesPullUp) {
        public static final Conditions DEFAULT = new Conditions(CalloutSettings.DEFAULTS, false, false);
    }

    public sealed interface Action permits Play, Stop {
        Callout callout();
    }

    /** Start speaking {@code callout}; {@code custom} when a script asked for it. */
    public record Play(Callout callout, boolean custom) implements Action {}

    /** Cut {@code callout}, which is still playing. */
    public record Stop(Callout callout) implements Action {}

    private record Pending(Callout callout, CalloutRank rank, long queuedAt, long order, AlertChannel channel) {}

    private record Playing(Callout callout, CalloutRank rank, long endsAt, AlertChannel channel, boolean custom,
                           int saidBefore) {}

    private static final Map<AlertChannel, Callout> VOICES = new EnumMap<>(Map.of(
            AlertChannel.PULL_UP, Callout.PULL_UP,
            AlertChannel.TERRAIN, Callout.TERRAIN_TERRAIN,
            AlertChannel.TOO_LOW, Callout.TOO_LOW_TERRAIN,
            AlertChannel.SINK_RATE, Callout.SINK_RATE,
            AlertChannel.DONT_SINK, Callout.DONT_SINK,
            AlertChannel.BANK_ANGLE, Callout.BANK_ANGLE_BANK_ANGLE));

    /** GPWS functions in priority order (the order {@link CalloutRank} gives them). */
    private static final List<AlertChannel> ALERT_ORDER = List.of(AlertChannel.PULL_UP, AlertChannel.TERRAIN,
            AlertChannel.TOO_LOW, AlertChannel.SINK_RATE, AlertChannel.DONT_SINK, AlertChannel.BANK_ANGLE);

    private final List<Pending> pending = new ArrayList<>();
    private Playing current;
    private long order;
    private final EnumSet<AlertChannel> active = EnumSet.noneOf(AlertChannel.class);
    private final EnumSet<AlertChannel> warnings = EnumSet.noneOf(AlertChannel.class);
    /** The level each alert was last heard at: {@link #CAUTION_LEVEL} or {@link #WARNING_LEVEL}. */
    private final EnumMap<AlertChannel, Integer> said = new EnumMap<>(AlertChannel.class);
    private final EnumMap<AlertChannel, Long> clearedAt = new EnumMap<>(AlertChannel.class);
    private boolean pullUpAnnounced;
    private long nextPullUp;
    private final EnumMap<Callout, Long> markSaidAt = new EnumMap<>(Callout.class);
    private boolean lowAltitude;
    private final Set<Integer> armedMarks = new TreeSet<>();
    private boolean heightKnown;
    private int armedMinimums = -1;
    private boolean approachingArmed;
    private boolean minimumsArmed;
    private Set<String> systemAlerts = Set.of();
    private boolean systemsKnown;
    private boolean testing;

    private static final int CAUTION_LEVEL = 1;
    private static final int WARNING_LEVEL = 2;

    /** The functions of {@link #activeChannels} that are at WARNING. */
    public static Set<AlertChannel> warningChannels(Map<AlertChannel, AlertReading> alerts) {
        Set<AlertChannel> result = activeChannels(alerts);
        result.removeIf(channel -> alerts.get(channel).severity() != AlertSeverity.WARNING);
        return result;
    }

    /**
     * The GPWS functions that speak from a set of readings: only ACTIVE ones, so an inhibited function (one by one or
     * all at once) or one without input stays quiet. SENSOR FAIL is left out: it only lights lamps.
     */
    public static Set<AlertChannel> activeChannels(Map<AlertChannel, AlertReading> alerts) {
        EnumSet<AlertChannel> result = EnumSet.noneOf(AlertChannel.class);
        alerts.forEach((channel, reading) -> {
            if (channel != AlertChannel.SENSOR_FAIL && reading != null && reading.state() == AlertState.ACTIVE) {
                result.add(channel);
            }
        });
        return result;
    }

    /** The callout playing now, if any (as of the last tick). */
    public Optional<Callout> playing() {
        return Optional.ofNullable(current).map(Playing::callout);
    }

    /** Callouts waiting, best first. */
    public List<Callout> queued() {
        return pending.stream().sorted(PRIORITY).map(Pending::callout).toList();
    }

    /** Forgets everything: the queue, the playing callout and what was already announced. */
    public void reset() {
        pending.clear();
        current = null;
        forgetAlerts();
        markSaidAt.clear();
        lowAltitude = false;
        armedMarks.clear();
        heightKnown = false;
        armedMinimums = -1;
        approachingArmed = false;
        minimumsArmed = false;
        systemAlerts = Set.of();
        systemsKnown = false;
        testing = false;
    }

    /**
     * A script's announcement: queued with the lowest priority. False when the queue is full or the same
     * announcement is already waiting.
     */
    public boolean requestCustom(Callout callout, long now) {
        if (callout == null || pending.size() >= MAX_QUEUE) return false;
        if (pending.stream().anyMatch(item -> item.callout() == callout && item.rank() == CalloutRank.CUSTOM)) {
            return false;
        }
        pending.add(new Pending(callout, CalloutRank.CUSTOM, now, order++, null));
        return true;
    }

    /**
     * Advances the voice to {@code now}. {@code sample} is the computer's new evaluation, or null between evaluations.
     * Returns what to stop and play, in order.
     */
    public List<Action> tick(long now, Sample sample, Conditions conditions) {
        if (conditions == null) conditions = Conditions.DEFAULT;
        List<Action> actions = new ArrayList<>();
        if (current != null && now >= current.endsAt()) current = null;
        if (sample != null) takeSample(now, sample, conditions.settings());
        announceAlerts(now, conditions);
        enforceSilence(conditions, actions);
        pending.removeIf(item -> item.rank().expires() && now - item.queuedAt() > STALE_TICKS);
        startNext(now, actions);
        return actions;
    }

    private void takeSample(long now, Sample sample, CalloutSettings settings) {
        if (sample.testing()) {
            // The self-test drives every function to WARNING: nothing of it is a real alert.
            testing = true;
            forgetAlerts();
            pending.removeIf(item -> item.channel() != null);
        } else {
            if (testing) {
                testing = false;
                enqueue(Callout.GPWS_TEST_OK, Callout.GPWS_TEST_OK.rank(), now, null);
            }
            takeAlerts(now, sample);
        }
        lowAltitude = sample.lowAltitude();
        if (lowAltitude) pending.removeIf(item -> item.rank() == CalloutRank.ALTITUDE);
        if (sample.agl().isPresent()) takeHeight(now, sample.agl().getAsDouble(), settings);
        takeSystems(now, sample.systemAlerts(), settings);
    }

    private void takeAlerts(long now, Sample sample) {
        for (AlertChannel channel : VOICES.keySet()) {
            boolean was = active.contains(channel);
            boolean is = sample.active().contains(channel);
            if (was && !is) clearedAt.put(channel, now);
            if (!was && is && now - clearedAt.getOrDefault(channel, now) >= QUIET_TICKS) said.remove(channel);
            if (is) active.add(channel); else active.remove(channel);
        }
        warnings.clear();
        warnings.addAll(sample.warnings());
        if (!active.contains(AlertChannel.PULL_UP)) pullUpAnnounced = false;
        pending.removeIf(item -> item.channel() != null && !active.contains(item.channel()));
    }

    private void forgetAlerts() {
        active.clear();
        warnings.clear();
        said.clear();
        clearedAt.clear();
        pullUpAnnounced = false;
    }

    private void takeHeight(long now, double agl, CalloutSettings settings) {
        if (!heightKnown) {
            // The first reading only arms what lies below: a parked aircraft says nothing.
            heightKnown = true;
            for (int mark : Callout.ALTITUDE_MARKS) if (agl >= mark + MARK_HYSTERESIS) armedMarks.add(mark);
        }
        boolean minimums = takeMinimums(now, agl, settings.minimums());
        Integer lowest = null;
        for (int mark : Callout.ALTITUDE_MARKS) {
            if (agl >= mark + MARK_HYSTERESIS) {
                armedMarks.add(mark);
            } else if (agl <= mark && armedMarks.remove(mark) && settings.marks().contains(mark)) {
                // Several marks passed in one sample: only the lowest one is still true.
                if (lowest == null || mark < lowest) lowest = mark;
            }
        }
        if (lowest != null && !minimums && !lowAltitude) {
            pending.removeIf(item -> item.rank() == CalloutRank.ALTITUDE);
            Callout.altitude(lowest)
                    .filter(callout -> !markSaidAt.containsKey(callout)
                            || now - markSaidAt.get(callout) >= MARK_QUIET_TICKS)
                    .ifPresent(callout -> enqueue(callout, CalloutRank.ALTITUDE, now, null));
        }
    }

    /** Returns whether MINIMUMS was queued now (it then stands for any mark passed in the same sample). */
    private boolean takeMinimums(long now, double agl, int minimums) {
        if (minimums <= 0) {
            armedMinimums = minimums;
            approachingArmed = minimumsArmed = false;
            return false;
        }
        double reset = minimums + APPROACHING_OFFSET + MINIMUMS_HYSTERESIS;
        if (minimums != armedMinimums) {
            armedMinimums = minimums;
            approachingArmed = minimumsArmed = agl >= reset;
            return false;
        }
        if (agl >= reset) approachingArmed = minimumsArmed = true;
        if (minimumsArmed && agl <= minimums) {
            minimumsArmed = approachingArmed = false;
            pending.removeIf(item -> item.callout() == Callout.APPROACHING_MINIMUMS);
            enqueue(Callout.MINIMUMS, CalloutRank.MINIMUMS, now, null);
            return true;
        }
        if (approachingArmed && agl <= minimums + APPROACHING_OFFSET) {
            approachingArmed = false;
            enqueue(Callout.APPROACHING_MINIMUMS, CalloutRank.MINIMUMS, now, null);
        }
        return false;
    }

    private void takeSystems(long now, Set<String> alerts, CalloutSettings settings) {
        Set<String> added = new HashSet<>(alerts);
        added.removeAll(systemAlerts);
        // Alerts already on when the engine first looks are not new.
        if (systemsKnown && !added.isEmpty() && settings.systemsChime()) {
            enqueue(Callout.MASTER_CAUTION, CalloutRank.CHIME, now, null);
        }
        systemsKnown = true;
        systemAlerts = Set.copyOf(alerts);
    }

    private void announceAlerts(long now, Conditions conditions) {
        for (AlertChannel channel : ALERT_ORDER) {
            if (!active.contains(channel) || !speaks(channel, conditions)) continue;
            Callout callout = VOICES.get(channel);
            if (channel == AlertChannel.PULL_UP) {
                // Imminent danger keeps calling for as long as it holds.
                if (pullUpAnnounced && now < nextPullUp) continue;
                pullUpAnnounced = true;
                nextPullUp = now + PULL_UP_REPEAT_TICKS;
            } else if (level(channel) <= said.getOrDefault(channel, 0)) {
                continue;
            }
            enqueue(callout, callout.rank(), now, channel);
        }
    }

    private int level(AlertChannel channel) {
        return warnings.contains(channel) ? WARNING_LEVEL : CAUTION_LEVEL;
    }

    /** Whether an alert may speak now: its group is on and the panel silence does not cover it. */
    static boolean speaks(AlertChannel channel, Conditions conditions) {
        CalloutSettings settings = conditions.settings();
        boolean group = channel == AlertChannel.BANK_ANGLE ? settings.bankAngle() : settings.gpws();
        return group && !muted(channel, conditions);
    }

    private static boolean muted(AlertChannel channel, Conditions conditions) {
        return conditions.silenced() && (channel != AlertChannel.PULL_UP || conditions.silenceMutesPullUp());
    }

    private void enforceSilence(Conditions conditions, List<Action> actions) {
        pending.removeIf(item -> item.channel() != null && !speaks(item.channel(), conditions));
        if (current != null && current.channel() != null && !speaks(current.channel(), conditions)) {
            actions.add(new Stop(current.callout()));
            current = null;
        }
    }

    private void enqueue(Callout callout, CalloutRank rank, long now, AlertChannel channel) {
        if (current != null && current.callout() == callout && !current.custom()) return;
        if (pending.stream().anyMatch(item -> item.callout() == callout && item.rank() == rank)) return;
        if (pending.size() >= MAX_QUEUE) {
            // A full queue gives way to the more urgent callout: the least urgent waiting one goes.
            Pending worst = pending.stream().max(PRIORITY).orElseThrow();
            if (!rank.preempts(worst.rank())) return;
            pending.remove(worst);
        }
        pending.add(new Pending(callout, rank, now, order++, channel));
    }

    private void startNext(long now, List<Action> actions) {
        Pending best = pending.stream().min(PRIORITY).orElse(null);
        if (best == null) return;
        if (current != null) {
            if (!best.rank().preempts(current.rank())) return;
            actions.add(new Stop(current.callout()));
            // Cut short, so not heard: it is owed again once the voice is free.
            if (current.channel() != null) said.put(current.channel(), current.saidBefore());
        }
        pending.remove(best);
        boolean custom = best.rank() == CalloutRank.CUSTOM;
        int saidBefore = 0;
        if (best.channel() != null) {
            saidBefore = said.getOrDefault(best.channel(), 0);
            said.merge(best.channel(), level(best.channel()), Math::max);
        } else if (best.rank() == CalloutRank.ALTITUDE) {
            markSaidAt.put(best.callout(), now);
        }
        current = new Playing(best.callout(), best.rank(), now + CalloutDurations.ticks(best.callout()),
                best.channel(), custom, saidBefore);
        actions.add(new Play(best.callout(), custom));
    }

    private static final Comparator<Pending> PRIORITY = Comparator.comparing(Pending::rank)
            .thenComparingLong(Pending::queuedAt).thenComparingLong(Pending::order);
}
