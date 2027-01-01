package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Where readers put what they find. Each value is fetched on its own, so a getter that fails (another mod changed
 * it) only blanks that channel. A {@linkplain #describing() describing} sink notes the channels and fetches nothing.
 */
public final class IoSink {
    private final List<IoValue> values = new ArrayList<>();
    private final List<ChannelSpec> specs = new ArrayList<>();
    private final Set<String> channels = new HashSet<>();
    /** Null while describing. */
    @Nullable private final Consumer<Throwable> failures;

    public IoSink(Consumer<Throwable> failures) {
        this.failures = failures;
    }

    private IoSink() {
        this.failures = null;
    }

    public static IoSink describing() {
        return new IoSink();
    }

    public void number(String channel, String unit, Supplier<? extends Number> value) {
        number(channel, unit, null, value);
    }

    public void number(String channel, String unit, @Nullable ValueRange range, Supplier<? extends Number> value) {
        add(ChannelSpec.number(channel, unit, range), () -> {
            Number number = value.get();
            return number == null || !Double.isFinite(number.doubleValue()) ? null : number.doubleValue();
        });
    }

    public void flag(String channel, BooleanSupplier value) {
        add(ChannelSpec.flag(channel), value::getAsBoolean);
    }

    public void text(String channel, Supplier<String> value) {
        add(ChannelSpec.text(channel), value::get);
    }

    /** A text that is always one of {@code options}. */
    public void option(String channel, List<String> options, Supplier<String> value) {
        add(ChannelSpec.option(channel, options), value::get);
    }

    private void add(ChannelSpec spec, Supplier<Object> value) {
        if (!channels.add(spec.id())) return;
        specs.add(spec);
        if (failures == null) return;
        Object found = null;
        boolean failed = false;
        try {
            found = value.get();
        } catch (RuntimeException | LinkageError failure) {
            failed = true;
            failures.accept(failure);
        }
        values.add(new IoValue(spec.id(), spec.unit(), found, failed));
    }

    /** What was read; empty for a describing sink. */
    public List<IoValue> values() {
        return List.copyOf(values);
    }

    public List<ChannelSpec> specs() {
        return List.copyOf(specs);
    }
}
