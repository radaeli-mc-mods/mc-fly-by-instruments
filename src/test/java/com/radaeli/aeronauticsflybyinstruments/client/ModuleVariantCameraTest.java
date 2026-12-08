package com.radaeli.aeronauticsflybyinstruments.client;

import org.junit.jupiter.api.Test;

import static com.radaeli.aeronauticsflybyinstruments.client.ModuleVariantCamera.*;
import static org.junit.jupiter.api.Assertions.*;

class ModuleVariantCameraTest {
    @Test
    void theTurntableTurnsByItselfAndWraps() {
        var camera = new ModuleVariantCamera();
        float start = camera.yaw();
        camera.advance(1);
        assertEquals(start + TURNTABLE_SPEED, camera.yaw(), 1e-4);
        camera.advance(0);
        camera.advance(-1);
        assertEquals(start + TURNTABLE_SPEED, camera.yaw(), 1e-4, "no time, no turn");
        for (int i = 0; i < 100; i++) camera.advance(1);
        assertTrue(camera.yaw() >= 0 && camera.yaw() < 360);
    }

    @Test
    void aDragTakesOverUntilTheCameraHasBeenIdleAWhile() {
        var camera = new ModuleVariantCamera();
        camera.drag(10, 0);
        float held = camera.yaw();
        assertFalse(camera.turning());
        camera.advance(IDLE_SECONDS - 0.5f);
        assertEquals(held, camera.yaw(), 1e-4, "the turntable waits");
        camera.advance(1);
        assertTrue(camera.turning());
        assertTrue(camera.yaw() != held, "and then resumes");
    }

    @Test
    void pitchStaysWithinTheComfortableRange() {
        var camera = new ModuleVariantCamera();
        camera.drag(0, 10_000);
        assertEquals(MAX_PITCH, camera.pitch());
        camera.drag(0, -10_000);
        assertEquals(MIN_PITCH, camera.pitch());
        assertEquals(MIN_PITCH, clampPitch(-5));
        assertEquals(40, clampPitch(40));
    }

    @Test
    void dragRightTurnsRightAndYawWrapsBothWays() {
        var camera = new ModuleVariantCamera();
        camera.drag(10, 0);
        assertEquals(DEFAULT_YAW + 10 * DRAG_DEGREES_PER_PIXEL, camera.yaw(), 1e-4);
        camera.drag(-1000, 0);
        assertTrue(camera.yaw() >= 0 && camera.yaw() < 360);
        assertEquals(350, wrap(-10), 1e-4);
        assertEquals(10, wrap(370), 1e-4);
    }

    @Test
    void resetReturnsToTheOpeningAngle() {
        var camera = new ModuleVariantCamera();
        camera.drag(300, 300);
        camera.reset();
        assertEquals(DEFAULT_YAW, camera.yaw());
        assertEquals(DEFAULT_PITCH, camera.pitch());
        assertTrue(camera.turning());
    }
}
