package com.radaeli.aeronauticsflybyinstruments.client;

/**
 * Exports the real display layout as polygons for a static marketing render.
 * Prints {"square": [...], "wide": [...]}: the 2x2 and 3x3 lenses, daylight palette.
 */
public final class DisplaySnapshot {
    public static void main(String[] args) {
        var state = new AttitudeDisplayState(AttitudeDisplayState.Status.OK,
                4, 18, 128, 24, 1f, 1f);
        System.out.println("{\"square\":" + polygons(state, AttitudeDisplayLayout.Frame.SQUARE)
                + ",\"wide\":" + polygons(state, AttitudeDisplayLayout.Frame.WIDE) + "}");
    }

    private static String polygons(AttitudeDisplayState state, AttitudeDisplayLayout.Frame frame) {
        var json = new StringBuilder("[");
        AttitudeDisplayLayout.build((color, xy, count) -> {
            if (json.length() > 1) json.append(',');
            json.append("{\"color\":").append(color).append(",\"xy\":[");
            for (int i = 0; i < count * 2; i++) {
                if (i > 0) json.append(',');
                json.append(xy[i]);
            }
            json.append("]}");
        }, state, 0, frame);
        return json.append(']').toString();
    }
}
