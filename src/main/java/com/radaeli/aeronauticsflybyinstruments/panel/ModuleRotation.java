package com.radaeli.aeronauticsflybyinstruments.panel;

import java.util.List;

/**
 * Quarter turns of a module about its footprint centre, around the panel normal. Positive turns are
 * counterclockwise seen from the exposed face (a positive Y rotation in the panel frame). An odd
 * number of turns lays a non-square footprint sideways.
 */
public final class ModuleRotation {
    private ModuleRotation() {}

    public static final int TURNS = 4;
    /** Every module type a player can mount. */
    public static final List<String> TYPES = List.of("lamp", "lamp_2x1", "buzzer", "fms",
            PanelCoordinates.ATTITUDE_INDICATOR, PanelCoordinates.ATTITUDE_INDICATOR_3X3,
            PanelCoordinates.NAVIGATION_DISPLAY, PanelCoordinates.NAVIGATION_DISPLAY_3X3,
            PanelInputData.SWITCH, PanelInputData.BUTTON, PanelInputData.DIAL, "gauge", "aural_warning",
            PanelCoordinates.ALTIMETER, PanelCoordinates.VERTICAL_SPEED_INDICATOR,
            PanelCoordinates.ALTIMETER_2X2, PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2,
            PanelCoordinates.TURN_COORDINATOR, PanelCoordinates.TURN_COORDINATOR_2X2, PanelCoordinates.EICAS_TILE);

    /** Cells covered by a module. */
    public record Size(int width, int height) {}

    public static int normalize(int rotation) {
        return Math.floorMod(rotation, TURNS);
    }

    public static boolean sideways(int rotation) {
        return (rotation & 1) != 0;
    }

    /** Footprint of an unturned module: the one its model is authored for. */
    public static Size baseSize(String type) {
        return switch (type) {
            case "lamp_2x1", "gauge" -> new Size(2, 1);
            case "fms" -> new Size(2, 3);
            case PanelCoordinates.ATTITUDE_INDICATOR, PanelCoordinates.NAVIGATION_DISPLAY,
                    PanelCoordinates.ALTIMETER_2X2, PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2,
                    PanelCoordinates.TURN_COORDINATOR_2X2 -> new Size(2, 2);
            case PanelCoordinates.ATTITUDE_INDICATOR_3X3, PanelCoordinates.NAVIGATION_DISPLAY_3X3 -> new Size(3, 3);
            default -> new Size(1, 1);
        };
    }

    public static Size footprint(String type, int rotation) {
        var base = baseSize(type);
        return sideways(rotation) ? new Size(base.height(), base.width()) : base;
    }

    /**
     * Rotation implied by a footprint alone, for modules saved or built without one: only the vertical
     * long lamp or gauge and the sideways FMS are turned. A legacy 2 x 2 FMS counts as unturned.
     */
    public static int implied(String type, int width, int height) {
        boolean turned = ("lamp_2x1".equals(type) || "gauge".equals(type)) && width == 1 && height == 2
                || "fms".equals(type) && width == 3 && height == 2;
        return turned ? 1 : 0;
    }

    /** The saved rotation, or the implied one when it would not match a non-square footprint. */
    public static int reconcile(String type, int width, int height, int rotation) {
        var base = baseSize(type);
        int implied = implied(type, width, height);
        if (base.width() != base.height() && sideways(rotation) != sideways(implied)) return implied;
        return normalize(rotation);
    }
}
