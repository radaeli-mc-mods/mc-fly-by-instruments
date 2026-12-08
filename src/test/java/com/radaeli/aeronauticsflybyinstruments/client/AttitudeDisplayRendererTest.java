package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The display lands exactly on the painted lens of each module size (models in AttitudeIndicator*AssetsTest). */
class AttitudeDisplayRendererTest {
    @Test
    void theSquareLensIsTheEightByEightOfTheTwoByTwo() {
        var lens = AttitudeDisplayRenderer.Lens.SQUARE;
        assertEquals(AttitudeDisplayRenderer.SCALE, lens.scale, 1e-6);
        assertEquals(8, 2 * lens.frame.halfWidth() * lens.scale, 1e-5);
        assertEquals(8, 2 * lens.frame.halfHeight() * lens.scale, 1e-5);
        assertEquals(7, lens.wedgeCentreY);
        assertEquals(13, lens.wedgeFace, 0.05);
        assertSame(lens, AttitudeDisplayRenderer.Lens.of(PanelCoordinates.ATTITUDE_INDICATOR));
    }

    @Test
    void theWideLensIsTheTwelveByTenOfTheThreeByThree() {
        var lens = AttitudeDisplayRenderer.Lens.WIDE;
        assertEquals(12, 2 * lens.frame.halfWidth() * lens.scale, 1e-5);
        assertEquals(10, 2 * lens.frame.halfHeight() * lens.scale, 1e-5);
        // Lens rows Y 1..11 of the 12-tall screen standing on the table; face at z 15, just over it.
        assertEquals(6, lens.wedgeCentreY);
        assertTrue(lens.wedgeFace > 15 && lens.wedgeFace < 15.05);
        assertTrue(lens.frame.detailed());
        assertSame(lens, AttitudeDisplayRenderer.Lens.of(PanelCoordinates.ATTITUDE_INDICATOR_3X3));
    }
}
