package com.radaeli.aeronauticsflybyinstruments.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudViewportTest {
    @Test
    void panelThatFitsIsCentredAtFullSize() {
        var viewport = HudViewport.fit(480, 270, 220, 200, 50);
        assertEquals(1, viewport.scale());
        assertEquals(130, viewport.x());
        assertEquals(35, viewport.y());
        assertEquals(0, viewport.scroll(), "A panel that fits drops any old scroll");
        assertEquals(0, viewport.maxScroll());
    }

    @Test
    void panelExactlyAsTallAsTheScreenIsNotShrunk() {
        var viewport = HudViewport.fit(427, 240, 220, 240, 0);
        assertEquals(1, viewport.scale());
        assertEquals(0, viewport.y());
    }

    @Test
    void tallPanelShrinksToFitInsideTheMargins() {
        var viewport = HudViewport.fit(480, 270, 220, 288, 0);
        assertEquals(266 / 288f, viewport.scale(), 1e-6);
        assertEquals(266, viewport.height());
        assertEquals(HudViewport.MARGIN, viewport.y());
        assertEquals(0, viewport.maxScroll());
    }

    @Test
    void veryTallPanelStopsShrinkingAndScrolls() {
        var top = HudViewport.fit(427, 240, 220, 320, -10);
        assertEquals(HudViewport.MIN_SCALE, top.scale());
        assertEquals(272, top.height());
        assertEquals(36, top.maxScroll());
        assertEquals(HudViewport.MARGIN, top.y());
        var bottom = HudViewport.fit(427, 240, 220, 320, 999);
        assertEquals(36, bottom.scroll());
        assertEquals(240 - HudViewport.MARGIN, bottom.y() + bottom.height(), "The last row ends on screen");
    }

    @Test
    void mouseIsConvertedToPanelCoordinates() {
        var viewport = HudViewport.fit(427, 240, 220, 320, 20);
        assertEquals(0, viewport.localX(viewport.x()), 1e-6);
        assertEquals(0, viewport.localY(viewport.y()), 1e-6);
        assertTrue(Math.abs(viewport.localY(viewport.y() + viewport.height()) - 320) < 1);
    }
}
