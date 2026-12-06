package com.radaeli.aeronauticsflybyinstruments.sensor;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import net.minecraft.core.Direction;

import java.util.EnumMap;
import java.util.Map;

/** Pure mapping from cached sensor measurements to the integer redstone channels. */
public final class SensorOutputLogic {
    /** Left/right sectors only produce output when the opening angle is above this value, in degrees. */
    public static final int SIDE_SECTORS_MIN_ANGLE = 50;

    private SensorOutputLogic() {}

    public static Map<SensorOutputConfig.Channel, Integer> altitude(SensorReadingView reading,
                                                                    SensorOutputConfig config) {
        EnumMap<SensorOutputConfig.Channel, Integer> outputs = zero(config);
        if (reading.status() == ReadingStatus.VALID && reading.value() != null && Double.isFinite(reading.value())) {
            var channel = SensorOutputConfig.Channel.ALTITUDE;
            outputs.put(SensorOutputConfig.Channel.ALTITUDE,
                    mapPolarity(SensorOutputConfig.altitudePower(reading.value(), config.range(channel)), config, channel));
        }
        return Map.copyOf(outputs);
    }

    public static Map<SensorOutputConfig.Channel, Integer> terrain(TerrainScanSnapshot reading,
            SensorOutputConfig config, boolean advanced, int openingAngle) {
        EnumMap<SensorOutputConfig.Channel, Integer> outputs = zero(config);
        if (reading.status() != ReadingStatus.VALID) return Map.copyOf(outputs);
        Sectors sectors = sectors(reading, advanced);
        double front = sectors.front(), left = sectors.left(), right = sectors.right();
        var frontChannel = SensorOutputConfig.Channel.FRONT;
        outputs.put(frontChannel, power(front, config.range(frontChannel), config, frontChannel));
        if (advanced && openingAngle > SIDE_SECTORS_MIN_ANGLE) {
            var leftChannel = SensorOutputConfig.Channel.LEFT;
            var rightChannel = SensorOutputConfig.Channel.RIGHT;
            outputs.put(leftChannel, power(left, config.range(leftChannel), config, leftChannel));
            outputs.put(rightChannel, power(right, config.range(rightChannel), config, rightChannel));
        }
        return Map.copyOf(outputs);
    }

    /**
     * Nearest contact of each sector, or positive infinity where there is none. The basic scanner
     * has a single sector, reported as front.
     */
    public static Sectors sectors(TerrainScanSnapshot reading, boolean advanced) {
        double front = Double.POSITIVE_INFINITY;
        double left = Double.POSITIVE_INFINITY;
        double right = Double.POSITIVE_INFINITY;
        for (TerrainScanContact contact : reading.contacts()) {
            if (!advanced) {
                front = Math.min(front, contact.distance());
                continue;
            }
            double azimuth = Math.toDegrees(Math.atan2(contact.directionX(), contact.directionZ()));
            if (Math.abs(azimuth) <= 25.0) front = Math.min(front, contact.distance());
            else if (azimuth < -25.0) left = Math.min(left, contact.distance());
            else right = Math.min(right, contact.distance());
        }
        return new Sectors(left, front, right);
    }

    public record Sectors(double left, double front, double right) {}

    private static int power(double distance, SensorOutputConfig.Range range, SensorOutputConfig config,
                             SensorOutputConfig.Channel channel) {
        return mapPolarity(Double.isFinite(distance) ? SensorOutputConfig.proximityPower(distance, range) : 0,
                config, channel);
    }

    private static int mapPolarity(int power, SensorOutputConfig config, SensorOutputConfig.Channel channel) {
        return config.inverted(channel) ? 15 - power : power;
    }

    public static int weakPower(Map<SensorOutputConfig.Channel, Integer> outputs,
                                SensorOutputConfig config, boolean altimeter, boolean advanced,
                                Direction facing, Direction face) {
        if (config.mode() == SensorOutputConfig.Mode.LINK) return 0;
        if (altimeter || !advanced) {
            return outputs.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        }
        SensorOutputConfig.Channel channel = SensorOutputConfig.channelForFace(facing, face);
        return channel == null ? 0 : outputs.getOrDefault(channel, 0);
    }

    private static EnumMap<SensorOutputConfig.Channel, Integer> zero(SensorOutputConfig config) {
        EnumMap<SensorOutputConfig.Channel, Integer> result = new EnumMap<>(SensorOutputConfig.Channel.class);
        config.ranges().keySet().forEach(channel -> result.put(channel, 0));
        return result;
    }

    public record SensorReadingView(ReadingStatus status, Double value) {}
}
