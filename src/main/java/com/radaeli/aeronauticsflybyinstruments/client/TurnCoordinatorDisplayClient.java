package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.TurnCoordinatorDisplayPayload;
import com.radaeli.aeronauticsflybyinstruments.network.TurnCoordinatorScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorFeed;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Client side of the Turn Coordinator: keeps the feed the server sends for each module in range, hands the renderer a
 * smoothed state to draw (like {@link AltitudeDisplayClient}) and opens the configuration screen.
 *
 * <p>Contract with the renderer: {@link #state(BlockPos, int, int)} never returns null and returns
 * {@link TurnCoordinatorDisplayState#NO_DATA} without a feed.
 */
public final class TurnCoordinatorDisplayClient {
    /** A feed neither updated nor drawn for this long is forgotten. */
    private static final long FORGET_NANOS = 60_000_000_000L;

    private record Key(long position, int column, int row) {}

    private static final class Entry {
        final TurnLiveFeed feed = new TurnLiveFeed();
        long touched;
    }

    private static final Map<Key, Entry> FEEDS = new HashMap<>();

    private TurnCoordinatorDisplayClient() {}

    public static void accept(TurnCoordinatorDisplayPayload payload) {
        long now = System.nanoTime();
        FEEDS.values().removeIf(entry -> now - entry.touched > FORGET_NANOS);
        Entry entry = FEEDS.computeIfAbsent(new Key(payload.position().asLong(), payload.column(), payload.row()),
                ignored -> new Entry());
        entry.touched = now;
        entry.feed.accept(status(payload.status()), payload.turnRate(), payload.slip(), payload.standardRate());
    }

    /** The state to draw for the module at this origin cell of the table, or NO_DATA without a feed. */
    static TurnCoordinatorDisplayState state(BlockPos table, int column, int row) {
        Entry entry = FEEDS.get(new Key(table.asLong(), column, row));
        if (entry == null) return TurnCoordinatorDisplayState.NO_DATA;
        long now = System.nanoTime();
        double seconds = entry.touched == 0 ? 0 : (now - entry.touched) / 1.0e9;
        entry.touched = now;
        return entry.feed.advance(seconds);
    }

    static TurnCoordinatorDisplayState.Status status(int ordinal) {
        return switch (TurnCoordinatorFeed.Status.of(ordinal)) {
            case OK -> TurnCoordinatorDisplayState.Status.OK;
            case DEGRADED -> TurnCoordinatorDisplayState.Status.DEGRADED;
            case NO_DATA -> TurnCoordinatorDisplayState.Status.NO_DATA;
        };
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FEEDS.clear();
    }

    /** Opens the module's screen, or hands the open one the fresh state. */
    public static void openOrUpdate(TurnCoordinatorScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof TurnCoordinatorScreen open && open.isFor(payload)) {
            open.accept(payload);
        } else if (minecraft.screen instanceof ModuleVariantPickerScreen picker
                && picker.parentScreen() instanceof TurnCoordinatorScreen open && open.isFor(payload)) {
            // The server answers a pick of the model picker with the module's fresh state.
            open.accept(payload);
        } else {
            minecraft.setScreen(new TurnCoordinatorScreen(payload));
        }
    }
}
