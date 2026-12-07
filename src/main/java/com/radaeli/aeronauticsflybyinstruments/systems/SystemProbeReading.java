package com.radaeli.aeronauticsflybyinstruments.systems;

import java.util.Locale;

/**
 * What a System Probe read from the block behind it, summed over every tank or energy store the block exposes on
 * that face. {@code amount} and {@code capacity} are in millibuckets for a fluid and FE for energy.
 *
 * @param status {@link Status#OK}, or why there is no reading
 */
public record SystemProbeReading(Status status, Kind kind, long amount, long capacity, long gameTime) {
    public enum Status {
        OK,
        /** The block behind the probe has no tank or energy store (of the kind asked for). */
        NO_TARGET,
        /** The chunk behind is not loaded, or the probe was never sampled. */
        UNAVAILABLE;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    public enum Kind {
        NONE, FLUID, ENERGY;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public String unit() {
            return switch (this) {
                case FLUID -> "mB";
                case ENERGY -> "FE";
                case NONE -> "";
            };
        }
    }

    public static final SystemProbeReading UNAVAILABLE = new SystemProbeReading(Status.UNAVAILABLE, Kind.NONE, 0, 0, -1);

    public SystemProbeReading {
        if (status == null) status = Status.UNAVAILABLE;
        if (kind == null) kind = Kind.NONE;
        amount = Math.max(0, amount);
        capacity = Math.max(0, capacity);
        if (status == Status.OK && (kind == Kind.NONE || capacity <= 0)) status = Status.NO_TARGET;
    }

    public static SystemProbeReading noTarget(long gameTime) {
        return new SystemProbeReading(Status.NO_TARGET, Kind.NONE, 0, 0, gameTime);
    }

    public boolean ok() { return status == Status.OK; }

    /** Fill level 0..1, or NaN without a reading. */
    public double ratio() {
        return ok() ? Math.min(1.0, (double) amount / capacity) : Double.NaN;
    }

    /** Sum of several tanks (or stores): amounts and capacities add up. Negative values count as zero. */
    public record Totals(long amount, long capacity) {
        public static Totals of(long[] amounts, long[] capacities) {
            long amount = 0, capacity = 0;
            for (int index = 0; index < Math.min(amounts.length, capacities.length); index++) {
                long tankCapacity = Math.max(0, capacities[index]);
                capacity = saturatedAdd(capacity, tankCapacity);
                amount = saturatedAdd(amount, Math.clamp(amounts[index], 0L, tankCapacity));
            }
            return new Totals(amount, capacity);
        }

        public Totals plus(Totals other) {
            return new Totals(saturatedAdd(amount, other.amount), saturatedAdd(capacity, other.capacity));
        }

        private static long saturatedAdd(long a, long b) {
            long sum = a + Math.max(0, b);
            return sum < a ? Long.MAX_VALUE : sum;
        }
    }

    /**
     * Picks what the probe reports: the mode's kind, or in AUTO the fluid when the block has a tank and the energy
     * otherwise. A kind whose capacity is zero does not exist on that block.
     */
    public static SystemProbeReading resolve(SystemProbeConfig.Mode mode, Totals fluid, Totals energy, long gameTime) {
        boolean hasFluid = fluid != null && fluid.capacity() > 0;
        boolean hasEnergy = energy != null && energy.capacity() > 0;
        Kind kind = switch (mode) {
            case FLUID -> hasFluid ? Kind.FLUID : Kind.NONE;
            case ENERGY -> hasEnergy ? Kind.ENERGY : Kind.NONE;
            case AUTO -> hasFluid ? Kind.FLUID : hasEnergy ? Kind.ENERGY : Kind.NONE;
        };
        if (kind == Kind.NONE) return noTarget(gameTime);
        Totals totals = kind == Kind.FLUID ? fluid : energy;
        return new SystemProbeReading(Status.OK, kind, totals.amount(), totals.capacity(), gameTime);
    }
}
