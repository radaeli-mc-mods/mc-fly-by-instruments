package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasFusion;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLayout;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The EICAS screens of a joined panel (docs/eicas-plan.md §3): the fusion of its tiles, cached per panel, and the
 * hand-over of layouts when a master changes. The same function runs on the server and the client, so neither one
 * sends the fusion to the other.
 */
public final class EicasPanel {
    private EicasPanel() {}

    /**
     * A fused screen of the panel, in the panel frame.
     *
     * @param fusion the rectangle, from the top-left cell
     * @param owner  the table that holds the master tile (and so the layout)
     * @param master the master tile, in the frame of {@code owner}
     */
    public record Screen(EicasFusion.Screen fusion, ModularTableBlockEntity owner, PanelGrid.Module master) {
        public int column() { return fusion.column(); }
        public int row() { return fusion.row(); }
        public int width() { return fusion.width(); }
        public int height() { return fusion.height(); }
        public String variant() { return fusion.variant(); }

        /** Key of the master cell in {@code owner}'s data. */
        public int cell() { return ModularTableBlockEntity.cellKey(master.column(), master.row()); }

        /** Whether this panel-frame cell belongs to the screen. */
        public boolean contains(int column, int row) { return fusion.contains(column, row); }

        /** Quarter turns of the display, as every viewer works them out. */
        public int quarterTurns() {
            return EicasPanel.quarterTurns(owner.getBlockState().getValue(ModularTableBaseBlock.FACING), master);
        }

        /** Slot grid after the screen's rotation. */
        public EicasLayout.Slots slots() { return EicasLayout.slots(width(), height(), quarterTurns()); }
    }

    /** A screen the table mastered at the last reflow, in its own frame (not saved). */
    record Mastered(int column, int row, int width, int height, String variant) {}

    /** The fusion of a panel at a version of the world and of its tiles. */
    record Cache(int version, long signature, List<Screen> screens) {
        boolean matches(int version, long signature) {
            return this.version == version && this.signature == signature;
        }
    }

    /**
     * Quarter turns (0..3) of a screen's display: the master's module turn on this table (the view on floor tables
     * plus the turns), rounded to 90 degrees. Same value as {@code EicasScreenRenderer.quarterTurns}.
     */
    public static int quarterTurns(Direction facing, PanelGrid.Module master) {
        return Math.floorMod((int) Math.round(PanelCoordinates.moduleTurn(facing, master) / 90.0), 4);
    }

    /** Most cells along a side of one screen ({@code eicasMaxScreenCells}); the default before the config loads. */
    public static int maxCells() {
        try {
            return ModConfig.EICAS_MAX_SCREEN_CELLS.get();
        } catch (IllegalStateException | NullPointerException notLoaded) {
            return EicasScreenData.Limits.DEFAULT.maxScreenCells();
        }
    }

    /** The server limits ({@code ModConfig}), or the defaults before the config loads. */
    public static EicasScreenData.Limits limits() {
        try {
            return EicasScreenData.Limits.fromConfig();
        } catch (IllegalStateException | NullPointerException notLoaded) {
            return EicasScreenData.Limits.DEFAULT;
        }
    }

    // ---- fusion ------------------------------------------------------------------------------------------------

    /**
     * Version of the panel's tiles: changes whenever a table of the panel changes a module, and (with the world
     * version in {@link Cache}) whenever the panel itself changes.
     */
    static long signature(TablePanel panel) {
        long signature = 17;
        for (var member : panel.members()) signature = signature * 31 + member.moduleRevision();
        return signature * 31 + panel.members().size();
    }

    /** Every screen of the panel, ordered by (row, column) of the master. Cached on the panel's leader. */
    public static List<Screen> of(TablePanel panel) {
        var leader = panel.leader();
        Level level = leader.getLevel();
        int version = level == null ? -1 : TablePanel.version(level);
        long signature = signature(panel);
        var cached = leader.eicasCache;
        if (level != null && cached != null && cached.matches(version, signature)) return cached.screens();
        var screens = fuse(panel);
        if (level != null) leader.eicasCache = new Cache(version, signature, screens);
        return screens;
    }

    private static List<Screen> fuse(TablePanel panel) {
        List<EicasFusion.Cell> cells = new ArrayList<>();
        Map<Long, TablePanel.Placed> tiles = new HashMap<>();
        for (var placed : panel.modules()) {
            if (!PanelCoordinates.isEicasTile(placed.module().type())) continue;
            cells.add(new EicasFusion.Cell(placed.column(), placed.row(), placed.module().variant()));
            tiles.put(key(placed.column(), placed.row()), placed);
        }
        List<Screen> screens = new ArrayList<>();
        for (var fused : EicasFusion.fuse(cells, maxCells())) {
            var master = tiles.get(key(fused.column(), fused.row()));
            if (master != null) screens.add(new Screen(fused, master.owner(), master.module()));
        }
        return List.copyOf(screens);
    }

    private static long key(int column, int row) {
        return ((long) column << 32) | (row & 0xffffffffL);
    }

    /** The screen covering a panel-frame cell. */
    public static Optional<Screen> screenAt(TablePanel panel, int column, int row) {
        for (var screen : of(panel)) if (screen.contains(column, row)) return Optional.of(screen);
        return Optional.empty();
    }

    /** The screens whose master tile sits in {@code table}. */
    public static List<Screen> mastered(TablePanel panel, ModularTableBlockEntity table) {
        return of(panel).stream().filter(screen -> screen.owner() == table).toList();
    }

