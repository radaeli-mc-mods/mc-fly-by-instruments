package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * An EICAS layout as a script sees it (docs/eicas-plan.md §8): plain maps and lists, the field names of the NBT in
 * camel case, pages and slot positions counted from 1 as everywhere in Lua. Pure, so the tests need no ComputerCraft.
 */
public final class EicasLua {
    private EicasLua() {}

    /** Outcome of {@link #parse}: the layout, or why the table is not one. */
    public record Parsed(EicasScreenData data, String error) {
        public boolean ok() { return error == null; }
    }

    // ---- to Lua ------------------------------------------------------------------------------------------------

    public static Map<String, Object> layout(EicasScreenData data) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("version", data.version());
        result.put("activePage", data.activePage() + 1);
        result.put("autoPage", data.autoPage());
        result.put("mode", data.mode().id());
        List<Object> pages = new ArrayList<>();
        for (Page page : data.pages()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", page.name());
            List<Object> widgets = new ArrayList<>();
            for (Widget widget : page.widgets()) widgets.add(widget(widget));
            entry.put("widgets", widgets);
            pages.add(entry);
        }
        result.put("pages", pages);
        return result;
    }

    private static Map<String, Object> widget(Widget widget) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", widget.type());
        result.put("x", widget.x() + 1);
        result.put("y", widget.y() + 1);
        result.put("w", widget.w());
        result.put("h", widget.h());
        result.put("sources", new ArrayList<>(widget.sources()));
        result.put("label", widget.label());
        result.put("unit", widget.unit());
        result.put("decimals", widget.decimals());
        result.put("vertical", widget.vertical());
        Map<String, Object> ranges = new LinkedHashMap<>();
        ranges.put("mode", widget.ranges().mode().id());
        ranges.put("caution", widget.ranges().cautionPercent());
        ranges.put("warning", widget.ranges().warningPercent());
        ranges.put("inverted", widget.ranges().inverted());
        result.put("ranges", ranges);
        result.put("includeGpws", widget.includeGpws());
        result.put("text", widget.text());
        result.put("subLabels", new ArrayList<>(widget.subLabels()));
        result.put("hidden", widget.hidden());
        result.put("scale", widget.scale());
        return result;
    }

    /** One reading as a script sees it ({@code severity}: none, caution or warning); unknown numbers are left out. */
    public static Map<String, Object> reading(EicasReading reading) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", reading.status());
        result.put("kind", reading.kind());
        if (!reading.label().isEmpty()) result.put("label", reading.label());
        result.put("ratio", (double) reading.ratio());
        if (Double.isFinite(reading.value())) result.put("value", reading.value());
        if (Double.isFinite(reading.capacity())) result.put("capacity", reading.capacity());
        result.put("unit", reading.unit());
        result.put("severity", SystemAlerts.severityId(reading.severity()));
        return result;
    }

    // ---- from Lua ----------------------------------------------------------------------------------------------

    /**
     * Reads a layout table. Absent {@code activePage}, {@code autoPage} and {@code mode} keep what {@code current}
     * has; the revision is never taken from the script. The result still has to pass
     * {@link EicasScreenData#validate}: this only refuses what is not a layout at all (wrong types, holes).
     */
    public static Parsed parse(Object table, EicasScreenData current) {
        try {
            Map<?, ?> map = map(table, "layout");
            List<Object> pageList = list(map.get("pages"), "pages");
            if (pageList.isEmpty()) return fail("pages must not be empty");
            List<Page> pages = new ArrayList<>();
            for (int index = 0; index < pageList.size(); index++) {
                pages.add(page(pageList.get(index), "page " + (index + 1)));
            }
            int active = map.containsKey("activePage") ? integer(map.get("activePage"), "activePage") - 1
                    : current.activePage();
            if (active < 0 || active >= pages.size()) return fail("activePage out of range");
            boolean auto = map.containsKey("autoPage") ? bool(map.get("autoPage"), "autoPage") : current.autoPage();
            EicasScreenData.DisplayMode mode = current.mode();
            if (map.containsKey("mode")) {
                String id = text(map.get("mode"), "mode");
                mode = EicasScreenData.DisplayMode.byId(id);
                if (!mode.id().equalsIgnoreCase(id)) return fail("mode must be auto, day or night");
            }
            return new Parsed(new EicasScreenData(current.version(), current.revision(), pages, active, auto, mode),
                    null);
        } catch (IllegalArgumentException invalid) {
            return fail(invalid.getMessage());
        }
    }

    private static Parsed fail(String reason) { return new Parsed(null, reason); }

    private static Page page(Object value, String where) {
        Map<?, ?> map = map(value, where);
        List<Widget> widgets = new ArrayList<>();
        List<Object> list = map.containsKey("widgets") ? list(map.get("widgets"), where + ": widgets") : List.of();
        for (int index = 0; index < list.size(); index++) {
            widgets.add(widget(list.get(index), where + ", widget " + (index + 1)));
        }
        return new Page(map.containsKey("name") ? text(map.get("name"), where + ": name") : "", widgets);
    }

    private static Widget widget(Object value, String where) {
        Map<?, ?> map = map(value, where);
        String type = text(map.get("type"), where + ": type");
        int x = integer(map.get("x"), where + ": x") - 1, y = integer(map.get("y"), where + ": y") - 1;
        int w = integer(map.get("w"), where + ": w"), h = integer(map.get("h"), where + ": h");
        List<String> sources = strings(map.get("sources"), where + ": sources");
        EicasRanges ranges = EicasRanges.SOURCE;
        if (map.get("ranges") != null) {
            Map<?, ?> r = map(map.get("ranges"), where + ": ranges");
            String modeId = r.containsKey("mode") ? text(r.get("mode"), where + ": ranges.mode") : "source";
            EicasRanges.Mode mode = EicasRanges.Mode.byId(modeId);
            if (!mode.id().equalsIgnoreCase(modeId)) throw new IllegalArgumentException(where + ": ranges.mode must be source or custom");
            boolean inverted = r.containsKey("inverted") && bool(r.get("inverted"), where + ": ranges.inverted");
            ranges = new EicasRanges(mode,
                    r.containsKey("caution") ? integer(r.get("caution"), where + ": ranges.caution") : inverted ? 80 : 20,
                    r.containsKey("warning") ? integer(r.get("warning"), where + ": ranges.warning") : inverted ? 95 : 5,
                    inverted);
        }
        return new Widget(type, x, y, w, h, sources,
                optionalText(map, "label", where), map.containsKey("unit") ? text(map.get("unit"), where + ": unit") : "auto",
                map.containsKey("decimals") ? integer(map.get("decimals"), where + ": decimals") : 0,
                !map.containsKey("vertical") || bool(map.get("vertical"), where + ": vertical"), ranges,
                map.containsKey("includeGpws") && bool(map.get("includeGpws"), where + ": includeGpws"),
                optionalText(map, "text", where), strings(map.get("subLabels"), where + ": subLabels"),
                map.containsKey("hidden") && bool(map.get("hidden"), where + ": hidden"),
                map.get("scale") != null ? integer(map.get("scale"), where + ": scale") : 0);
    }

    private static String optionalText(Map<?, ?> map, String key, String where) {
        return map.containsKey(key) ? text(map.get(key), where + ": " + key) : "";
    }

    private static Map<?, ?> map(Object value, String what) {
        if (value instanceof Map<?, ?> map) return map;
        throw new IllegalArgumentException(what + " must be a table");
    }

    /** A Lua array: a list, or a table keyed 1..n without holes. */
    private static List<Object> list(Object value, String what) {
        if (value instanceof List<?> list) return new ArrayList<>(list);
        if (!(value instanceof Map<?, ?> map)) throw new IllegalArgumentException(what + " must be a list");
        TreeMap<Integer, Object> ordered = new TreeMap<>();
        for (var entry : map.entrySet()) {
            if (!(entry.getKey() instanceof Number key) || key.doubleValue() != Math.rint(key.doubleValue())) {
                throw new IllegalArgumentException(what + " must be a list");
            }
            ordered.put(key.intValue(), entry.getValue());
        }
        int expected = 1;
        for (int key : ordered.keySet()) {
            if (key != expected++) throw new IllegalArgumentException(what + " must be a list without holes");
        }
        return new ArrayList<>(ordered.values());
    }

    private static List<String> strings(Object value, String what) {
        if (value == null) return List.of();
        List<String> result = new ArrayList<>();
        for (Object item : list(value, what)) result.add(text(item, what));
        return result;
    }

    private static String text(Object value, String what) {
        if (value instanceof String string) return string;
        throw new IllegalArgumentException(what + " must be a string");
    }

    private static boolean bool(Object value, String what) {
        if (value instanceof Boolean flag) return flag;
        throw new IllegalArgumentException(what + " must be a boolean");
    }

    private static int integer(Object value, String what) {
        if (value instanceof Number number && Double.isFinite(number.doubleValue())
                && number.doubleValue() == Math.rint(number.doubleValue())
                && Math.abs(number.doubleValue()) < 1_000_000) {
            return number.intValue();
        }
        throw new IllegalArgumentException(what + " must be a whole number");
    }
}
