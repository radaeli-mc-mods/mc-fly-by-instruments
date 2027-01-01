package com.radaeli.aeronauticsflybyinstruments.io.flow;

import java.util.Locale;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;

/** What travels through a pin. {@link #ANY} is only ever an input, for nodes that take whatever comes. */
public enum FlowType {
    /** Says what runs next; carries no value. */
    FLOW, NUMBER, BOOL, OPTION, TEXT, ANY;

    public static FlowType of(ValueType type) {
        return switch (type) {
            case NUMBER -> NUMBER;
            case BOOL -> BOOL;
            case OPTION -> OPTION;
            case TEXT -> TEXT;
        };
    }

    /** {@link #ANY} for a word this version does not know. */
    public static FlowType of(String id) {
        for (FlowType type : values()) if (type.id().equals(id)) return type;
        return ANY;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** A yes is 1 as a number, an option is its word as a text, and a word can pick an option. Nothing else converts. */
    public boolean fits(FlowType input) {
        if (this == input) return true;
        if (this == FLOW || input == FLOW) return false;
        return input == ANY || this == BOOL && input == NUMBER || this == OPTION && input == TEXT
                || this == TEXT && input == OPTION;
    }
}
