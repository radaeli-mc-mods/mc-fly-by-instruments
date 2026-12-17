package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;

import java.util.List;

/**
 * What the picker's viewport shows for a module type, without any drawing: how big the module is (so the camera can
 * centre and fit it), which small toggles the footer offers, and the demo values of the displays. Pure, so the
 * choices are tested without a window.
 */
final class ModuleVariantPreviewSpec {
    private ModuleVariantPreviewSpec() {}

    /** Box of a module model in model units (1/16 block), in the model's own frame, base at Y = 0. */
    record Bounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        float centerX() { return (minX + maxX) / 2; }
        float centerY() { return (minY + maxY) / 2; }
        float centerZ() { return (minZ + maxZ) / 2; }

        /** Radius, in blocks, of the sphere around the centre that holds the box: any turn of the model stays in it. */
        float radius() {
            float dx = maxX - minX, dy = maxY - minY, dz = maxZ - minZ;
            return 0.5f * (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / 16f;
        }
    }

    /** The small keys under the viewport. */
    enum Toggle {
        /** Lamp lit or not, switch up or down, button pressed or not. */
        POWER,
        /** Lamp lens: red or amber. */
        LAMP_COLOR,
        /** Attitude indicator: the wedge of a floor table or the flat plate of a wall or ceiling table. */
        ATTITUDE_SHAPE
    }

    /** What the toggles are set to; a lamp opens lit, everything else at rest. */
    static final class State {
        boolean on;
        boolean amber;
        boolean wedge = true;

        State(String moduleType) {
            on = isLamp(moduleType);
        }

        boolean value(Toggle toggle) {
            return switch (toggle) {
                case POWER -> on;
                case LAMP_COLOR -> amber;
                case ATTITUDE_SHAPE -> wedge;
            };
        }

        void flip(Toggle toggle) {
            switch (toggle) {
                case POWER -> on = !on;
                case LAMP_COLOR -> amber = !amber;
                case ATTITUDE_SHAPE -> wedge = !wedge;
            }
        }
    }

    static boolean isLamp(String type) { return "lamp".equals(type) || "lamp_2x1".equals(type); }

    /** Toggles worth offering for a module type, in footer order. */
    static List<Toggle> toggles(String type) {
        if (isLamp(type)) return List.of(Toggle.POWER, Toggle.LAMP_COLOR);
        if (PanelInputData.SWITCH.equals(type) || PanelInputData.BUTTON.equals(type)) return List.of(Toggle.POWER);
        if (PanelCoordinates.isDisplayInstrument(type) || PanelCoordinates.isAltitudeModule(type)
                || PanelCoordinates.isTurnCoordinator(type)) {
            return List.of(Toggle.ATTITUDE_SHAPE);
        }
        return List.of();
    }

    /**
     * The model box the viewport frames. Taken from the standard models (the variants keep the footprint): the lever
     * of the switch and the wedge of the attitude indicator are the tallest parts.
     */
    static Bounds bounds(String type, boolean wedge) {
        return switch (type == null ? "" : type) {
            case "lamp" -> new Bounds(6, 0, 6, 10, 4, 10);
            case "lamp_2x1" -> new Bounds(3, 0, 6, 13, 4, 10);
            case "buzzer" -> new Bounds(6, 0, 6, 10, 3, 10);
            // The floor model, the item's own: base 4 x 4 x 1 and the standing box up to Y 4.
            case "aural_warning" -> new Bounds(6, 0, 6, 10, 4, 10);
            case PanelInputData.SWITCH -> new Bounds(6, 0, 6, 10, 5, 10);
            case PanelInputData.BUTTON, PanelInputData.DIAL -> new Bounds(6, 0, 6, 10, 3, 10);
            case "gauge" -> new Bounds(3, 0, 6, 13, 2, 10);
            case "fms" -> new Bounds(3, 0, 1, 13, 3, 15);
            // The lone tile: base and glass block, 4 x 4 x 2.
            case PanelCoordinates.EICAS_TILE -> new Bounds(6, 0, 6, 10, 2, 10);
            case PanelCoordinates.ATTITUDE_INDICATOR -> wedge ? new Bounds(3, 0, 3, 13, 12, 14)
                    : new Bounds(3, 0, 3, 13, 3, 13);
            case PanelCoordinates.NAVIGATION_DISPLAY -> wedge ? new Bounds(3, 0, 3, 13, 12, 14)
                    : new Bounds(3, 0, 3, 13, 3, 13);
            case PanelCoordinates.NAVIGATION_DISPLAY_3X3 -> wedge ? new Bounds(1, 0, 1, 15, 12, 16)
                    : new Bounds(1, 0, 1, 15, 3, 15);
            case PanelCoordinates.ATTITUDE_INDICATOR_3X3 -> wedge ? new Bounds(1, 0, 1, 15, 12, 16)
                    : new Bounds(1, 0, 1, 15, 3, 15);
            case PanelCoordinates.ALTIMETER_2X2, PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2,
                    PanelCoordinates.TURN_COORDINATOR_2X2 -> wedge
                    ? new Bounds(3, 0, 3, 13, 12, 14) : new Bounds(3, 0, 3, 13, 3, 13);
            case PanelCoordinates.ALTIMETER, PanelCoordinates.VERTICAL_SPEED_INDICATOR,
                    PanelCoordinates.TURN_COORDINATOR -> wedge
                    ? new Bounds(6, 0, 6, 10, 5, 10) : new Bounds(6, 0, 6, 10, 2, 10);
            default -> new Bounds(4, 0, 4, 12, 4, 12);
        };
    }