    /** The screen mastered by the tile at this cell of {@code table}, if it is one's master now. */
    public static Optional<Screen> masteredAt(TablePanel panel, ModularTableBlockEntity table, int column, int row) {
        return mastered(panel, table).stream()
                .filter(screen -> screen.master().column() == column && screen.master().row() == row).findFirst();
    }

    /** Turns the screen covering this panel-frame cell: its master tile one quarter (Wrench, Sneak + R-Click). */
    public static boolean turn(TablePanel panel, int column, int row) {
        var screen = screenAt(panel, column, row).orElse(null);
        return screen != null && screen.owner().turnEicasMaster(screen.master().column(), screen.master().row());
    }

    /**
     * After an EICAS tile was placed at this cell of {@code table} (and the panel reflowed): when it belongs to a fused
     * screen of more than one cell, points the screen's master tile (which may sit in another table) the way
     * {@code view} faces, with no extra turns. A 1x1 screen is left as placed. True when a master was set.
     */
    public static boolean faceScreenOf(ModularTableBlockEntity table, int column, int row, Direction view) {
        var panel = TablePanel.of(table);
        var screen = screenAt(panel, panel.originColumn(table) + column, panel.originRow(table) + row).orElse(null);
        if (screen == null || !spansSeveralCells(screen.width(), screen.height())) return false;
        return screen.owner().faceEicasMaster(screen.master().column(), screen.master().row(), view);
    }

    /** Whether a screen of this size is a fusion of tiles (the placement rule only applies to those). */
    public static boolean spansSeveralCells(int width, int height) { return width * height > 1; }

    // ---- reflow ------------------------------------------------------------------------------------------------

    /**
     * Runs on the panel's leader every tick: when the panel or its tiles changed since the last time, hands layouts
     * to the masters that have none ({@link #reflow}).
     */
    public static void tick(TablePanel panel) {
        var leader = panel.leader();
        Level level = leader.getLevel();
        long marker = (level == null ? -1L : TablePanel.version(level)) * 1_000_003L + signature(panel);
        if (leader.eicasReflowMarker == marker) return;
        leader.eicasReflowMarker = marker;
        reflow(panel);
    }

    /**
     * After tiles were placed, removed or turned, or tables joined or split: for each screen whose master has no
     * layout, copies the layout of the old screen it shares the most cells with ({@link EicasFusion#diff}), with the
     * {@code stress:}/{@code speed:} keys moved to the new master's table. Nothing is deleted: layouts of masters
     * that stopped being one stay dormant in their tiles.
     */
    public static void reflow(TablePanel panel) {
        var after = of(panel);
        List<EicasFusion.Screen> before = new ArrayList<>();
        Map<EicasFusion.Screen, ModularTableBlockEntity> beforeOwner = new HashMap<>();
        for (var member : panel.members()) {
            int originColumn = panel.originColumn(member), originRow = panel.originRow(member);
            for (var old : member.eicasMastered()) {
                var screen = new EicasFusion.Screen(originColumn + old.column(), originRow + old.row(), old.width(),
                        old.height(), old.variant());
                before.add(screen);
                beforeOwner.put(screen, member);
            }
        }
        Map<EicasFusion.Screen, Screen> byFusion = new HashMap<>();
        for (var screen : after) byFusion.put(screen.fusion(), screen);
        var inherited = EicasFusion.diff(before, after.stream().map(Screen::fusion).toList(),
                screen -> hasLayout(panel, screen));
        for (var inheritance : inherited) {
            var target = byFusion.get(inheritance.target());
            var sourceOwner = beforeOwner.get(inheritance.source());
            if (target == null || sourceOwner == null) continue;
            int column = inheritance.source().column() - panel.originColumn(sourceOwner);
            int row = inheritance.source().row() - panel.originRow(sourceOwner);
            var data = sourceOwner.eicasData(ModularTableBlockEntity.cellKey(column, row));
            if (data == null) continue;
            var from = sourceOwner.getBlockPos();
            var to = target.owner().getBlockPos();
            var moved = data.rebased(from.getX() - to.getX(), from.getY() - to.getY(), from.getZ() - to.getZ());
            target.owner().storeEicasData(target.cell(), moved.withRevision(freshRevision(panel.leader().getLevel())));
        }
        for (var member : panel.members()) {
            List<Mastered> now = new ArrayList<>();
            for (var screen : after) {
                if (screen.owner() == member) {
                    now.add(new Mastered(screen.master().column(), screen.master().row(), screen.width(),
                            screen.height(), screen.variant()));
                }
            }
            member.setEicasMastered(now);
        }
    }

    /** Whether the tile that is (or was) the master of the screen holds a layout worth handing over. */
    private static boolean hasLayout(TablePanel panel, EicasFusion.Screen screen) {
        var placed = panel.at(screen.column(), screen.row()).orElse(null);
        if (placed == null || !PanelCoordinates.isEicasTile(placed.module().type())
                || placed.column() != screen.column() || placed.row() != screen.row()) return false;
        var data = placed.owner().eicasData(ModularTableBlockEntity.cellKey(placed.module().column(),
                placed.module().row()));
        return data != null && data.hasContent();
    }

    /**
     * The revision of a layout that starts a new lineage (inherited, adopted from an item): unlike the +1 of an edit
     * it does not follow the revision a client may still hold for the cell, so it differs from it in practice.
     */
    public static int freshRevision(Level level) {
        long time = level == null ? 1 : level.getGameTime();
        return (int) (((time + 1) * 2_654_435_761L >>> 7) & 0x3fff_ffff) | 1;
    }
}
