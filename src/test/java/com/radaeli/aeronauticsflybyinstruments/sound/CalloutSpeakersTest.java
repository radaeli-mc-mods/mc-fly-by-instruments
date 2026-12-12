package com.radaeli.aeronauticsflybyinstruments.sound;

import com.radaeli.aeronauticsflybyinstruments.sound.CalloutSpeakers.Candidate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Two Aural Warning Modules on one network: exactly one speaks, whatever order the network is walked in. */
class CalloutSpeakersTest {
    @Test
    void theModuleClosestToTheComputerSpeaks() {
        var near = new Candidate<>("near", 4, 10, 0, 0, 100);
        var far = new Candidate<>("far", 25, 5, 0, 0, 100);
        assertEquals("near", CalloutSpeakers.elect(List.of(far, near)).orElseThrow().handle());
        assertEquals("near", CalloutSpeakers.elect(List.of(near, far)).orElseThrow().handle());
    }

    @Test
    void tiesGoToTheLowestTableThenTheTopLeftModule() {
        var a = new Candidate<>("a", 9, 7, 1, 2, 100);
        var b = new Candidate<>("b", 9, 3, 2, 2, 100);
        var c = new Candidate<>("c", 9, 3, 1, 2, 100);
        var d = new Candidate<>("d", 9, 3, 1, 0, 100);
        List<Candidate<String>> all = new ArrayList<>(List.of(a, b, c, d));
        for (int shuffle = 0; shuffle < 8; shuffle++) {
            Collections.shuffle(all, new java.util.Random(shuffle));
            assertEquals("d", CalloutSpeakers.elect(all).orElseThrow().handle());
        }
    }

    @Test
    void aModuleTurnedDownNeverSpeaks() {
        var muted = new Candidate<>("muted", 1, 0, 0, 0, 0);
        var other = new Candidate<>("other", 100, 0, 0, 0, 30);
        assertEquals("other", CalloutSpeakers.elect(List.of(muted, other)).orElseThrow().handle());
        assertTrue(CalloutSpeakers.elect(List.of(muted)).isEmpty());
        assertTrue(CalloutSpeakers.elect(List.<Candidate<String>>of()).isEmpty());
    }

    @Test
    void twoModulesOnOneNetworkSayEachCalloutOnce() {
        // The engine runs once per network and its plays go to the single elected module.
        var engine = new CalloutEngine();
        var actions = engine.tick(0, new CalloutEngine.Sample(java.util.EnumSet.of(
                com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel.PULL_UP), java.util.OptionalDouble.empty(),
                java.util.Set.of(), false), CalloutEngine.Conditions.DEFAULT);
        assertEquals(1, actions.size());
        var speakers = List.of(new Candidate<>("left", 4, 1, 0, 0, 100), new Candidate<>("right", 4, 1, 0, 1, 100));
        assertEquals(1, speakers.stream().filter(candidate ->
                CalloutSpeakers.elect(speakers).orElseThrow() == candidate).count());
    }
}
