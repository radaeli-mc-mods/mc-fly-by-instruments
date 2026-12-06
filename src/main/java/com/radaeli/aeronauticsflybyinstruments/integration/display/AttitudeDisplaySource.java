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
 * display blanks them and keeps only the pitch.
 */
public final class AttitudeDisplaySource extends LineBlockDisplaySource {
    /** Source config key: which readings are written, as the ordinal of {@link Content}. */
    static final String CONTENT = "Content";

    enum Content {
        FULL, HEADING, PITCH_ROLL;

        static Content of(int index) {
            return index >= 0 && index < values().length ? values()[index] : FULL;
        }
    }

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof AttitudeReferenceUnitBlockEntity unit)) return EMPTY;
        return format(unit.reading(), unit.sensorAvailability(), context.level().getGameTime(), DisplayText.maxAge(),
                Content.of(context.sourceConfig().getInt(CONTENT)), compact(context), stats.maxRows());
    }

    static List<MutableComponent> format(AttitudeReading reading, SensorAvailability availability, long now,
                                         long maxAge, Content content, boolean compact, int maxRows) {
        boolean live = DisplayText.operating(availability, now, maxAge)
                && (reading.status() == AttitudeReading.Status.UNAVAILABLE
                    || DisplayText.fresh(reading.gameTime(), now, maxAge));
        if (!live) {
            MutableComponent inop = compact ? DisplayText.inop()
                    : DisplayText.tr(content == Content.HEADING ? "attitude.heading.inop" : "attitude.inop");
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
            case FULL -> maxRows > 1 ? block(2, List.of(headingLine, attitudeLine))
                    : List.of(joined(headingLine, attitudeLine));
        };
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
        if (isFirstLine) DisplayConfigWidgets.selection(builder, CONTENT, "attitude", "full", "heading", "pitch_roll");
        else DisplayConfigWidgets.format(builder);
    }

    @Override protected String getTranslationKey() { return "attitude"; }
}
