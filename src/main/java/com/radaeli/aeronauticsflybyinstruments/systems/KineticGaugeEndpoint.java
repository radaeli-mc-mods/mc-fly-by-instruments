package com.radaeli.aeronauticsflybyinstruments.systems;

import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsDataChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading;
import com.simibubi.create.content.kinetics.gauge.SpeedGaugeBlockEntity;
import com.simibubi.create.content.kinetics.gauge.StressGaugeBlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes Create's Speedometer and Stressometer cable endpoints without changing them, like the Velocity Sensor: a
 * Wire Connector on the gauge puts the engine room on the avionics network. Both publish the shaft speed; the
 * Stressometer also publishes the stress of its kinetic network.
 */
public final class KineticGaugeEndpoint {
    public static final String SPEEDOMETER = "create_speedometer";
    public static final String STRESSOMETER = "create_stressometer";
    public static final String RPM = "kinetic.rpm";
    public static final String STRESS_USED = "kinetic.stress_used";
    public static final String STRESS_CAPACITY = "kinetic.stress_capacity";
    public static final String STRESS_RATIO = "kinetic.stress_ratio";
    public static final String OVERSTRESSED = "kinetic.overstressed";
    /** Highest shaft speed Create allows; a gauge module shows speed as a share of it. */
    public static final double MAX_RPM = 256.0;
    /** Stress ratio from which the Overstress alert cautions. */
    public static final double CAUTION_RATIO = 0.90;

    private KineticGaugeEndpoint() {}

    /** The endpoint type, or null for any other block entity. */
    public static String typeOf(Object blockEntity) {
        if (blockEntity instanceof StressGaugeBlockEntity) return STRESSOMETER;
        if (blockEntity instanceof SpeedGaugeBlockEntity) return SPEEDOMETER;
        return null;
    }

    public static boolean is(Object blockEntity) {
        return typeOf(blockEntity) != null;
    }

    /** One Stressometer's view of its kinetic network. */
    public record Stress(double used, double capacity, boolean overstressed) {
        /**
         * Share of the capacity in use; above 1 when overloaded. A network with no capacity but some load counts as
         * full; one with neither is idle (0).
         */
        public double ratio() {
            if (!Double.isFinite(used) || !Double.isFinite(capacity)) return Double.NaN;
            if (capacity <= 0) return used > 0 ? 1.0 : 0.0;
            return Math.max(0, used) / capacity;
        }

        /** 3 when Create reports the network overstressed, 2 from {@link #CAUTION_RATIO}, else 0. */
        public int severity() {
            if (overstressed) return 3;
            double ratio = ratio();
            return Double.isFinite(ratio) && ratio >= CAUTION_RATIO ? 2 : 0;
        }
    }

    /** Speed as a share of {@link #MAX_RPM}, either direction (0..1). */
    public static double speedRatio(double rpm) {
        if (!Double.isFinite(rpm)) return Double.NaN;
        return Math.min(1.0, Math.abs(rpm) / MAX_RPM);
    }

    public static double rpm(Object gauge) {
        return gauge instanceof SpeedGaugeBlockEntity speed ? speed.getSpeed()
                : gauge instanceof StressGaugeBlockEntity stress ? stress.getSpeed() : Double.NaN;
    }

    public static Stress stress(StressGaugeBlockEntity gauge) {
        return new Stress(gauge.getNetworkStress(), gauge.getNetworkCapacity(), gauge.isOverStressed());
    }

    public static List<AvionicsDataChannel<?>> signals(Object gauge, long gameTime) {
        List<AvionicsDataChannel<?>> result = new ArrayList<>();
        double rpm = rpm(gauge);
        result.add(new AvionicsDataChannel<>(RPM, Double.isFinite(rpm) ? SensorReading.valid(rpm, "rpm", gameTime)
                : SensorReading.<Double>failed("rpm", gameTime)));
        if (gauge instanceof StressGaugeBlockEntity stressometer) result.addAll(stressSignals(stress(stressometer), gameTime));
        result.add(new SensorAvailability(true, gameTime).channel(gameTime, 0));
        return List.copyOf(result);
    }

    static List<AvionicsDataChannel<?>> stressSignals(Stress stress, long gameTime) {
        return List.of(
                new AvionicsDataChannel<>(STRESS_USED, SensorReading.valid(stress.used(), "su", gameTime)),
                new AvionicsDataChannel<>(STRESS_CAPACITY, SensorReading.valid(stress.capacity(), "su", gameTime)),
                new AvionicsDataChannel<>(STRESS_RATIO, Double.isFinite(stress.ratio())
                        ? SensorReading.valid(stress.ratio(), "ratio", gameTime)
                        : SensorReading.<Double>failed("ratio", gameTime)),
                new AvionicsDataChannel<>(OVERSTRESSED, SensorReading.valid(stress.overstressed(), "boolean", gameTime)));
    }
}
