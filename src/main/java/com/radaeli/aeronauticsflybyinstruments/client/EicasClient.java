package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.EicasActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.EicasEditPayload;
import com.radaeli.aeronauticsflybyinstruments.network.EicasEditResultPayload;
import com.radaeli.aeronauticsflybyinstruments.network.EicasLayoutPayload;
import com.radaeli.aeronauticsflybyinstruments.network.EicasLayoutRequestPayload;
import com.radaeli.aeronauticsflybyinstruments.network.EicasReadingsPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Client side of the EICAS screens (docs/eicas-plan.md §6.3): keeps, per (table, master cell), the layout and the
 * last readings the server sent, asks for the layout when the revision the table's update tag announces is not the one
 * held, and hands the renderer an {@link EicasView}. Entries nobody draws for a minute are forgotten (a chunk that
 * unloaded stops drawing), and all of them on logout.
 *
 * <p>Contract with the renderer: {@link #view} returns null while there is nothing to show (no layout yet, or the
 * master has none): draw the dark lens.
 */
public final class EicasClient {
    private static final long FORGET_NANOS = 60_000_000_000L;
    private static final long REQUEST_NANOS = 1_000_000_000L;

    private record Key(long table, int column, int row) {}

    private static final class Entry {
        EicasScreenData layout;
        EicasReadingsPayload readings;
        long touched = System.nanoTime();
        long requested = Long.MIN_VALUE;
        EicasView view;
        EicasScreenData viewLayout;
        EicasReadingsPayload viewReadings;
    }

    /** The answer to an edit, for the editor screen. */
    public record EditResult(BlockPos position, int column, int row, boolean accepted, String reason,
                             EicasScreenData layout) {}

    private static final Map<Key, Entry> SCREENS = new HashMap<>();
    private static final List<Consumer<EditResult>> EDIT_LISTENERS = new CopyOnWriteArrayList<>();

    private EicasClient() {}

    // ---- from the server ---------------------------------------------------------------------------------------

    public static void accept(EicasReadingsPayload payload) {
        forgetOld();
        var entry = SCREENS.computeIfAbsent(new Key(payload.position().asLong(), payload.column(), payload.row()),
                ignored -> new Entry());
        entry.readings = payload;
        if (entry.layout == null || entry.layout.revision() != payload.revision()) {
            request(entry, payload.position(), payload.column(), payload.row());
        }
    }

    public static void accept(EicasLayoutPayload payload) {
        var entry = SCREENS.computeIfAbsent(new Key(payload.position().asLong(), payload.column(), payload.row()),
                ignored -> new Entry());
        entry.layout = payload.layout();
    }

    public static void accept(EicasEditResultPayload payload) {
        if (payload.accepted()) {
            var entry = SCREENS.computeIfAbsent(new Key(payload.position().asLong(), payload.column(), payload.row()),
                    ignored -> new Entry());
            entry.layout = payload.layout();
        }
        var result = new EditResult(payload.position(), payload.column(), payload.row(), payload.accepted(),
                payload.reason(), payload.layout());
        for (var listener : EDIT_LISTENERS) listener.accept(result);
    }

    /**
     * Subscribes to the answers to {@link #sendEdit}: the accepted layout, or the reason it was refused (with the
     * layout the server still holds). Returns what unsubscribes (call it when the screen closes).
     */
    public static Runnable onEditResult(Consumer<EditResult> listener) {
        EDIT_LISTENERS.add(listener);
        return () -> EDIT_LISTENERS.remove(listener);
    }

    private static void request(Entry entry, BlockPos table, int column, int row) {
        long now = System.nanoTime();
        if (entry.requested != Long.MIN_VALUE && now - entry.requested < REQUEST_NANOS) return;
        entry.requested = now;
        int held = entry.layout == null ? -1 : entry.layout.revision();
        PacketDistributor.sendToServer(new EicasLayoutRequestPayload(table, column, row, held));
    }

    private static void forgetOld() {
        long now = System.nanoTime();
        SCREENS.values().removeIf(entry -> now - entry.touched > FORGET_NANOS);
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SCREENS.clear();
    }

    // ---- for the renderer --------------------------------------------------------------------------------------

