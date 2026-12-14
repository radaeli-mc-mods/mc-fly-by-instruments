package com.radaeli.aeronauticsflybyinstruments.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** The tilt screen (plan v0.6 beta.2 §5): disc geometry, its mapping to tilts, the preview's view and its strings. */
class TableTiltLayoutTest {
    @Test
    void theScreenFitsAndTheDiscSitsLeftOfThePreview() {
        for (int[] size : new int[][]{{427, 240}, {320, 240}, {1920, 1080}}) {
            var frame = TableTiltLayout.frame(size[0], size[1]);
            var panel = frame.panel();
            assertTrue(panel.x0() >= 0 && panel.y0() >= 0 && panel.x1() <= size[0] && panel.y1() <= size[1]);
            assertTrue(frame.disc().x1() < frame.viewport().x0());
            assertTrue(frame.radius() >= 30, "radius " + frame.radius());
            assertTrue(frame.status().y1() <= frame.apply().y0());
            assertTrue(frame.level().x1() < frame.apply().x0() && frame.apply().x1() < frame.done().x0());
            assertTrue(frame.done().x1() <= panel.x1() && frame.done().y1() <= panel.y1());
        }
    }

    @Test
    void theDiscMapsPointsToTiltsAndBack() {
        var frame = TableTiltLayout.frame(427, 240);
        int max = 45;
        assertEquals(PanelTilt.ZERO, TableTiltLayout.tiltAt(frame, frame.centreX(), frame.centreY(), max));
        // Straight up on the screen is the disc's up; the rim is the limit.
        assertEquals(new PanelTilt(0, 45), TableTiltLayout.tiltAt(frame, frame.centreX(), frame.centreY() - frame.radius(), max));
        assertEquals(new PanelTilt(-45, 0), TableTiltLayout.tiltAt(frame, frame.centreX() - frame.radius() * 3, frame.centreY(), max));
        for (int x = -45; x <= 45; x += 5) {
            for (int y = -45; y <= 45; y += 5) {
                var tilt = new PanelTilt(x, y);
                if (!tilt.valid(max)) continue;
                double[] point = TableTiltLayout.pointOf(frame, x, y, max);
                assertEquals(tilt, TableTiltLayout.tiltAt(frame, point[0], point[1], max), tilt.toString());
                assertTrue(TableTiltLayout.onDisc(frame, point[0], point[1]));
            }
        }
        assertFalse(TableTiltLayout.onDisc(frame, frame.centreX() + frame.radius() + 5, frame.centreY()));
    }

    @Test
    void thePreviewKeepsThePanelsPlaceWithTheDiscsAxes() {
        for (var facing : Direction.values()) {
            var view = TableTiltScreen.faceOn(facing);
            var out = new Vector3f(facing.getStepX(), facing.getStepY(), facing.getStepZ());
            view.transformDirection(out);
            var up = com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame.up(facing);
            var screenUp = new Vector3f((float) up.x, (float) up.y, (float) up.z);
            view.transformDirection(screenUp);
            var right = com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame.right(facing);
            var screenRight = new Vector3f((float) right.x, (float) right.y, (float) right.z);
            view.transformDirection(screenRight);
            assertEquals(1, screenRight.x, 1e-6, facing + ": the disc's right to the right");
            if (facing.getAxis().isHorizontal()) {
                assertEquals(1, out.z, 1e-6, facing + ": a wall panel faces the viewer");
                assertEquals(1, screenUp.y, 1e-6, facing + ": the disc's up on top");
            } else {
                // Floor and ceiling panels keep their place in the level: seen from above or below, the sky up.
                double elevation = Math.toRadians(TableTiltScreen.ELEVATION);
                assertEquals(Math.sin(elevation), out.z, 1e-6, facing + ": the face turned towards the viewer");
                assertEquals(Math.sin(elevation), screenUp.y, 1e-6, facing + ": the disc's up away, drawn upwards");
                var sky = new Vector3f(0, 1, 0);
                view.transformDirection(sky);
                assertTrue(sky.y > 0.5, facing + ": the sky stays up");
                assertEquals(facing == Direction.UP, out.y > 0, facing + ": a floor seen from above, a ceiling from below");
            }
            assertEquals(1, view.determinant(), 1e-6, facing + ": a turn, not a mirror");
        }
    }

    @Test
    void everyStringOfTheScreenIsTranslated() throws Exception {
        var english = json("en_us");
        var portuguese = json("pt_br");
        for (String key : TableTiltScreen.statusKeys()) {
            assertTrue(english.has(key), key);
            assertTrue(portuguese.has(key), key);
        }
        String tooltip = "block.aeronautics_fly_by_instruments.table_holder.tooltip.behaviour5";
        assertTrue(english.has(tooltip) && portuguese.has(tooltip));
    }

    private static JsonObject json(String language) throws Exception {
        try (var input = TableTiltLayoutTest.class.getResourceAsStream(
                "/assets/aeronautics_fly_by_instruments/lang/" + language + ".json")) {
            assertNotNull(input);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
