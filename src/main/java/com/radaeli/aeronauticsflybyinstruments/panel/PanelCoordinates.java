package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class PanelCoordinates {
    private PanelCoordinates() {}

    /** Table thickness: modules rest on it. 4 px, so a wire connector's body fits the table edge. */
    public static final double SURFACE = 4.0 / 16;
    /** Top of the module selection volume: table surface plus the tallest ordinary module (4 px). */
    public static final double MODULE_TOP = SURFACE + 4.0 / 16;
    /** Module type of the 2x2 attitude indicator. */
    public static final String ATTITUDE_INDICATOR = "attitude_indicator";
    /** Module type of the 3x3 attitude indicator: the same instrument and settings on a bigger, wider lens. */
    public static final String ATTITUDE_INDICATOR_3X3 = "attitude_indicator_3x3";

    /** Either size of attitude indicator: they share settings, feed, screen and mounting rules. */
    public static boolean isAttitudeIndicator(String type) {
        return ATTITUDE_INDICATOR.equals(type) || ATTITUDE_INDICATOR_3X3.equals(type);
    }
    /** Module type of the 2x2 navigation display (HSI / map): the twin of the attitude indicator, same housing geometry. */
    public static final String NAVIGATION_DISPLAY = "navigation_display";
    /** Module type of the 3x3 navigation display: the same instrument and settings on a bigger lens. */
    public static final String NAVIGATION_DISPLAY_3X3 = "navigation_display_3x3";

    /** Either size of navigation display: they share settings, feed, screen and mounting rules. */
    public static boolean isNavDisplay(String type) {
        return NAVIGATION_DISPLAY.equals(type) || NAVIGATION_DISPLAY_3X3.equals(type);
    }

    /** Module type of the 1x1 Altimeter Module (barometric altitude, altitude bug and alert). */
    public static final String ALTIMETER = "altimeter";
    /** Module type of the 1x1 Vertical Speed Indicator. */
    public static final String VERTICAL_SPEED_INDICATOR = "vertical_speed_indicator";

    /** Module type of the 2x2 Altimeter Module: the same instrument on a bigger face. */
    public static final String ALTIMETER_2X2 = "altimeter_2x2";
    /** Module type of the 2x2 Vertical Speed Indicator. */
    public static final String VERTICAL_SPEED_INDICATOR_2X2 = "vertical_speed_indicator_2x2";

    /** Module type of the 1x1 Turn Coordinator (miniature aircraft and inclinometer ball). */
    public static final String TURN_COORDINATOR = "turn_coordinator";
    /** Module type of the 2x2 Turn Coordinator: the same instrument on a bigger face, with a digital rate readout. */
    public static final String TURN_COORDINATOR_2X2 = "turn_coordinator_2x2";

    /** Either size of Turn Coordinator. */
    public static boolean isTurnCoordinator(String type) {
        return TURN_COORDINATOR.equals(type) || TURN_COORDINATOR_2X2.equals(type);
    }

    /** The 2x2 Turn Coordinator. */
    public static boolean isTurnCoordinator2x2(String type) {
        return TURN_COORDINATOR_2X2.equals(type);
    }

    /** Module type of the 1x1 EICAS Screen Tile: tiles of one variant fuse into a systems screen (docs/eicas-plan.md). */
    public static final String EICAS_TILE = "eicas_tile";

    public static boolean isEicasTile(String type) {
        return EICAS_TILE.equals(type);
    }

    /** Either size of altimeter. */
    public static boolean isAltimeter(String type) {
        return ALTIMETER.equals(type) || ALTIMETER_2X2.equals(type);
    }

    /** Either size of vertical speed indicator. */
    public static boolean isVsi(String type) {
        return VERTICAL_SPEED_INDICATOR.equals(type) || VERTICAL_SPEED_INDICATOR_2X2.equals(type);
    }

    /** Any altitude instrument: they share settings ({@code AltitudeModuleData}), feed, screen and mounting rules. */
    public static boolean isAltitudeModule(String type) {
        return isAltimeter(type) || isVsi(type);
    }

    /** The 2x2 altitude instruments: tall wedges on a floor table, like the attitude indicator. */
    public static boolean isAltitudeModule2x2(String type) {
        return ALTIMETER_2X2.equals(type) || VERTICAL_SPEED_INDICATOR_2X2.equals(type);
    }

    /**
     * Whether the module's screen is turned toward the player like the attitude indicator's: on a floor table it faces
     * where the player looked when placing it, on a wall or ceiling table it is turned over so its top points up. The
     * altitude instruments do so but are not display wedges for the attitude/navigation code: unlike {@link #isDisplayInstrument} this says
     * nothing about the selection volume ({@link #moduleTop}).
     */
    public static boolean turnsLikeDisplay(String type) {
        return isDisplayInstrument(type) || isAltitudeModule(type) || isTurnCoordinator(type)
                || isEicasTile(type);
    }

    /**
     * Whether the module is a display instrument housed like the attitude indicator: a slanted wedge with an upright
     * lens on a floor table, a flat plate on the others, turned toward the player who placed it.
     */
    public static boolean isDisplayInstrument(String type) {
        return isAttitudeIndicator(type) || isNavDisplay(type);
    }

    /** The upright display of the attitude indicator stands 12 px over the table: its top meets the block top (guide §9.2 exception). */
    public static final double DISPLAY_HEIGHT = 12.0 / 16;

    /** The 1x1 altitude instruments stand as a small wedge, 5 px over the table, on a floor table. */
    public static final double SMALL_WEDGE_TOP = SURFACE + 5.0 / 16;

    /**
     * Top of a module's selection volume on a table mounted on {@code facing}. The attitude indicator is a tall wedge
     * only on a table facing up, so only there its volume runs to the block top (a ray cannot hit a block from
     * outside its cell); on wall and ceiling tables it is the flat 3 px plate and keeps the ordinary volume.
     */
    public static double moduleTop(String type, Direction facing) {
        if (facing != Direction.UP) return MODULE_TOP;
        if (isDisplayInstrument(type) || isAltitudeModule2x2(type) || isTurnCoordinator2x2(type)) return 1.0;
        return isAltitudeModule(type) || isTurnCoordinator(type) ? SMALL_WEDGE_TOP : MODULE_TOP;
    }

    /**
     * Degrees to turn the 2x2 attitude indicator about its footprint centre, around the panel normal, in the panel
     * frame of a table mounted on {@code facing}. {@code view} is the horizontal direction the player looked
     * when placing it.
     * <ul>
     *   <li>Floor (UP): the wedge's lens turns to face the player.</li>
     *   <li>Ceiling (DOWN): the display's top points away from the player, as seen from below.</li>
     *   <li>Wall: the plate is turned over, so its top points to world up (the panel's top is -Z, which is down on a wall).</li>
     * </ul>
     */
    public static double attitudeTurn(Direction facing, Direction view) {
        Direction look = view.getAxis().isHorizontal() ? view : Direction.NORTH;
        return switch (facing) {
            case UP -> Math.toDegrees(Math.atan2(-look.getStepX(), -look.getStepZ()));
            case DOWN -> Math.toDegrees(Math.atan2(-look.getStepX(), look.getStepZ()));
            default -> 180;
        };
    }

    /**
     * Degrees to turn a mounted module about its footprint centre, around the panel normal: the quarter
     * turns the player chose, on top of the attitude indicator's own facing ({@link #attitudeTurn}).
     */
    public static double moduleTurn(Direction facing, PanelGrid.Module module) {
        double base = turnsLikeDisplay(module.type()) ? attitudeTurn(facing, module.view()) : 0;
        return base + 90 * module.rotation();
    }

    /** A panel-frame direction after a turn of {@code degrees} around the panel normal. */
    public static Vec3 turned(Vec3 direction, double degrees) {
        double radians = Math.toRadians(degrees), cos = Math.cos(radians), sin = Math.sin(radians);
        return new Vec3(direction.x * cos + direction.z * sin, direction.y, direction.z * cos - direction.x * sin);
    }

    /** Translation for a raw model centered at X/Z=8 pixels, with its mounting base at Y=0. */
    public static Vec3 modelOffset(PanelGrid.Module module) {
        return new Vec3((module.column() + module.width() / 2.0) / PanelGrid.SIZE - 0.5,
                SURFACE, (module.row() + module.height() / 2.0) / PanelGrid.SIZE - 0.5);
    }

    /** Convert block-local coordinates into a panel whose exposed face points up. */
    public static Vec3 toPanel(Direction facing, Vec3 point) {
        return switch (facing) {
            case UP -> point;
            case DOWN -> new Vec3(point.x, 1 - point.y, 1 - point.z);
            case NORTH -> new Vec3(point.x, 1 - point.z, point.y);
            case SOUTH -> new Vec3(1 - point.x, point.z, point.y);
            case WEST -> new Vec3(1 - point.z, 1 - point.x, point.y);
            case EAST -> new Vec3(point.z, point.x, point.y);
        };
    }

    public static Vec3 fromPanel(Direction facing, Vec3 point) {
        return switch (facing) {
            case UP -> point;
            case DOWN -> new Vec3(point.x, 1 - point.y, 1 - point.z);
            case NORTH -> new Vec3(point.x, point.z, 1 - point.y);
            case SOUTH -> new Vec3(1 - point.x, point.z, point.y);
            case WEST -> new Vec3(1 - point.y, point.z, 1 - point.x);
            case EAST -> new Vec3(point.y, point.z, point.x);
        };
    }

    public static int cell(double coordinate) {
        if (!Double.isFinite(coordinate) || coordinate < -0.000001 || coordinate > 1.000001) return -1;
        return Math.max(0, Math.min(PanelGrid.SIZE - 1, (int) Math.floor(coordinate * PanelGrid.SIZE)));
    }
}
