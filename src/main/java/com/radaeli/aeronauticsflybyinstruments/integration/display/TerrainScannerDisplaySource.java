package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputLogic;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanSnapshot;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScannerBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.MutableComponent;

/**
 * Nearest obstacle of either scanner: {@code OBS: 34 m} on the basic one, one value per sector on
 * the advanced one ({@code L: -- F: 22m R: 45m}). A sweep that did not cover every ray never
 * reports a clear path.
 */
public final class TerrainScannerDisplaySource extends SingleValueDisplaySource {
    /** Sector with nothing detected. */
    static final String CLEAR = "--";
    /** Sector the scanner could not check. */
    static final String UNKNOWN = "??";

    @Override
    protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof TerrainScannerBlockEntity scanner)) return EMPTY_LINE;
        return format(scanner.reading(), scanner.sensorAvailability(), scanner.advanced(), scanner.openingAngle(),
                context.level().getGameTime(), DisplayText.maxAge(), compact(context), stats.maxColumns());
    }

    static MutableComponent format(TerrainScanSnapshot reading, SensorAvailability availability, boolean advanced,
                                   int openingAngle, long now, long maxAge, boolean compact, int maxColumns) {
        if (!DisplayText.operating(availability, now, maxAge) || reading.status() == ReadingStatus.FAILED
                || reading.status() == ReadingStatus.VALID && !DisplayText.fresh(reading.gameTime(), now, maxAge)) {
            return compact ? DisplayText.inop() : DisplayText.tr("scanner.inop");
        }
        if (reading.status() != ReadingStatus.VALID) {
            return compact ? DisplayText.none() : DisplayText.tr("scanner.none");
        }
        boolean complete = reading.sampledRays() == reading.totalRays();
        var sectors = SensorOutputLogic.sectors(reading, advanced);
        if (!advanced) {
            if (Double.isFinite(sectors.front())) {
                String blocks = Long.toString(Math.round(sectors.front()));
                return compact ? DisplayText.literal(blocks) : DisplayText.tr("scanner.obstacle", blocks);
            }
            if (!complete) return compact ? DisplayText.none() : DisplayText.tr("scanner.none");
            return DisplayText.tr(compact ? "scanner.clear.compact" : "scanner.clear");
        }
        // Narrow apertures have no side sectors, the same rule as their redstone outputs.
        boolean sides = openingAngle > SensorOutputLogic.SIDE_SECTORS_MIN_ANGLE;
        String unit = compact ? "" : "m";
        String left = sides ? sector(sectors.left(), complete, unit) : UNKNOWN;
        String front = sector(sectors.front(), complete, unit);
        String right = sides ? sector(sectors.right(), complete, unit) : UNKNOWN;
        if (compact) return DisplayText.literal(left + " " + front + " " + right);
        // "L: " + " F: " + " R: " is 11 characters around the values; signs only fit the tight form.
        boolean fits = 11 + left.length() + front.length() + right.length() <= maxColumns;
        if (fits) return DisplayText.tr("scanner.sectors", left, front, right);
        return DisplayText.tr("scanner.sectors.tight", tight(left), tight(front), tight(right));
    }

    private static String sector(double distance, boolean complete, String unit) {
        if (Double.isFinite(distance)) return Math.round(distance) + unit;
        return complete ? CLEAR : UNKNOWN;
    }

    private static String tight(String value) {
        return value.endsWith("m") ? value.substring(0, value.length() - 1) : value;
    }
}