    /** Demo reading of the altitude instruments: a slow climb and descent around 140 blocks. */
    static AltitudeDisplayState altitudeDemo(double seconds) {
        double vs = 4 * Math.cos(seconds * 0.4);
        return new AltitudeDisplayState(AltitudeDisplayState.Status.OK, 140 + 10 * Math.sin(seconds * 0.4), vs,
                AltitudeDisplayState.Reference.SEA, 300, AltitudeDisplayState.Alert.OFF,
                AltitudeDisplayState.Unit.BLOCKS_PER_SECOND);
    }

    /** Demo reading of the Turn Coordinator: a slow turn to the right and back, the ball swinging a little. */
    static TurnCoordinatorDisplayState turnDemo(double seconds) {
        double turn = 3.5 * Math.sin(seconds * 0.5);
        double slip = 4 * Math.sin(seconds * 0.5 + 0.8);
        return new TurnCoordinatorDisplayState(TurnCoordinatorDisplayState.Status.OK,
                com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath.wingAngle(turn, 3),
                com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath.ballOffset(slip), turn);
    }

    private static final com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData EICAS_DEMO =
            new com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData(1, 1, java.util.List.of(
                    new com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page("DEMO", java.util.List.of(
                            com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget.of(
                                    com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType.BAR, 0, 0, 1, 2)
                                    .withSources(java.util.List.of("probe:A")),
                            com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget.of(
                                    com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType.BAR, 1, 0, 1, 2)
                                    .withSources(java.util.List.of("probe:B"))))),
                    0, false, com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.DisplayMode.AUTO);

    /** Demo screen of the EICAS tile: two bars sweeping, the second a little behind (amber and red at the ends). */
    static EicasView eicasDemo(double seconds) {
        return new EicasView(EICAS_DEMO, 0, java.util.List.of(java.util.List.of(demoReading(gaugeRatio(seconds))),
                java.util.List.of(demoReading(gaugeRatio(seconds + 1.6)))), true, java.util.List.of(),
                java.util.List.of());
    }

    private static com.radaeli.aeronauticsflybyinstruments.systems.EicasReading demoReading(float ratio) {
        return new com.radaeli.aeronauticsflybyinstruments.systems.EicasReading("ok", "fluid", "", ratio,
                ratio * 1000, 1000, "mB", ratio < 0.15f ? 3 : ratio < 0.3f ? 2 : 0);
    }

    // --- Demo values -----------------------------------------------------------------------

    /** Fill of the demo gauge: a slow sweep between 8% and 92%, so the bar or the needle visibly moves. */
    static float gaugeRatio(double seconds) {
        return 0.5f + 0.42f * (float) Math.sin(seconds * 0.9);
    }

    /** Severity of the gauge face for a ratio, as the real display escalates: normal, caution, warning. */
    static int gaugeSeverity(float ratio) {
        return ratio >= 0.85f ? 3 : ratio >= 0.7f ? 2 : 1;
    }

    /** Dial position in 0..1 swept over the knob's travel: a full sweep every 8 seconds, there and back. */
    static float dialFraction(double seconds) {
        return 0.5f + 0.5f * (float) Math.sin(seconds * Math.PI / 4);
    }

    /** FMS compass heading of the demo, radians: a slow turn. */
    static double compassHeading(double seconds) { return seconds * 0.35; }

    /** Bearing to the demo waypoint, radians, fixed so the heading turns under it. */
    static final double COMPASS_BEARING = 1.1;
}
