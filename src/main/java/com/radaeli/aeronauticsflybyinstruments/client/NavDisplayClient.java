package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.NavDisplayPayload;
import com.radaeli.aeronauticsflybyinstruments.network.NavDisplayScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client side of the Navigation Display: keeps the feed the server sends for each module in range, hands the renderer
 * a smoothed state to draw, and opens the configuration screen.
 */
public final class NavDisplayClient {
    /** A feed neither updated nor drawn for this long is forgotten. */
    private static final long FORGET_NANOS = 60_000_000_000L;

    private record Key(long position, int column, int row) {}

    private static final class Entry {
        final NavDisplayLiveFeed feed = new NavDisplayLiveFeed();
        final NavTerrainClient terrain = new NavTerrainClient();
        boolean terrainOn;
        NavDisplayFeed.TerrainSource terrainSource = NavDisplayFeed.TerrainSource.NONE;
        NavDisplayFeed.TerrainAlert terrainAlert = NavDisplayFeed.TerrainAlert.NONE;
        long touched;
    }

    private static final Map<Key, Entry> FEEDS = new HashMap<>();

    private NavDisplayClient() {}

    public static void accept(NavDisplayPayload payload) {
        long now = System.nanoTime();
        FEEDS.values().removeIf(entry -> now - entry.touched > FORGET_NANOS);
        Entry entry = FEEDS.computeIfAbsent(new Key(payload.position().asLong(), payload.column(), payload.row()),
                ignored -> new Entry());
        entry.touched = now;
        entry.terrainOn = payload.terrainOn();
        entry.terrainSource = payload.terrainSource();
        entry.terrainAlert = payload.terrainAlert();
        entry.feed.accept(status(payload.status()), mode(payload.mode()), payload.northUp(), payload.range(),
                payload.cdiScale(), payload.heading(), waypoints(payload.waypoints()), payload.course(),
                payload.crossTrack(), payload.groundSpeed(), payload.eta());
    }

    /** The state to draw for the module at this origin cell of the table, or the HDG flag without a feed. */
    static NavDisplayState state(BlockPos table, int column, int row) {
        Entry entry = FEEDS.get(new Key(table.asLong(), column, row));
        if (entry == null) return NavDisplayState.NO_DATA;
        long now = System.nanoTime();
        double seconds = entry.touched == 0 ? 0 : (now - entry.touched) / 1.0e9;
        entry.touched = now;
        NavDisplayState state = entry.feed.advance(seconds);
        if (state.status() != NavDisplayState.Status.OK) return state;
        boolean alert = entry.terrainAlert != NavDisplayFeed.TerrainAlert.NONE;
        boolean available = entry.terrainSource != NavDisplayFeed.TerrainSource.NONE;
        // The terrain pop-up: an alert brings up the close heading-up map with the terrain, whatever was set.
        if (alert && available) state = state.poppedUp(NavDisplayData.TERRAIN_POP_UP_RANGE);
        boolean draw = available && (entry.terrainOn || alert) && state.mode() == NavDisplayState.Mode.ARC;
        if (!draw) {
            entry.terrain.forget();
            return state;
        }
        return state.withTerrain(entry.terrain.view(table, state.rangeBlocks(),
                entry.terrainSource == NavDisplayFeed.TerrainSource.ADVANCED, alert, now));
    }

    static NavDisplayState.Status status(int ordinal) {
        var values = NavDisplayFeed.Status.values();
        if (ordinal < 0 || ordinal >= values.length) return NavDisplayState.Status.NO_DATA;
        return values[ordinal] == NavDisplayFeed.Status.OK ? NavDisplayState.Status.OK : NavDisplayState.Status.NO_DATA;
    }

    static NavDisplayState.Mode mode(int ordinal) {
        var values = NavDisplayData.Mode.values();
        if (ordinal < 0 || ordinal >= values.length) return NavDisplayState.Mode.ROSE;
        return values[ordinal] == NavDisplayData.Mode.ARC ? NavDisplayState.Mode.ARC : NavDisplayState.Mode.ROSE;
    }

    static List<NavDisplayState.Waypoint> waypoints(List<NavDisplayPayload.Waypoint> waypoints) {
        return waypoints.stream().map(waypoint -> new NavDisplayState.Waypoint(waypoint.name(), waypoint.bearing(),
                waypoint.distance(), waypoint.active())).toList();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FEEDS.values().forEach(entry -> entry.terrain.forget());
        FEEDS.clear();
    }

    public static void openOrUpdate(NavDisplayScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof NavDisplayScreen open && open.isFor(payload)) {
            open.accept(payload);
        } else if (minecraft.screen instanceof ModuleVariantPickerScreen picker
                && picker.parentScreen() instanceof NavDisplayScreen open && open.isFor(payload)) {
            // The server answers a pick of the model picker with the module's fresh state.
            open.accept(payload);
        } else {
            minecraft.setScreen(new NavDisplayScreen(payload));
        }
    }
}
