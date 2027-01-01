package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.AltitudeDisplayPayload;
import com.radaeli.aeronauticsflybyinstruments.network.AltitudeModuleScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeAlert;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleFeed;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Client side of the Altimeter Module and the Vertical Speed Indicator: keeps the feed the server sends for each module
 * in range, hands the renderer a smoothed state to draw (like {@link NavDisplayClient}) and opens the configuration
 * screen.
 *
 * <p>Contract with the renderer: {@link #state(BlockPos, int, int)} never returns null and returns
 * {@link AltitudeDisplayState#NO_DATA} without a feed.
 */
public final class AltitudeDisplayClient {
    /** A feed neither updated nor drawn for this long is forgotten. */
    private static final long FORGET_NANOS = 60_000_000_000L;

    private record Key(long position, int column, int row) {}

    private static final class Entry {
        final AltitudeLiveFeed feed = new AltitudeLiveFeed();
        long touched;
    }

    private static final Map<Key, Entry> FEEDS = new HashMap<>();

    private AltitudeDisplayClient() {}

    public static void accept(AltitudeDisplayPayload payload) {
        long now = System.nanoTime();
        FEEDS.values().removeIf(entry -> now - entry.touched > FORGET_NANOS);
        Entry entry = FEEDS.computeIfAbsent(new Key(payload.position().asLong(), payload.column(), payload.row()),
                ignored -> new Entry());
        entry.touched = now;
        entry.feed.accept(status(payload.status()), reference(payload.reference()), unit(payload.unit()),
                alert(payload.alert()), payload.selectedAltitude(), payload.altitude(), payload.verticalSpeed());
    }

    /** The state to draw for the module at this origin cell of the table, or NO_DATA without a feed. */
    static AltitudeDisplayState state(BlockPos table, int column, int row) {
        Entry entry = FEEDS.get(new Key(table.asLong(), column, row));
        if (entry == null) return AltitudeDisplayState.NO_DATA;
        long now = System.nanoTime();
        double seconds = entry.touched == 0 ? 0 : (now - entry.touched) / 1.0e9;
        entry.touched = now;
        return entry.feed.advance(seconds);
    }

    static AltitudeDisplayState.Status status(int ordinal) {
        return AltitudeModuleFeed.Status.of(ordinal) == AltitudeModuleFeed.Status.OK
                ? AltitudeDisplayState.Status.OK : AltitudeDisplayState.Status.NO_DATA;
    }

    static AltitudeDisplayState.Reference reference(int ordinal) {
        var values = AltitudeModuleData.Reference.values();
        if (ordinal < 0 || ordinal >= values.length) return AltitudeDisplayState.Reference.SEA;
        return switch (values[ordinal]) {
            case SEA -> AltitudeDisplayState.Reference.SEA;
            case FIELD -> AltitudeDisplayState.Reference.FIELD;
            case RAW -> AltitudeDisplayState.Reference.RAW;
            case AGL -> AltitudeDisplayState.Reference.AGL;
        };
    }

    static AltitudeDisplayState.Alert alert(int ordinal) {
        return switch (AltitudeAlert.Phase.of(ordinal)) {
            case OFF -> AltitudeDisplayState.Alert.OFF;
            case APPROACHING -> AltitudeDisplayState.Alert.APPROACHING;
            case DEVIATION -> AltitudeDisplayState.Alert.DEVIATION;
        };
    }

    static AltitudeDisplayState.Unit unit(int ordinal) {
        var values = AltitudeModuleData.Unit.values();
        if (ordinal < 0 || ordinal >= values.length) return AltitudeDisplayState.Unit.BLOCKS_PER_SECOND;
        return values[ordinal] == AltitudeModuleData.Unit.BLOCKS_PER_MINUTE
                ? AltitudeDisplayState.Unit.BLOCKS_PER_MINUTE : AltitudeDisplayState.Unit.BLOCKS_PER_SECOND;
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FEEDS.clear();
    }

    /** Opens the module's screen, or hands the open one the fresh state. */
    public static void openOrUpdate(AltitudeModuleScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof AltitudeModuleScreen open && open.isFor(payload)) {
            open.accept(payload);
        } else if (minecraft.screen instanceof ModuleVariantPickerScreen picker
                && picker.parentScreen() instanceof AltitudeModuleScreen open && open.isFor(payload)) {
            // The server answers a pick of the model picker with the module's fresh state.
            open.accept(payload);
        } else {
            minecraft.setScreen(new AltitudeModuleScreen(payload));
        }
    }
}
