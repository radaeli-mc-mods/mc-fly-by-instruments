package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeMath;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReferenceUnitBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;
import java.util.Locale;

/**
 * Attitude of the Attitude Reference Unit: {@code HDG 045°}, {@code P +04° R -12°} or both. While
 * the reading is degraded (nose nearly vertical) the unit holds the last roll and heading, so the
 * display blanks them and keeps only the pitch. It also writes the altitude above sea level ({@code ALT 120}) and the
 * vertical speed ({@code VS +2.5}, blocks per second); both stay valid while the unit is degraded or on the ground.
 * The turn rate ({@code TURN R2.5}, degrees per second, blank while degraded) and the slip ({@code SLIP L3}, degrees,
 * the side of the ball) feed the Turn Coordinator's numbers.
 */
public final class AttitudeDisplaySource extends LineBlockDisplaySource {
    /** Source config key: which readings are written, as the ordinal of {@link Content}. */
    static final String CONTENT = "Content";

    enum Content {
        FULL, HEADING, PITCH_ROLL, ALTITUDE, VERTICAL_SPEED, TURN_RATE, SLIP;

        static Content of(int index) {
            return index >= 0 && index < values().length ? values()[index] : FULL;
        }
    }

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof AttitudeReferenceUnitBlockEntity unit)) return EMPTY;
        return format(unit.reading(), unit.sensorAvailability(), context.level().getGameTime(), DisplayText.maxAge(),
                Content.of(context.sourceConfig().getInt(CONTENT)), compact(context), stats.maxRows(), unit.seaLevel());
    }

    static List<MutableComponent> format(AttitudeReading reading, SensorAvailability availability, long now,
                                         long maxAge, Content content, boolean compact, int maxRows) {
        return format(reading, availability, now, maxAge, content, compact, maxRows,
                AttitudeReferenceUnitBlockEntity.DEFAULT_SEA_LEVEL);
    }

    /** {@code seaLevel} is the Y of sea level in the unit's dimension, the zero of the altitude. */
    static List<MutableComponent> format(AttitudeReading reading, SensorAvailability availability, long now,
                                         long maxAge, Content content, boolean compact, int maxRows, int seaLevel) {
        boolean live = DisplayText.operating(availability, now, maxAge)
                && (reading.status() == AttitudeReading.Status.UNAVAILABLE
                    || DisplayText.fresh(reading.gameTime(), now, maxAge));
        if (!live) {
            MutableComponent inop = compact ? DisplayText.inop() : DisplayText.tr(switch (content) {
                case HEADING -> "attitude.heading.inop";
                case ALTITUDE -> "attitude.altitude.inop";
                case VERTICAL_SPEED -> "attitude.vertical_speed.inop";
                case TURN_RATE -> "attitude.turn_rate.inop";
                case SLIP -> "attitude.slip.inop";
                default -> "attitude.inop";
            });
            return block(rows(content, maxRows), List.of(inop));
        }
        boolean values = reading.hasValues();
        boolean steady = values && reading.status() != AttitudeReading.Status.DEGRADED;
        String heading = steady && Double.isFinite(reading.heading()) ? heading(reading.heading()) : null;
        String pitch = values && Double.isFinite(reading.pitch()) ? signed(reading.pitch()) : null;
        String roll = steady && Double.isFinite(reading.roll()) ? signed(reading.roll()) : null;

        MutableComponent headingLine = headingLine(heading, compact);
        MutableComponent attitudeLine = compact
                ? DisplayText.literal(orNone(pitch) + " " + orNone(roll))
                : DisplayText.tr("attitude.pitch_roll", degrees(pitch), degrees(roll));
        return switch (content) {
            case HEADING -> List.of(headingLine);
            case PITCH_ROLL -> List.of(attitudeLine);
            case ALTITUDE -> List.of(altitudeLine(reading, seaLevel, compact));
            case VERTICAL_SPEED -> List.of(verticalSpeedLine(reading, compact));
            case TURN_RATE -> List.of(turnRateLine(reading, compact));
            case SLIP -> List.of(slipLine(reading, compact));
            case FULL -> maxRows > 1 ? block(2, List.of(headingLine, attitudeLine))
                    : List.of(joined(headingLine, attitudeLine));
        };
    }

    private static MutableComponent altitudeLine(AttitudeReading reading, int seaLevel, boolean compact) {
        String altitude = reading.hasAltitude() ? Long.toString(Math.round(reading.altitude() - seaLevel)) : null;
        if (compact) return DisplayText.literal(orNone(altitude));
        return altitude == null ? DisplayText.tr("attitude.altitude.none") : DisplayText.tr("attitude.altitude", altitude);
    }

    private static MutableComponent verticalSpeedLine(AttitudeReading reading, boolean compact) {
        String speed = reading.hasValues() && Double.isFinite(reading.verticalSpeed())
                ? String.format(Locale.ROOT, "%+.1f", reading.verticalSpeed() + 0.0) : null;
        if (compact) return DisplayText.literal(orNone(speed));
        return speed == null ? DisplayText.tr("attitude.vertical_speed.none")
                : DisplayText.tr("attitude.vertical_speed", speed);
    }

    /** {@code TURN R2.5}: degrees per second with the side of the turn; dashes while the unit is degraded. */
    private static MutableComponent turnRateLine(AttitudeReading reading, boolean compact) {
        boolean known = reading.hasValues() && reading.status() != AttitudeReading.Status.DEGRADED
                && Double.isFinite(reading.turnRate());
        String rate = known ? side(reading.turnRate(), "R", "L", "%.1f") : null;
        if (compact) return DisplayText.literal(orNone(rate));
        return rate == null ? DisplayText.tr("attitude.turn_rate.none") : DisplayText.tr("attitude.turn_rate", rate);
    }

    /** {@code SLIP L3}: degrees with the side of the ball (a positive slip, force to the right, puts it to the left). */
    private static MutableComponent slipLine(AttitudeReading reading, boolean compact) {
        String slip = reading.hasValues() && Double.isFinite(reading.slip())
                ? side(reading.slip(), "L", "R", "%.0f") : null;
        if (compact) return DisplayText.literal(orNone(slip));
        return slip == null ? DisplayText.tr("attitude.slip.none") : DisplayText.tr("attitude.slip", slip);
    }

    /** The magnitude with a side letter for a positive or negative value; no letter when it rounds to zero. */
    static String side(double value, String positive, String negative, String format) {
        String magnitude = String.format(Locale.ROOT, format, Math.abs(value));
        boolean zero = Double.parseDouble(magnitude) == 0;
        return (zero ? "" : value > 0 ? positive : negative) + magnitude;
    }

    private static int rows(Content content, int maxRows) {
        return content == Content.FULL && maxRows > 1 ? 2 : 1;
    }

    private static MutableComponent headingLine(String heading, boolean compact) {
        if (compact) return DisplayText.literal(orNone(heading));
        return heading == null ? DisplayText.tr("attitude.heading.none") : DisplayText.tr("attitude.heading", heading);
    }

    /** Three digits, 000 to 359. */
    static String heading(double degrees) {
        return String.format(Locale.ROOT, "%03d", Math.floorMod(Math.round(AttitudeMath.wrapHeading(degrees)), 360L));
    }

    /** Sign and at least two digits; a value that rounds to zero is {@code +00}. */
    static String signed(double degrees) {
        long rounded = Math.round(degrees);
        return (rounded < 0 ? "-" : "+") + String.format(Locale.ROOT, "%02d", Math.abs(rounded));
    }

    private static String orNone(String value) { return value == null ? DisplayText.NONE : value; }

    private static String degrees(String value) { return value == null ? DisplayText.NONE : value + "°"; }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
                                         boolean isFirstLine) {
        if (isFirstLine) DisplayConfigWidgets.selection(builder, CONTENT, "attitude", "full", "heading", "pitch_roll", "altitude",
                "vertical_speed", "turn_rate", "slip");
        else DisplayConfigWidgets.format(builder);
    }

    @Override protected String getTranslationKey() { return "attitude"; }
}
