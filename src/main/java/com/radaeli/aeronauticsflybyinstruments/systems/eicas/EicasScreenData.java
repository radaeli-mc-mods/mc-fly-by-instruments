package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The layout of one EICAS screen: pages of widgets on the slot grid of the screen (2 slots per cell per axis). Immutable;
 * edit with the {@code with...} methods (copy and modify). Pure apart from {@link Limits#fromConfig()}.
 *
 * <p>The same {@link #validate(Limits)} guards NBT, the edit payload and Lua. {@link #load} is tolerant instead: it
 * drops what is out of range and keeps the rest ({@code hidden} widgets are kept but not drawn).
 */
public record EicasScreenData(int version, int revision, List<Page> pages, int activePage, boolean autoPage,
                              DisplayMode mode) {
    public static final int VERSION = 1;
    public static final int MAX_PAGE_NAME = 6;
    public static final int MAX_LABEL = 16;
    public static final int MAX_TEXT = 12;
    public static final int MAX_SUB_LABEL = 4;
    public static final int MAX_UNIT = 8;
    public static final int MAX_DECIMALS = 2;
    public static final int SLOTS_PER_CELL = 2;
    /** Widget text scale, percent of the design size: {@link #SCALE_AUTO} lets the renderer pick it. */
    public static final int SCALE_AUTO = 0;
    public static final int SCALE_MIN = 50;
    public static final int SCALE_MAX = 300;
    public static final int SCALE_STEP = 25;

    public enum DisplayMode {
        AUTO, DAY, NIGHT;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static DisplayMode byId(String id) {
            for (DisplayMode mode : values()) if (mode.id().equalsIgnoreCase(id == null ? "" : id)) return mode;
            return AUTO;
        }
    }

    /** Server limits ({@code ModConfig}); {@link #DEFAULT} is what the config defaults to. */
    public record Limits(int maxScreenCells, int maxPages, int maxWidgetsPerPage) {
        public static final Limits DEFAULT = new Limits(6, 6, 32);

        public Limits {
            maxScreenCells = Math.max(1, maxScreenCells);
            maxPages = Math.max(1, maxPages);
            maxWidgetsPerPage = Math.max(1, maxWidgetsPerPage);
        }

        public static Limits fromConfig() {
            return new Limits(ModConfig.EICAS_MAX_SCREEN_CELLS.get(), ModConfig.EICAS_MAX_PAGES.get(),
                    ModConfig.EICAS_MAX_WIDGETS_PER_PAGE.get());
        }

        /** Slots along one side of the biggest screen. */
        public int maxSlots() { return maxScreenCells * SLOTS_PER_CELL; }
    }

    /** Outcome of {@link #validate}: {@link #OK} or the reason it was refused. */
    public record Validation(String error) {
        public static final Validation OK = new Validation(null);

        public boolean ok() { return error == null; }

        public String reason() { return error == null ? "" : error; }
    }

    /**
     * One widget. {@code x, y, w, h} are in slots of the (unrotated) screen grid. {@code hidden} is stored: a widget
     * overlapping another at load, or of an unknown type, stays in the layout but is not drawn. A widget that merely
     * does not fit the current screen is not hidden in the data (see {@link EicasLayout#visible}).
     */
    public record Widget(String type, int x, int y, int w, int h, List<String> sources, String label, String unit,
                         int decimals, boolean vertical, EicasRanges ranges, boolean includeGpws, String text,
                         List<String> subLabels, boolean hidden, int scale) {
        public Widget {
            type = type == null ? "" : type;
            sources = sources == null ? List.of() : List.copyOf(sources);
            label = label == null ? "" : label;
            unit = unit == null || unit.isEmpty() ? "auto" : unit;
            ranges = ranges == null ? EicasRanges.SOURCE : ranges;
            text = text == null ? "" : text;
            subLabels = subLabels == null ? List.of() : List.copyOf(subLabels);
        }

        /** A fresh widget of the type, source-less, with the defaults of the palette size at the position. */
        public static Widget of(EicasWidgetType type, int x, int y) {
            return of(type, x, y, type.defaultW(), type.defaultH());
        }

        public static Widget of(EicasWidgetType type, int x, int y, int w, int h) {
            return new Widget(type.id(), x, y, w, h, List.of(), "", "auto", 0, true, EicasRanges.SOURCE, false, "",
                    List.of(), false, SCALE_AUTO);
        }

        /** The catalogue type, or null for an unknown id. */
        public EicasWidgetType kind() { return EicasWidgetType.byId(type); }

        public Widget withBounds(int nx, int ny, int nw, int nh) {
            return new Widget(type, nx, ny, nw, nh, sources, label, unit, decimals, vertical, ranges, includeGpws, text,
                    subLabels, hidden, scale);
        }

        public Widget withPosition(int nx, int ny) { return withBounds(nx, ny, w, h); }

        public Widget withSize(int nw, int nh) { return withBounds(x, y, nw, nh); }

        public Widget withSources(List<String> value) {
            return new Widget(type, x, y, w, h, value, label, unit, decimals, vertical, ranges, includeGpws, text,
                    subLabels, hidden, scale);
        }

        public Widget withLabel(String value) {
            return new Widget(type, x, y, w, h, sources, value, unit, decimals, vertical, ranges, includeGpws, text,
                    subLabels, hidden, scale);
        }

        public Widget withUnit(String value) {
            return new Widget(type, x, y, w, h, sources, label, value, decimals, vertical, ranges, includeGpws, text,
                    subLabels, hidden, scale);
        }

        public Widget withDecimals(int value) {
            return new Widget(type, x, y, w, h, sources, label, unit, value, vertical, ranges, includeGpws, text,
                    subLabels, hidden, scale);
        }

        public Widget withVertical(boolean value) {
            return new Widget(type, x, y, w, h, sources, label, unit, decimals, value, ranges, includeGpws, text,
                    subLabels, hidden, scale);
        }

        public Widget withRanges(EicasRanges value) {
            return new Widget(type, x, y, w, h, sources, label, unit, decimals, vertical, value, includeGpws, text,
                    subLabels, hidden, scale);
        }

        public Widget withIncludeGpws(boolean value) {
            return new Widget(type, x, y, w, h, sources, label, unit, decimals, vertical, ranges, value, text,
                    subLabels, hidden, scale);
        }

        public Widget withText(String value) {
            return new Widget(type, x, y, w, h, sources, label, unit, decimals, vertical, ranges, includeGpws, value,
                    subLabels, hidden, scale);
        }

        public Widget withSubLabels(List<String> value) {
            return new Widget(type, x, y, w, h, sources, label, unit, decimals, vertical, ranges, includeGpws, text,
                    value, hidden, scale);
        }

        public Widget withHidden(boolean value) {
            return new Widget(type, x, y, w, h, sources, label, unit, decimals, vertical, ranges, includeGpws, text,
                    subLabels, value, scale);
        }

        public Widget withScale(int value) {
            return new Widget(type, x, y, w, h, sources, label, unit, decimals, vertical, ranges, includeGpws, text,
                    subLabels, hidden, value);
        }

        /** Source keys of Stressometers and Speedometers shifted by the offset between tables; probes are unchanged. */
        public Widget rebased(int dx, int dy, int dz) {
            if (sources.isEmpty() || dx == 0 && dy == 0 && dz == 0) return this;
            List<String> moved = new ArrayList<>(sources.size());
            for (String key : sources) moved.add(rebaseKey(key, dx, dy, dz));
            return withSources(moved);
        }
    }

    public record Page(String name, List<Widget> widgets) {
        public static final Page EMPTY = new Page("", List.of());

        public Page {
            name = name == null ? "" : name;
            widgets = widgets == null ? List.of() : List.copyOf(widgets);
        }

        public Page withName(String value) { return new Page(value, widgets); }

        public Page withWidgets(List<Widget> value) { return new Page(name, value); }

        public Page withWidget(int index, Widget widget) {
            List<Widget> copy = new ArrayList<>(widgets);
            copy.set(index, widget);
            return withWidgets(copy);
        }

        public Page plus(Widget widget) {
            List<Widget> copy = new ArrayList<>(widgets);
            copy.add(widget);
            return withWidgets(copy);
        }

        public Page without(int index) {
            List<Widget> copy = new ArrayList<>(widgets);
            copy.remove(index);
            return withWidgets(copy);
        }

        /** Every source key the page reads, once each (what auto-page and sampling look at). */
        public Set<String> keys() {
            Set<String> keys = new LinkedHashSet<>();
            for (Widget widget : widgets) keys.addAll(widget.sources());
            return keys;
        }
    }

    public static final EicasScreenData EMPTY = new EicasScreenData(VERSION, 0, List.of(Page.EMPTY), 0, false,
            DisplayMode.AUTO);

    public EicasScreenData {
        version = Math.max(1, version);
        pages = pages == null || pages.isEmpty() ? List.of(Page.EMPTY) : List.copyOf(pages);
        activePage = Math.clamp(activePage, 0, pages.size() - 1);
        mode = mode == null ? DisplayMode.AUTO : mode;
    }

    public EicasScreenData withPages(List<Page> value) {
        return new EicasScreenData(version, revision, value, activePage, autoPage, mode);
    }

    public EicasScreenData withPage(int index, Page page) {
        List<Page> copy = new ArrayList<>(pages);
        copy.set(index, page);
        return withPages(copy);
    }

    public EicasScreenData withActivePage(int value) {
        return new EicasScreenData(version, revision, pages, value, autoPage, mode);
    }

    public EicasScreenData withAutoPage(boolean value) {
        return new EicasScreenData(version, revision, pages, activePage, value, mode);
    }

    public EicasScreenData withMode(DisplayMode value) {
        return new EicasScreenData(version, revision, pages, activePage, autoPage, value);
    }

    public EicasScreenData withRevision(int value) {
        return new EicasScreenData(version, value, pages, activePage, autoPage, mode);
    }

    /** The same layout one edit later (the clients ask for the layout when the revision they hold is behind). */
    public EicasScreenData bumped() { return withRevision(revision + 1); }

    public Page page() { return pages.get(activePage); }

    /** Whether any widget of any page reads something. */
    public boolean hasWidgets() {
        return pages.stream().anyMatch(page -> !page.widgets().isEmpty());
    }

    /** Whether this holds a layout worth keeping (a page with a widget, or a named page, or more than one page). */
    public boolean hasContent() {
        return pages.size() > 1 || pages.stream().anyMatch(page -> !page.widgets().isEmpty() || !page.name().isEmpty());
    }

    /** Source keys of Stressometers and Speedometers shifted by the offset between tables; probes are unchanged. */
    public EicasScreenData rebased(int dx, int dy, int dz) {
        if (dx == 0 && dy == 0 && dz == 0) return this;
        List<Page> moved = new ArrayList<>();
        for (Page page : pages) {
            moved.add(page.withWidgets(page.widgets().stream().map(widget -> widget.rebased(dx, dy, dz)).toList()));
        }
        return withPages(moved);
    }

    static String rebaseKey(String key, int dx, int dy, int dz) {
        String prefix = key.startsWith(GaugeModuleLogic.STRESS) ? GaugeModuleLogic.STRESS
                : key.startsWith(GaugeModuleLogic.SPEED) ? GaugeModuleLogic.SPEED : null;
        if (prefix == null) return key;
        int[] position = GaugeModuleLogic.position(key.substring(prefix.length()));
        if (position == null) return key;
        return prefix + (position[0] + dx) + "," + (position[1] + dy) + "," + (position[2] + dz);
    }

    // ---- validation -------------------------------------------------------------------------------------------

    /** Whether this layout is acceptable as it stands (edit payload, Lua, NBT): the reason when not. */
    public Validation validate(Limits limits) {
        if (pages.isEmpty() || pages.size() > limits.maxPages()) return fail("pages must be 1.." + limits.maxPages());
        if (activePage < 0 || activePage >= pages.size()) return fail("active page out of range");
        for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {
            Page page = pages.get(pageIndex);
            String where = "page " + (pageIndex + 1);
            if (page.name().length() > MAX_PAGE_NAME) return fail(where + ": name longer than " + MAX_PAGE_NAME);
            if (page.widgets().size() > limits.maxWidgetsPerPage()) {
                return fail(where + ": more than " + limits.maxWidgetsPerPage() + " widgets");
            }
            for (int index = 0; index < page.widgets().size(); index++) {
                Widget widget = page.widgets().get(index);
                String error = validateWidget(widget, limits);
                if (error != null) return fail(where + ", widget " + (index + 1) + ": " + error);
                if (widget.hidden()) continue;
                for (int other = 0; other < index; other++) {
                    Widget previous = page.widgets().get(other);
                    if (!previous.hidden() && EicasLayout.collides(widget, previous)) {
                        return fail(where + ": widgets " + (other + 1) + " and " + (index + 1) + " overlap");
                    }
                }
            }
        }
        return Validation.OK;
    }

    private static Validation fail(String reason) { return new Validation(reason); }

    private static String validateWidget(Widget widget, Limits limits) {
        EicasWidgetType kind = widget.kind();
        if (kind == null && !widget.hidden()) return "unknown type '" + widget.type() + "'";
        int maxSlots = limits.maxSlots();
        if (widget.x() < 0 || widget.y() < 0 || widget.w() < 1 || widget.h() < 1
                || widget.x() + widget.w() > maxSlots || widget.y() + widget.h() > maxSlots) {
            return "outside the " + maxSlots + "x" + maxSlots + " slot grid";
        }
        if (kind != null && (widget.w() < kind.minW() || widget.h() < kind.minH())) {
            return kind.id() + " is at least " + kind.minW() + "x" + kind.minH();
        }
        int maxSources = kind == null ? EicasWidgetType.BAR_GROUP.maxSources() : kind.maxSources();
        if (widget.sources().size() > maxSources) return "more than " + maxSources + " sources";
        for (String key : widget.sources()) {
            if (key.isEmpty() || !GaugeModuleLogic.validKey(key)) return "invalid source '" + key + "'";
        }
        if (widget.label().length() > MAX_LABEL) return "label longer than " + MAX_LABEL;
        if (widget.text().length() > MAX_TEXT) return "text longer than " + MAX_TEXT;
        if (widget.unit().length() > MAX_UNIT) return "unit longer than " + MAX_UNIT;
        if (widget.decimals() < 0 || widget.decimals() > MAX_DECIMALS) return "decimals must be 0.." + MAX_DECIMALS;
        if (widget.subLabels().size() > EicasWidgetType.BAR_GROUP.maxSources()) return "too many sub-labels";
        for (String sub : widget.subLabels()) {
            if (sub.length() > MAX_SUB_LABEL) return "sub-label longer than " + MAX_SUB_LABEL;
        }
        if (!widget.ranges().valid()) return "ranges out of order";
        if (widget.scale() != SCALE_AUTO && (widget.scale() < SCALE_MIN || widget.scale() > SCALE_MAX)) {
            return "scale must be 0 (auto) or " + SCALE_MIN + ".." + SCALE_MAX;
        }
        return null;
    }

    // ---- NBT ---------------------------------------------------------------------------------------------------

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", version);
        tag.putInt("Revision", revision);
        tag.putInt("Active", activePage);
        tag.putBoolean("Auto", autoPage);
        tag.putString("Mode", mode.id());
        ListTag list = new ListTag();
        for (Page page : pages) {
            CompoundTag pageTag = new CompoundTag();
            pageTag.putString("Name", page.name());
            ListTag widgets = new ListTag();
            for (Widget widget : page.widgets()) widgets.add(saveWidget(widget));
            pageTag.put("Widgets", widgets);
            list.add(pageTag);
        }
        tag.put("Pages", list);
        return tag;
    }

    private static CompoundTag saveWidget(Widget widget) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", widget.type());
        tag.putInt("X", widget.x());
        tag.putInt("Y", widget.y());
        tag.putInt("W", widget.w());
        tag.putInt("H", widget.h());
        tag.put("Sources", stringList(widget.sources()));
        tag.putString("Label", widget.label());
        tag.putString("Unit", widget.unit());
        tag.putInt("Decimals", widget.decimals());
        tag.putBoolean("Vertical", widget.vertical());
        tag.put("Ranges", widget.ranges().save());
        tag.putBoolean("Gpws", widget.includeGpws());
        tag.putString("Text", widget.text());
        tag.put("SubLabels", stringList(widget.subLabels()));
        tag.putBoolean("Hidden", widget.hidden());
        if (widget.scale() != SCALE_AUTO) tag.putInt("Scale", widget.scale());
        return tag;
    }

    private static ListTag stringList(List<String> values) {
        ListTag list = new ListTag();
        for (String value : values) list.add(StringTag.valueOf(value));
        return list;
    }

    /** Tolerant load with the default limits. */
    public static EicasScreenData load(CompoundTag tag) { return load(tag, Limits.DEFAULT); }

    /**
     * Tolerant load: pages and widgets beyond the limits, widgets outside the grid, invalid keys and over-long text
     * are dropped or trimmed; a widget overlapping an earlier one becomes hidden, an unknown type is kept hidden. The
     * result always passes {@link #validate(Limits)}.
     */
    public static EicasScreenData load(CompoundTag tag, Limits limits) {
        if (tag == null) return EMPTY;
        List<Page> pages = new ArrayList<>();
        ListTag pageList = tag.getList("Pages", Tag.TAG_COMPOUND);
        for (int index = 0; index < pageList.size() && pages.size() < limits.maxPages(); index++) {
            pages.add(loadPage(pageList.getCompound(index), limits));
        }
        return new EicasScreenData(tag.contains("Version", Tag.TAG_INT) ? tag.getInt("Version") : VERSION,
                Math.max(0, tag.getInt("Revision")), pages, tag.getInt("Active"), tag.getBoolean("Auto"),
                DisplayMode.byId(tag.getString("Mode")));
    }

    private static Page loadPage(CompoundTag tag, Limits limits) {
        List<Widget> widgets = new ArrayList<>();
        ListTag list = tag.getList("Widgets", Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size() && widgets.size() < limits.maxWidgetsPerPage(); index++) {
            Widget widget = loadWidget(list.getCompound(index), limits);
            if (widget == null) continue;
            if (!widget.hidden()) {
                for (Widget previous : widgets) {
                    if (!previous.hidden() && EicasLayout.collides(widget, previous)) {
                        widget = widget.withHidden(true);
                        break;
                    }
                }
            }
            widgets.add(widget);
        }
        return new Page(clean(tag.getString("Name"), MAX_PAGE_NAME), widgets);
    }

    private static Widget loadWidget(CompoundTag tag, Limits limits) {
        String type = tag.getString("Type");
        if (type.isEmpty()) return null;
        EicasWidgetType kind = EicasWidgetType.byId(type);
        int w = tag.getInt("W"), h = tag.getInt("H");
        if (kind != null) {
            w = Math.max(w, kind.minW());
            h = Math.max(h, kind.minH());
        }
        int x = tag.getInt("X"), y = tag.getInt("Y");
        int maxSlots = limits.maxSlots();
        if (x < 0 || y < 0 || w < 1 || h < 1 || x + w > maxSlots || y + h > maxSlots) return null;
        int maxSources = kind == null ? EicasWidgetType.BAR_GROUP.maxSources() : kind.maxSources();
        List<String> sources = new ArrayList<>();
        ListTag keys = tag.getList("Sources", Tag.TAG_STRING);
        for (int index = 0; index < keys.size() && sources.size() < maxSources; index++) {
            String key = keys.getString(index);
            if (!key.isEmpty() && GaugeModuleLogic.validKey(key)) sources.add(key);
        }
        List<String> subLabels = new ArrayList<>();
        ListTag subs = tag.getList("SubLabels", Tag.TAG_STRING);
        for (int index = 0; index < subs.size() && subLabels.size() < EicasWidgetType.BAR_GROUP.maxSources(); index++) {
            subLabels.add(clean(subs.getString(index), MAX_SUB_LABEL));
        }
        String unit = clean(tag.getString("Unit"), MAX_UNIT);
        int storedScale = tag.getInt("Scale");
        int scale = storedScale <= 0 ? SCALE_AUTO : Math.clamp(storedScale, SCALE_MIN, SCALE_MAX);
        return new Widget(type, x, y, w, h, sources, clean(tag.getString("Label"), MAX_LABEL), unit,
                Math.clamp(tag.getInt("Decimals"), 0, MAX_DECIMALS),
                !tag.contains("Vertical") || tag.getBoolean("Vertical"), EicasRanges.load(tag.getCompound("Ranges")),
                tag.getBoolean("Gpws"), clean(tag.getString("Text"), MAX_TEXT), subLabels,
                kind == null || tag.getBoolean("Hidden"), scale);
    }

    /** Control characters and the section sign removed, trimmed, at most {@code max} characters. */
    public static String clean(String text, int max) {
        if (text == null) return "";
        StringBuilder clean = new StringBuilder();
        for (char character : text.toCharArray()) {
            if (character >= ' ' && character != 127 && character != '§') clean.append(character);
        }
        String result = clean.toString().trim();
        return result.length() > max ? result.substring(0, max).trim() : result;
    }
}
