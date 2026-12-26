package com.radaeli.aeronauticsflybyinstruments.sound;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertState;
import com.radaeli.aeronauticsflybyinstruments.sound.CalloutEngine.Action;
import com.radaeli.aeronauticsflybyinstruments.sound.CalloutEngine.Conditions;
import com.radaeli.aeronauticsflybyinstruments.sound.CalloutEngine.Play;
import com.radaeli.aeronauticsflybyinstruments.sound.CalloutEngine.Sample;
import com.radaeli.aeronauticsflybyinstruments.sound.CalloutEngine.Stop;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CalloutEngineTest {
    private final CalloutEngine engine = new CalloutEngine();
    private Conditions conditions = Conditions.DEFAULT;

    private static Sample alerts(AlertChannel... active) {
        return new Sample(active.length == 0 ? EnumSet.noneOf(AlertChannel.class) : EnumSet.of(active[0], active),
                OptionalDouble.empty(), Set.of(), false);
    }

    private static Sample height(double agl, AlertChannel... active) {
        return new Sample(active.length == 0 ? EnumSet.noneOf(AlertChannel.class) : EnumSet.of(active[0], active),
                OptionalDouble.of(agl), Set.of(), false);
    }

    private static Sample systems(String... ids) {
        return new Sample(EnumSet.noneOf(AlertChannel.class), OptionalDouble.empty(), Set.of(ids), false);
    }

    private List<Action> tick(long now, Sample sample) {
        return engine.tick(now, sample, conditions);
    }

    private static Play play(Callout callout) { return new Play(callout, false); }

    private static CalloutSettings settings(Set<Integer> marks, int minimums) {
        return new CalloutSettings(marks, minimums, true, true, true);
    }

    // --- Priority and preemption ---------------------------------------------------------------

    @Test
    void aHigherPriorityCalloutInterruptsTheOnePlaying() {
        assertEquals(List.of(play(Callout.SINK_RATE)), tick(0, alerts(AlertChannel.SINK_RATE)));
        assertEquals(List.of(new Stop(Callout.SINK_RATE), play(Callout.PULL_UP)),
                tick(5, alerts(AlertChannel.SINK_RATE, AlertChannel.PULL_UP)));
        assertEquals(Callout.PULL_UP, engine.playing().orElseThrow());
    }

    @Test
    void aLowerPriorityCalloutWaitsForTheVoice() {
        assertEquals(List.of(play(Callout.TERRAIN_TERRAIN)), tick(0, alerts(AlertChannel.TERRAIN)));
        assertEquals(List.of(), tick(5, alerts(AlertChannel.TERRAIN, AlertChannel.SINK_RATE)));
        assertEquals(List.of(Callout.SINK_RATE), engine.queued());
        int ends = CalloutDurations.ticks(Callout.TERRAIN_TERRAIN);
        assertEquals(List.of(), tick(ends - 1, null));
        assertEquals(List.of(play(Callout.SINK_RATE)), tick(ends, null));
    }

    @Test
    void theQueueFollowsTheCatalogOrder() {
        assertEquals(List.of(play(Callout.PULL_UP)), tick(0, alerts(AlertChannel.PULL_UP, AlertChannel.TERRAIN,
                AlertChannel.TOO_LOW, AlertChannel.SINK_RATE, AlertChannel.DONT_SINK, AlertChannel.BANK_ANGLE)));
        assertEquals(List.of(Callout.TERRAIN_TERRAIN, Callout.TOO_LOW_TERRAIN, Callout.SINK_RATE, Callout.DONT_SINK,
                Callout.BANK_ANGLE_BANK_ANGLE), engine.queued());
        assertTrue(CalloutRank.MINIMUMS.preempts(CalloutRank.ALTITUDE));
        assertTrue(CalloutRank.ALTITUDE.preempts(CalloutRank.CHIME));
        assertTrue(CalloutRank.CHIME.preempts(CalloutRank.CUSTOM));
    }

    @Test
    void onlyPullUpKeepsRepeating() {
        assertEquals(List.of(play(Callout.PULL_UP)), tick(0, alerts(AlertChannel.PULL_UP)));
        assertEquals(List.of(), tick(CalloutEngine.PULL_UP_REPEAT_TICKS - 1, alerts(AlertChannel.PULL_UP)));
        assertEquals(List.of(play(Callout.PULL_UP)), tick(CalloutEngine.PULL_UP_REPEAT_TICKS, null));

        engine.reset();
        assertEquals(List.of(play(Callout.TERRAIN_TERRAIN)), tick(0, alerts(AlertChannel.TERRAIN)));
        for (long now = 5; now <= 400; now += 5) assertEquals(List.of(), tick(now, alerts(AlertChannel.TERRAIN)));
    }

    private static Sample warning(AlertChannel channel) {
        return new Sample(EnumSet.of(channel), EnumSet.of(channel), OptionalDouble.empty(), Set.of(), false, false);
    }

    @Test
    void anAlertSpeaksAgainOnlyWhenItGetsWorse() {
        assertEquals(List.of(play(Callout.BANK_ANGLE_BANK_ANGLE)), tick(0, alerts(AlertChannel.BANK_ANGLE)));
        assertEquals(List.of(), tick(100, alerts(AlertChannel.BANK_ANGLE)));
        assertEquals(List.of(play(Callout.BANK_ANGLE_BANK_ANGLE)), tick(105, warning(AlertChannel.BANK_ANGLE)));
        assertEquals(List.of(), tick(200, alerts(AlertChannel.BANK_ANGLE)));
        assertEquals(List.of(), tick(300, warning(AlertChannel.BANK_ANGLE)));
    }

    @Test
    void anAlertThatComesBackSoonIsTheSameOne() {
        assertEquals(List.of(play(Callout.SINK_RATE)), tick(0, alerts(AlertChannel.SINK_RATE)));
        for (long now = 50; now <= 1000; now += 100) {
            assertEquals(List.of(), tick(now, alerts()));
            assertEquals(List.of(), tick(now + 50, alerts(AlertChannel.SINK_RATE)), "back at " + now);
        }
        tick(1100, alerts());
        assertEquals(List.of(play(Callout.SINK_RATE)),
                tick(1100 + CalloutEngine.QUIET_TICKS, alerts(AlertChannel.SINK_RATE)), "After a calm spell it is new");
    }

    @Test
    void aCalloutCutShortIsSaidAgain() {
        assertEquals(List.of(play(Callout.SINK_RATE)), tick(0, alerts(AlertChannel.SINK_RATE)));
        assertEquals(List.of(new Stop(Callout.SINK_RATE), play(Callout.PULL_UP)),
                tick(5, alerts(AlertChannel.SINK_RATE, AlertChannel.PULL_UP)));
        assertEquals(List.of(), tick(10, alerts(AlertChannel.SINK_RATE)));
        assertEquals(List.of(play(Callout.SINK_RATE)), tick(5 + CalloutDurations.ticks(Callout.PULL_UP), null));
        for (long now = 100; now <= 300; now += 5) assertEquals(List.of(), tick(now, alerts(AlertChannel.SINK_RATE)));
    }

    @Test
    void anAlertThatEndsLeavesTheQueue() {
        tick(0, alerts(AlertChannel.TERRAIN));
        tick(5, alerts(AlertChannel.TERRAIN, AlertChannel.DONT_SINK));
        assertEquals(List.of(Callout.DONT_SINK), engine.queued());
        tick(10, alerts(AlertChannel.TERRAIN));
        assertEquals(List.of(), engine.queued());
    }

    // --- Inhibition, INOP and silence ----------------------------------------------------------

    @Test
    void onlyActiveFunctionsSpeakAndSensorFailNever() {
        var readings = new EnumMap<AlertChannel, AlertReading>(AlertChannel.class);
        readings.put(AlertChannel.TERRAIN, new AlertReading(AlertChannel.TERRAIN, AlertState.ACTIVE, AlertSeverity.CAUTION, 0));
        readings.put(AlertChannel.PULL_UP, new AlertReading(AlertChannel.PULL_UP, AlertState.INHIBITED, AlertSeverity.WARNING, 0));
        readings.put(AlertChannel.SINK_RATE, new AlertReading(AlertChannel.SINK_RATE, AlertState.UNAVAILABLE, AlertSeverity.ADVISORY, 0));
        readings.put(AlertChannel.SENSOR_FAIL, new AlertReading(AlertChannel.SENSOR_FAIL, AlertState.ACTIVE, AlertSeverity.CAUTION, 0));
        assertEquals(Set.of(AlertChannel.TERRAIN), CalloutEngine.activeChannels(readings));

        assertEquals(List.of(), tick(0, alerts(AlertChannel.SENSOR_FAIL)));
        assertEquals(List.of(), tick(100, alerts(AlertChannel.SENSOR_FAIL)));
    }

    @Test
    void silenceMutesTheAlertsButNotPullUp() {
        conditions = new Conditions(CalloutSettings.DEFAULTS, true, false);
        assertEquals(List.of(play(Callout.PULL_UP)), tick(0, alerts(AlertChannel.PULL_UP, AlertChannel.TERRAIN)));
        assertEquals(List.of(), engine.queued());
        assertEquals(List.of(), tick(20, alerts(AlertChannel.PULL_UP, AlertChannel.TERRAIN)));
        assertEquals(List.of(play(Callout.PULL_UP)), tick(30, null), "PULL UP keeps repeating while silenced");

        // The silence ends: the alert first heard under it is announced now.
        conditions = Conditions.DEFAULT;
        assertEquals(List.of(play(Callout.TERRAIN_TERRAIN)), tick(50, null));
    }

    @Test
    void theServerMayLetSilenceMutePullUpToo() {
        conditions = new Conditions(CalloutSettings.DEFAULTS, true, true);
        assertEquals(List.of(), tick(0, alerts(AlertChannel.PULL_UP)));
        assertEquals(List.of(), tick(40, alerts(AlertChannel.PULL_UP)));
    }

    @Test
    void silencingCutsTheAlertPlayingButNotHeightCallouts() {
        assertEquals(List.of(play(Callout.TERRAIN_TERRAIN)), tick(0, height(60, AlertChannel.TERRAIN)));
        conditions = new Conditions(CalloutSettings.DEFAULTS, true, false);
        assertEquals(List.of(new Stop(Callout.TERRAIN_TERRAIN)), tick(5, null));
        assertEquals(List.of(play(Callout.ALTITUDE_50)), tick(10, height(50, AlertChannel.TERRAIN)));
    }

    @Test
    void groupsSwitchedOffStayQuiet() {
        conditions = new Conditions(new CalloutSettings(CalloutSettings.DEFAULT_MARKS, 0, false, true, true), false, false);
        assertEquals(List.of(), tick(0, alerts(AlertChannel.PULL_UP, AlertChannel.TERRAIN)));
        assertEquals(List.of(play(Callout.BANK_ANGLE_BANK_ANGLE)), tick(5, alerts(AlertChannel.BANK_ANGLE)));

        engine.reset();
        conditions = new Conditions(new CalloutSettings(CalloutSettings.DEFAULT_MARKS, 0, true, false, true), false, false);
        assertEquals(List.of(play(Callout.SINK_RATE)), tick(0, alerts(AlertChannel.BANK_ANGLE, AlertChannel.SINK_RATE)));
        assertEquals(List.of(), engine.queued());
    }

    // --- Altitude marks ------------------------------------------------------------------------

    @Test
    void marksSpeakOnceDescendingAndReArmFiveBlocksAbove() {
        assertEquals(List.of(), tick(0, height(60)));
        assertEquals(List.of(), tick(20, height(52)));
        assertEquals(List.of(play(Callout.ALTITUDE_50)), tick(40, height(50)));
        assertEquals(List.of(play(Callout.ALTITUDE_40)), tick(60, height(39.5)));
        // Noise around the mark: nothing until the aircraft climbs back above 45.
        for (double agl : new double[] {41, 39, 44.9, 40, 38}) {
            assertEquals(List.of(), tick(engineTime += 20, height(agl)), "at " + agl);
        }
        assertEquals(List.of(), tick(engineTime += 20, height(45)));
        assertEquals(List.of(play(Callout.ALTITUDE_40)),
                tick(engineTime += CalloutEngine.MARK_QUIET_TICKS, height(40)));
    }

    @Test
    void aMarkIsNotRepeatedWithinThirtySeconds() {
        tick(0, height(60));
        assertEquals(List.of(play(Callout.ALTITUDE_20)), tick(20, height(20)));
        for (long now = 100; now < CalloutEngine.MARK_QUIET_TICKS; now += 100) {
            tick(now, height(40));
            assertEquals(List.of(), tick(now + 50, height(20)), "at " + now);
        }
        // A lower mark is news even while the higher one is quiet.
        assertEquals(List.of(play(Callout.ALTITUDE_10)), tick(600, height(10)));
        tick(700, height(40));
        assertEquals(List.of(play(Callout.ALTITUDE_20)), tick(750, height(20)));
    }

    @Test
    void lowAltitudeModeLeavesOutTheHeightCalloutsButNotMinimums() {
        conditions = new Conditions(settings(CalloutSettings.DEFAULT_MARKS, 15), false, false);
        tick(0, low(60));
        assertEquals(List.of(), tick(20, low(40)));
        assertEquals(List.of(play(Callout.APPROACHING_MINIMUMS)), tick(40, low(25)));
        assertEquals(List.of(), tick(100, low(19)));
        assertEquals(List.of(play(Callout.MINIMUMS)), tick(120, low(15)));
    }

    private static Sample low(double agl) {
        return new Sample(EnumSet.noneOf(AlertChannel.class), Set.of(), OptionalDouble.of(agl), Set.of(), false, true);
    }

    private long engineTime = 100;

    @Test
    void onlyTheMarksTurnedOnSpeak() {
        tick(0, height(120));
        assertEquals(List.of(), tick(20, height(99)), "100 is off by default");
        assertEquals(List.of(play(Callout.ALTITUDE_20)), tick(40, height(10.5)));
        assertEquals(List.of(play(Callout.ALTITUDE_10)), tick(60, height(4)), "5 is off by default");

        engine.reset();
        conditions = new Conditions(settings(Set.of(100, 5), 0), false, false);
        tick(0, height(120));
        assertEquals(List.of(play(Callout.ALTITUDE_100)), tick(20, height(99)));
        assertEquals(List.of(), tick(40, height(50)));
        assertEquals(List.of(play(Callout.ALTITUDE_5)), tick(60, height(4)));
    }

    @Test
    void passingSeveralMarksAtOnceSpeaksTheLowest() {
        tick(0, height(60));
        assertEquals(List.of(play(Callout.ALTITUDE_20)), tick(5, height(18)));
        assertEquals(List.of(), engine.queued());
    }

    @Test
    void aParkedAircraftSaysNothing() {
        assertEquals(List.of(), tick(0, height(1)));
        assertEquals(List.of(), tick(20, height(0.5)));
        assertEquals(List.of(), tick(40, height(3)));
    }

    @Test
    void lateHeightCalloutsAreDropped() {
        assertEquals(List.of(play(Callout.TERRAIN_TERRAIN)), tick(0, height(60, AlertChannel.TERRAIN)));
        tick(5, height(50, AlertChannel.TERRAIN));
        assertEquals(List.of(Callout.ALTITUDE_50), engine.queued());
        // TERRAIN, TERRAIN ends at 28: "50" waited 23 ticks, more than a second.
        assertEquals(List.of(), tick(CalloutDurations.ticks(Callout.TERRAIN_TERRAIN), null));
        assertEquals(List.of(), engine.queued());
    }

    @Test
    void aSlightlyLateHeightCalloutStillSpeaks() {
        tick(0, height(60, AlertChannel.TERRAIN));
        int ends = CalloutDurations.ticks(Callout.TERRAIN_TERRAIN);
        // Queued 15 ticks before the terrain voice ends, so it waits 15 ticks: late, but inside STALE_TICKS.
        tick(ends - 15, height(50, AlertChannel.TERRAIN));
        assertEquals(List.of(play(Callout.ALTITUDE_50)), tick(ends, null));
    }

    // --- Minimums ------------------------------------------------------------------------------

    @Test
    void minimumsSpeakOncePerApproachWithHysteresis() {
        conditions = new Conditions(settings(Set.of(), 20), false, false);
        assertEquals(List.of(), tick(0, height(60)));
        assertEquals(List.of(), tick(20, height(31)));
        assertEquals(List.of(play(Callout.APPROACHING_MINIMUMS)), tick(40, height(30)));
        assertEquals(List.of(), tick(80, height(25)));
        assertEquals(List.of(play(Callout.MINIMUMS)), tick(100, height(20)));
        for (double agl : new double[] {22, 19, 25, 20, 34, 29, 18}) {
            assertEquals(List.of(), tick(engineTime += 40, height(agl)), "at " + agl);
        }
        // Go around: above 35 a new approach starts.
        assertEquals(List.of(), tick(engineTime += 40, height(36)));
        assertEquals(List.of(play(Callout.APPROACHING_MINIMUMS)), tick(engineTime += 40, height(29)));
        assertEquals(List.of(play(Callout.MINIMUMS)), tick(engineTime += 40, height(19)));
    }

    @Test
    void aFastDescentSkipsApproachingAndMinimumsStandsForTheMark() {
        conditions = new Conditions(settings(CalloutSettings.DEFAULT_MARKS, 20), false, false);
        tick(0, height(60));
        assertEquals(List.of(play(Callout.MINIMUMS)), tick(5, height(19)));
        assertEquals(List.of(), engine.queued(), "No APPROACHING and no \"20\" after MINIMUMS");
    }

    @Test
    void minimumsOffOrChangedBelowDoNotSpeak() {
        conditions = new Conditions(settings(Set.of(), 0), false, false);
        tick(0, height(60));
        assertEquals(List.of(), tick(20, height(10)));
        // Set while already low: armed only after the next climb.
        conditions = new Conditions(settings(Set.of(), 20), false, false);
        assertEquals(List.of(), tick(40, height(25)));
        assertEquals(List.of(), tick(60, height(15)));
    }

    // --- Systems, self-test and scripts -------------------------------------------------------

    @Test
    void theChimeSoundsOncePerNewSystemsAlert() {
        assertEquals(List.of(), tick(0, systems("probe:fuel")), "Already on when first seen");
        assertEquals(List.of(play(Callout.MASTER_CAUTION)), tick(20, systems("probe:fuel", "overstress")));
        assertEquals(List.of(), tick(60, systems("probe:fuel", "overstress")));
        tick(80, systems());
        assertEquals(List.of(play(Callout.MASTER_CAUTION)), tick(100, systems("overstress")));

        engine.reset();
        conditions = new Conditions(new CalloutSettings(Set.of(), 0, true, true, false), false, false);
        tick(0, systems());
        assertEquals(List.of(), tick(20, systems("overstress")));
    }

    @Test
    void theSelfTestEndsWithTestOkAndItsAlertsNeverSpeak() {
        var all = EnumSet.allOf(AlertChannel.class);
        assertEquals(List.of(), tick(0, new Sample(all, OptionalDouble.empty(), Set.of(), true)));
        assertEquals(List.of(), tick(30, new Sample(all, OptionalDouble.empty(), Set.of(), true)));
        assertEquals(List.of(play(Callout.GPWS_TEST_OK)), tick(60, alerts()));
        assertEquals(List.of(), tick(200, alerts()));
    }

    @Test
    void scriptCalloutsComeLastAndNeverExpire() {
        assertTrue(engine.requestCustom(Callout.ALTITUDE_50, 0));
        assertEquals(List.of(new Play(Callout.ALTITUDE_50, true)), tick(0, null));
        // Anything the engine says on its own interrupts a script's callout.
        assertEquals(List.of(new Stop(Callout.ALTITUDE_50), play(Callout.SINK_RATE)), tick(5, alerts(AlertChannel.SINK_RATE)));

        engine.reset();
        tick(0, alerts(AlertChannel.TERRAIN));
        assertTrue(engine.requestCustom(Callout.MINIMUMS, 1));
        assertFalse(engine.requestCustom(Callout.MINIMUMS, 2), "The same request is already waiting");
        assertEquals(List.of(new Play(Callout.MINIMUMS, true)), tick(CalloutDurations.ticks(Callout.TERRAIN_TERRAIN), null));
    }

    @Test
    void theQueueIsBounded() {
        tick(0, alerts(AlertChannel.PULL_UP));
        int accepted = 0;
        for (Callout callout : Callout.values()) if (engine.requestCustom(callout, 1)) accepted++;
        assertEquals(CalloutEngine.MAX_QUEUE, accepted);
    }
}
