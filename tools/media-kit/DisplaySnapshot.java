package com.radaeli.aeronauticsflybyinstruments.client;

/** Exports the real display layout as polygons for a static marketing render. */
public final class DisplaySnapshot {
    public static void main(String[] args) {
        var state = new AttitudeDisplayState(AttitudeDisplayState.Status.OK,
                4, 18, 128, Double.NaN, 1f, 0f);
        var json = new StringBuilder("[");
        AttitudeDisplayLayout.build((color, xy, count) -> {
            if (json.length() > 1) json.append(',');
            json.append("{\"color\":").append(color).append(",\"xy\":[");
            for (int i = 0; i < count * 2; i++) {
                if (i > 0) json.append(',');
                json.append(xy[i]);
            }
            json.append("]}");
        }, state);
        System.out.println(json.append(']'));
    }
}
