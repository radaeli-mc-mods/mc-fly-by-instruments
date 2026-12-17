package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

/**
 * The widget catalogue. Closed in beta.6; the id string keeps the NBT open to future types (an unknown id loads as a
 * hidden widget, not a deleted one). Sizes are in slots (2 per cell per axis).
 *
 * @param maxSources 0 for widgets that read no source ({@code cas}, {@code label})
 * @param defaultW   size of a widget dropped from the palette
 */
public enum EicasWidgetType {
    BAR("bar", 1, 1, 1, 1, 2),
    ARC("arc", 2, 2, 1, 2, 2),
    READOUT("readout", 1, 1, 1, 2, 1),
    BAR_GROUP("bar_group", 2, 1, 8, 4, 2),
    CAS("cas", 2, 2, 0, 4, 4),
    LABEL("label", 1, 1, 0, 2, 1);

    private final String id;
    private final int minW, minH, maxSources, defaultW, defaultH;

    EicasWidgetType(String id, int minW, int minH, int maxSources, int defaultW, int defaultH) {
        this.id = id;
        this.minW = minW;
        this.minH = minH;
        this.maxSources = maxSources;
        this.defaultW = defaultW;
        this.defaultH = defaultH;
    }

    public String id() { return id; }
    public int minW() { return minW; }
    public int minH() { return minH; }
    public int maxSources() { return maxSources; }
    public int defaultW() { return defaultW; }
    public int defaultH() { return defaultH; }
    public boolean usesSources() { return maxSources > 0; }

    /** The type with this id, or null when unknown (a future or foreign type). */
    public static EicasWidgetType byId(String id) {
        if (id == null) return null;
        for (EicasWidgetType type : values()) if (type.id.equals(id)) return type;
        return null;
    }
}
