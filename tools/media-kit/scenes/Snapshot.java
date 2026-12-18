package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath;

import java.util.List;
import java.util.Locale;

/**
 * Media kit: exports the real instrument screens as flat polygons for one simulated flight, so the page renders
 * show what the game draws. Compiled with the pure display layouts only (no Minecraft classes) by
 * tools/media-kit/scenes/render-scenes.mjs and printed as JSON:
 * {"name": {"scale": s, "centre": c, "face": f, "upright": true, "polygons": [{"color": rgb, "xy": [...]}]}}.
 *
 * Lens placements copy the desk wedges of floor tables from the renderers (AttitudeDisplayRenderer.Lens,
 * NavDisplayRenderer.Lens, AltitudeDisplayRenderer.Lens.DESK_*, TurnCoordinatorDisplayRenderer.Lens.DESK_*):
 * x = 8 + layoutX * scale, y = centre + layoutY * scale, z = face, in model units of the module's block.
 */
public final class Snapshot {
    // The simulated flight: a gentle standard-rate right turn while climbing towards HOME.
    static final double PITCH = 3, ROLL = 15, AGL = 96, SPEED = 22;
    static final double ALTITUDE = 142, VERTICAL_SPEED = 1.6;
    static final int SELECTED_ALTITUDE = 160;
    static final double TURN_RATE = 3, STANDARD_RATE = 3, BALL = 0;
    static final double HEADING = 352;

    public static void main(String[] args) {
        var json = new StringBuilder("{");
        var attitude = new AttitudeDisplayState(AttitudeDisplayState.Status.OK, PITCH, ROLL, AGL, SPEED, 1f, 1f);
        // Attitude Indicator: 2x2 lens 8 tall at y 7, z 13; 3x3 lens 10 tall at y 6, z 15.
        entry(json, "attitude_2x2", 8 / (2 * AttitudeDisplayLayout.Frame.SQUARE.halfHeight()), 7, 13.02f,
                out -> AttitudeDisplayLayout.build(out, attitude, 0, AttitudeDisplayLayout.Frame.SQUARE));
        entry(json, "attitude_3x3", 10 / (2 * AttitudeDisplayLayout.Frame.WIDE.halfHeight()), 6, 15.02f,
                out -> AttitudeDisplayLayout.build(out, attitude, 0, AttitudeDisplayLayout.Frame.WIDE));

        var altitude = new AltitudeDisplayState(AltitudeDisplayState.Status.OK, ALTITUDE, VERTICAL_SPEED,
                AltitudeDisplayState.Reference.SEA, SELECTED_ALTITUDE, AltitudeDisplayState.Alert.OFF,
                AltitudeDisplayState.Unit.BLOCKS_PER_SECOND);
        float small = 4 / (2 * AttitudeDisplayLayout.HALF), big = 8 / (2 * AttitudeDisplayLayout.HALF);
        // 1x1 desk: 4 x 4 at y 3, z 10; 2x2 desk: 8 x 8 at y 7, z 13.
        entry(json, "altimeter_1x1", small, 3, 10.02f, out -> AltimeterDisplayLayout.build(out, altitude, 0, false,
                AltimeterDisplayLayout.Frame.COMPACT));
        entry(json, "altimeter_2x2", big, 7, 13.02f, out -> AltimeterDisplayLayout.build(out, altitude, 0, false,
                AltimeterDisplayLayout.Frame.DETAILED));
        entry(json, "vsi_1x1", small, 3, 10.02f,
                out -> VsiDisplayLayout.build(out, altitude, 0, AltimeterDisplayLayout.Frame.COMPACT));
        entry(json, "vsi_2x2", big, 7, 13.02f,
                out -> VsiDisplayLayout.build(out, altitude, 0, AltimeterDisplayLayout.Frame.DETAILED));

        var turn = new TurnCoordinatorDisplayState(TurnCoordinatorDisplayState.Status.OK,
                TurnCoordinatorMath.wingAngle(TURN_RATE, STANDARD_RATE), BALL, TURN_RATE);
        entry(json, "turn_1x1", small, 3, 10.02f,
                out -> TurnCoordinatorDisplayLayout.build(out, turn, 0, TurnCoordinatorDisplayLayout.Frame.COMPACT));
        entry(json, "turn_2x2", big, 7, 13.02f,
                out -> TurnCoordinatorDisplayLayout.build(out, turn, 0, TurnCoordinatorDisplayLayout.Frame.DETAILED));

        var nav = navigation();
        entry(json, "nav_2x2", 8 / (2 * NavDisplayLayout.Frame.SQUARE.halfHeight()), 7, 13.02f,
                out -> NavDisplayLayout.build(out, nav, 0, NavDisplayLayout.Frame.SQUARE));
        entry(json, "nav_3x3", 10 / (2 * NavDisplayLayout.Frame.WIDE.halfHeight()), 6, 15.02f,
                out -> NavDisplayLayout.build(out, nav, 0, NavDisplayLayout.Frame.WIDE));
        System.out.println(json.append('}'));
    }

    /** ARC page, track up, HOME selected ahead and a little right, two other waypoints in view. */
    static NavDisplayState navigation() {
        double homeBearing = 8, homeDistance = 640;
        var waypoints = List.of(
                new NavDisplayState.Waypoint("HOME", homeBearing, homeDistance, true),
                new NavDisplayState.Waypoint("MINE", 322, 420, false),
                new NavDisplayState.Waypoint("TOWER", 40, 860, false));
        double closing = SPEED * Math.cos(Math.toRadians(homeBearing - HEADING));
        return new NavDisplayState(NavDisplayState.Status.OK, NavDisplayState.Mode.ARC, false, 1000, HEADING,
                waypoints, 6, 4, 25, SPEED, homeDistance / closing);
    }

    interface Draw {
        void into(AttitudeDisplayLayout.Canvas out);
    }

    private static void entry(StringBuilder json, String name, float scale, float centre, float face, Draw draw) {
        if (json.length() > 1) json.append(',');
        json.append('"').append(name).append("\":{")
                .append(String.format(Locale.ROOT, "\"scale\":%s,\"centre\":%s,\"face\":%s,\"polygons\":[",
                        scale, centre, face));
        int start = json.length();
        draw.into((color, xy, count) -> {
            if (json.length() > start) json.append(',');
            json.append("{\"color\":").append(color & 0xFFFFFF).append(",\"xy\":[");
            for (int i = 0; i < count * 2; i++) {
                if (i > 0) json.append(',');
                json.append(xy[i]);
            }
            json.append("]}");
        });
        json.append("]}");
    }
}
