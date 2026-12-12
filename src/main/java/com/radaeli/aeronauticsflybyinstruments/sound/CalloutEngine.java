package com.radaeli.aeronauticsflybyinstruments.sound;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading;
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
 *   <li>GPWS alerts speak when they start and repeat while active (PULL UP every 1.5 s, the others every 3 s; BANK
 *       ANGLE only once). SENSOR FAIL never speaks. Inhibited functions are not ACTIVE, so they never speak.</li>
 *   <li>Altitude marks speak once when the height above ground falls to the mark, and re-arm only after climbing
 *       {@link #MARK_HYSTERESIS} blocks above it. Minimums: APPROACHING at minimums + {@link #APPROACHING_OFFSET},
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
    public static final int ALERT_REPEAT_TICKS = 60;
    /** Most callouts waiting at once; further requests are refused. */
    public static final int MAX_QUEUE = 8;

    /**
     * What the computer saw at one evaluation: the GPWS functions ACTIVE now (see {@link #activeChannels}), the height
     * above ground (empty without a reading), the ids of the active Systems alerts and whether a self-test runs.
     */
    public record Sample(Set<AlertChannel> active, OptionalDouble agl, Set<String> systemAlerts, boolean testing) {
        public Sample {
            active = active.isEmpty() ? EnumSet.noneOf(AlertChannel.class) : EnumSet.copyOf(active);
            agl = agl == null ? OptionalDouble.empty() : agl;
            systemAlerts = Set.copyOf(systemAlerts);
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

    private record Playing(Callout callout, CalloutRank rank, long endsAt, AlertChannel channel, boolean custom) {}

    private record AlertVoice(Callout entry, Callout repeat, int interval) {}

    private static final Map<AlertChannel, AlertVoice> VOICES = new EnumMap<>(Map.of(
            AlertChannel.PULL_UP, new AlertVoice(Callout.PULL_UP, Callout.PULL_UP, PULL_UP_REPEAT_TICKS),
            AlertChannel.TERRAIN, new AlertVoice(Callout.TERRAIN_TERRAIN, Callout.TERRAIN, ALERT_REPEAT_TICKS),
            AlertChannel.TOO_LOW, new AlertVoice(Callout.TOO_LOW_TERRAIN, Callout.TOO_LOW_TERRAIN, ALERT_REPEAT_TICKS),
            AlertChannel.SINK_RATE, new AlertVoice(Callout.SINK_RATE, Callout.SINK_RATE, ALERT_REPEAT_TICKS),
            AlertChannel.DONT_SINK, new AlertVoice(Callout.DONT_SINK, Callout.DONT_SINK, ALERT_REPEAT_TICKS),
            AlertChannel.BANK_ANGLE, new AlertVoice(Callout.BANK_ANGLE_BANK_ANGLE, null, 0)));

    /** GPWS functions in priority order (the order {@link CalloutRank} gives them). */
    private static final List<AlertChannel> ALERT_ORDER = List.of(AlertChannel.PULL_UP, AlertChannel.TERRAIN,
            AlertChannel.TOO_LOW, AlertChannel.SINK_RATE, AlertChannel.DONT_SINK, AlertChannel.BANK_ANGLE);

    private final List<Pending> pending = new ArrayList<>();
    private Playing current;
    private long order;
    private final EnumSet<AlertChannel> active = EnumSet.noneOf(AlertChannel.class);
    private final EnumSet<AlertChannel> announced = EnumSet.noneOf(AlertChannel.class);
    private final EnumMap<AlertChannel, Long> nextRepeat = new EnumMap<>(AlertChannel.class);
    private final Set<Integer> armedMarks = new TreeSet<>();
    private boolean heightKnown;
    private int armedMinimums = -1;
    private boolean approachingArmed;
    private boolean minimumsArmed;
    private Set<String> systemAlerts = Set.of();
    private boolean systemsKnown;
    private boolean testing;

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
        active.clear();
        announced.clear();
        nextRepeat.clear();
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
            active.clear();
            announced.clear();
            nextRepeat.clear();
            pending.removeIf(item -> item.channel() != null);
        } else {
            if (testing) {
                testing = false;
                enqueue(Callout.GPWS_TEST_OK, Callout.GPWS_TEST_OK.rank(), now, null);
            }
            active.clear();
            for (AlertChannel channel : sample.active()) if (VOICES.containsKey(channel)) active.add(channel);
            announced.retainAll(active);
            nextRepeat.keySet().retainAll(active);
            pending.removeIf(item -> item.channel() != null && !active.contains(item.channel()));
        }
        if (sample.agl().isPresent()) takeHeight(now, sample.agl().getAsDouble(), settings);
        takeSystems(now, sample.systemAlerts(), settings);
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
        if (lowest != null && !minimums) {
            pending.removeIf(item -> item.rank() == CalloutRank.ALTITUDE);
            Callout.altitude(lowest).ifPresent(callout -> enqueue(callout, CalloutRank.ALTITUDE, now, null));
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
            AlertVoice voice = VOICES.get(channel);
            CalloutRank rank = voice.entry().rank();
            if (announced.add(channel)) {
                enqueue(voice.entry(), rank, now, channel);
                if (voice.interval() > 0) nextRepeat.put(channel, now + voice.interval());
            } else if (voice.interval() > 0 && now >= nextRepeat.getOrDefault(channel, Long.MAX_VALUE)) {
                enqueue(voice.repeat(), rank, now, channel);
                nextRepeat.put(channel, now + voice.interval());
            }
        }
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
        }
        pending.remove(best);
        boolean custom = best.rank() == CalloutRank.CUSTOM;
        current = new Playing(best.callout(), best.rank(), now + CalloutDurations.ticks(best.callout()),
                best.channel(), custom);
        actions.add(new Play(best.callout(), custom));
    }

    private static final Comparator<Pending> PRIORITY = Comparator.comparing(Pending::rank)
            .thenComparingLong(Pending::queuedAt).thenComparingLong(Pending::order);
}
