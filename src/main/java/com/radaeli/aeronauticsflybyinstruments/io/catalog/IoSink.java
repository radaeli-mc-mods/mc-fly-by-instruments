package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Where readers put what they find. Each value is fetched on its own, so a getter that fails (another mod changed
 * it) only blanks that channel.
 */
public final class IoSink {
    private final List<IoValue> values = new ArrayList<>();
    private final Set<String> channels = new HashSet<>();
    private final Consumer<Throwable> failures;

    public IoSink(Consumer<Throwable> failures) {
        this.failures = failures;
    }

    public void number(String channel, String unit, Supplier<? extends Number> value) {
        add(channel, unit, () -> {
            Number number = value.get();
            return number == null || !Double.isFinite(number.doubleValue()) ? null : number.doubleValue();
        });
    }

    public void flag(String channel, BooleanSupplier value) {
        add(channel, "", value::getAsBoolean);
    }

    public void text(String channel, Supplier<String> value) {
        add(channel, "", value::get);
    }

    private void add(String channel, String unit, Supplier<Object> value) {
        if (!channels.add(channel)) return;
        Object found = null;
        try {
            found = value.get();
        } catch (RuntimeException | LinkageError failure) {
            failures.accept(failure);
        }
        values.add(new IoValue(channel, unit, found));
    }

    public List<IoValue> values() {
        return List.copyOf(values);
    }
}