    /**
     * What the screen mastered at this origin cell of the table shows now, or null without a layout (the master has
     * none, or it is on its way). With a layout but readings of another revision, the layout alone shows.
     */
    static EicasView view(BlockPos tablePos, int column, int row) {
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockEntity(tablePos) instanceof ModularTableBlockEntity table)) return null;
        var key = new Key(tablePos.asLong(), column, row);
        int revision = table.eicasRevision(column, row);
        if (revision < 0) {
            SCREENS.remove(key);
            return null;
        }
        var entry = SCREENS.computeIfAbsent(key, ignored -> new Entry());
        entry.touched = System.nanoTime();
        if (entry.layout == null || entry.layout.revision() != revision) request(entry, tablePos, column, row);
        if (entry.layout == null) return null;
        if (entry.view == null || entry.viewLayout != entry.layout || entry.viewReadings != entry.readings) {
            entry.view = build(entry.layout, entry.readings);
            entry.viewLayout = entry.layout;
            entry.viewReadings = entry.readings;
        }
        return entry.view;
    }

    /** The view of a layout with readings; the readings count only when they belong to this revision. */
    static EicasView build(EicasScreenData layout, EicasReadingsPayload readings) {
        if (readings == null || readings.revision() != layout.revision()) return EicasView.waiting(layout);
        int page = Math.max(0, Math.min(layout.pages().size() - 1, readings.activePage()));
        return new EicasView(layout, page, readings.readings(), readings.computer(), lines(readings.cas()),
                lines(readings.gpws()));
    }

    private static List<EicasDisplayLayout.CasLine> lines(
            List<com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling.CasMessage> messages) {
        return messages.stream().map(message -> new EicasDisplayLayout.CasLine(message.text(), message.severity(),
                message.acknowledged())).toList();
    }

    // ---- to the server -----------------------------------------------------------------------------------------

    public static void sendAction(BlockPos table, int column, int row, EicasActionPayload.Action action, int value) {
        PacketDistributor.sendToServer(new EicasActionPayload(table, column, row, action, value));
    }

    public static void sendPage(BlockPos table, int column, int row, int page) {
        sendAction(table, column, row, EicasActionPayload.Action.PAGE, page);
    }

    public static void sendAutoPage(BlockPos table, int column, int row, boolean enabled) {
        sendAction(table, column, row, EicasActionPayload.Action.AUTO_PAGE, enabled ? 1 : 0);
    }

    public static void sendMode(BlockPos table, int column, int row, EicasScreenData.DisplayMode mode) {
        sendAction(table, column, row, EicasActionPayload.Action.MODE, mode.ordinal());
    }

    /** "Apply" of the editor; the answer comes to the {@link #onEditResult} listeners. */
    public static void sendEdit(BlockPos table, int column, int row, UUID token, EicasScreenData layout) {
        PacketDistributor.sendToServer(new EicasEditPayload(table, column, row, token, layout));
    }

    // ---- header click ------------------------------------------------------------------------------------------

    /**
     * R-Click on a tile of a screen: on the header tabs it picks the page; on the page indicator of a screen too low
     * for tabs it goes to the next page. Anywhere else nothing happens.
     */
    public static void onClick(ModularTableBlockEntity table, TablePanel.Placed hit, BlockHitResult click) {
        var panel = TablePanel.of(table);
        var tile = panel.toPanel(table, hit);
        var screen = EicasPanel.screenAt(panel, tile.column(), tile.row()).orElse(null);
        if (screen == null) return;
        var master = screen.master();
        var view = view(screen.owner().getBlockPos(), master.column(), master.row());
        if (view == null) return;
        var slots = screen.slots();
        var content = view.content(slots.width(), slots.height());
        int quarterTurns = screen.quarterTurns();
        var local = TableInteraction.panelPoint(table, click.getLocation());
        double cells = PanelGrid.SIZE;
        double right = (panel.originColumn(table) + local.x * cells) - screen.column();
        double down = (panel.originRow(table) + local.z * cells) - screen.row();
        var lens = lensPoint(screen.width(), screen.height(), quarterTurns, right, down);
        int tab = EicasDisplayLayout.tabAt(lens.frame(), content.header(), lens.x(), lens.y());
        if (tab >= 0) {
            sendPage(screen.owner().getBlockPos(), master.column(), master.row(), tab);
            return;
        }
        var header = content.header();
        if (header.pages().size() >= 2 && !EicasDisplayLayout.showsTabs(lens.frame(), header)
                && lens.x() > lens.frame().width() - 22 && lens.y() < 9) {
            sendPage(screen.owner().getBlockPos(), master.column(), master.row(),
                    (header.active() + 1) % header.pages().size());
        }
    }

    /** A click on a screen turned into a point of its lens. */
    record Lens(EicasDisplayLayout.Frame frame, float x, float y) {}

    /**
     * Where a point of the screen's face falls on its lens, in the DP of {@link EicasDisplayLayout} (top-left origin,
     * y down) after the screen's rotation. The point is {@code right} cells from the screen's left edge and
     * {@code down} cells from its top edge, in the panel frame.
     */
    static Lens lensPoint(int cellsW, int cellsH, int quarterTurns, double right, double down) {
        float unitsPerCell = 16f / 3;
        float cx = EicasFrameMesh.carcass(cellsW), cz = EicasFrameMesh.carcass(cellsH);
        float[] lens = EicasFrameMesh.lens(cellsW, cellsH);
        // Carcass-local model units, as the renderer lays the carcass in the centre of the cell rectangle.
        double x = right * unitsPerCell - (cellsW * unitsPerCell - cx) / 2;
        double z = down * unitsPerCell - (cellsH * unitsPerCell - cz) / 2;
        double dx = x - (lens[0] + lens[2]) / 2, dz = z - (lens[1] + lens[3]) / 2;
        // The display is turned about its centre by 90 degrees per quarter (a Y rotation): undo it.
        int q = Math.floorMod(quarterTurns, 4);
        int cos = q == 0 ? 1 : q == 2 ? -1 : 0, sin = q == 1 ? 1 : q == 3 ? -1 : 0;
        double ux = dx * cos - dz * sin, uz = dx * sin + dz * cos;
        boolean sideways = (q & 1) == 1;
        float lw = lens[2] - lens[0], lh = lens[3] - lens[1];
        var frame = EicasDisplayLayout.Frame.ofUnits(sideways ? lh : lw, sideways ? lw : lh);
        return new Lens(frame, (float) (frame.width() / 2 + ux * EicasDisplayLayout.DP_PER_UNIT),
                (float) (frame.height() / 2 + uz * EicasDisplayLayout.DP_PER_UNIT));
    }
}
