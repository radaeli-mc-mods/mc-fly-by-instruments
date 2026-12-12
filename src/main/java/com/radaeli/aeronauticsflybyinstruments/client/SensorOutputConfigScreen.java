package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.avionics.ScannerSide;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.network.ApplySensorOutputConfigPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SensorOutputScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig.Channel;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputLogic;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Redstone output of the Radar Altimeter and both Terrain Scanners, in the mod's screen language
 * (visual guide §12): steppers for the side of the aircraft a scanner looks at, the aperture and
 * each channel's range, and the two Link frequency slots of each channel, filled from the inventory
 * beside the panel. Every change applies immediately.
 */
public final class SensorOutputConfigScreen extends HudScreen {
    static final String GUI = "gui.aeronautics_fly_by_instruments.sensor_output.";
    private static final String BLOCK = "block.aeronautics_fly_by_instruments.";
    private static final int WIDTH = 220;
    private static final int APERTURE_STEP = 5;

    private final BlockPos position;
    private final String kind;
    private final int maxRange;
    private final SensorOutputConfig config;
    private final Consumer<ApplySensorOutputConfigPayload> sender;
    private int angle;
    /** Empty for the altimeter, which has no side. */
    private String side;

    public SensorOutputConfigScreen(SensorOutputScreenPayload payload) {
        this(payload.position(), payload.kind(), payload.openingAngle(), payload.side(), payload.config(),
                payload.kind().equals("altimeter") ? ModConfig.RADAR_ALTIMETER_MAX_RANGE.get()
                        : ModConfig.TERRAIN_SCANNER_MAX_RANGE.get(),
                PacketDistributor::sendToServer);
    }

    SensorOutputConfigScreen(BlockPos position, String kind, int angle, String side, SensorOutputConfig config,
                             int maxRange, Consumer<ApplySensorOutputConfigPayload> sender) {
        super(Component.translatable(GUI + "title"));
        this.position = position.immutable();
        this.kind = kind;
        this.angle = angle;
        this.side = kind.equals("altimeter") ? "" : ScannerSide.parse(side).orElse(ScannerSide.UNSET).id();
        this.config = config.copy();
        this.maxRange = maxRange;
        this.sender = sender;
    }

    static String blockKey(String kind) {
        return BLOCK + (kind.equals("altimeter") ? "radar_altimeter"
                : kind.equals("advanced") ? "terrain_scanner_advanced" : "terrain_scanner");
    }

    boolean advanced() { return kind.equals("advanced"); }
    int angle() { return angle; }
    String side() { return side; }

    /** Tells the Avionics Computer which side of the aircraft this scanner looks at. */
    void chooseSide(ScannerSide chosen) {
        if (side.isEmpty() || chosen == ScannerSide.UNSET || chosen.id().equals(side)) return;
        side = chosen.id();
        apply();
    }
    SensorOutputConfig config() { return config.copy(); }

    /** Channels in screen order: the altimeter's altitude, or the scanner's front then sides. */
    List<Channel> channels() {
        List<Channel> result = new ArrayList<>();
        for (Channel channel : Channel.values()) {
            if (config.range(channel) != null) result.add(channel);
        }
        return result;
    }

    @Override
    protected HudPanel build() {
        var palette = HudPanel.palette();
        config.selectAutomaticMode();
        boolean link = config.mode() == SensorOutputConfig.Mode.LINK;
        HudPanel panel = new HudPanel(WIDTH)
                .header(tr(blockKey(kind)), tr(GUI + (link ? "status.link" : "status.faces")));
        if (!side.isEmpty()) {
            if (side.equals(ScannerSide.UNSET.id())) {
                panel.accent(palette.warning()).highlight(tr(GUI + "side_unset"), palette.warning());
            }
            panel.section(tr(GUI + "scan"));
            panel.stepper(tr(GUI + "side"), tr(GUI + "side." + side), () -> stepSide(-1), () -> stepSide(1));
            panel.tooltip(tr(GUI + "side_tooltip"));
            if (advanced()) {
                panel.stepper(tr(GUI + "aperture"), angle + "°", () -> stepAngle(-APERTURE_STEP),
                        () -> stepAngle(APERTURE_STEP));
                panel.tooltip(tr(GUI + "angle_tooltip"));
            }
        }
        for (Channel channel : channels()) {
            panel.section(channelLabel(channel));
            if (!channelActive(channel)) {
                panel.row(tr(GUI + "output"), tr(GUI + "side_off", SensorOutputLogic.SIDE_SECTORS_MIN_ANGLE),
                        palette.warning(), null);
                continue;
            }
            boolean altitude = channel == Channel.ALTITUDE;
            String rangeTooltip = tr(GUI + (altitude ? "range_tooltip" : "terrain_range_tooltip")) + "\n"
                    + tr(GUI + (altitude ? "range_output_tooltip" : "terrain_output_tooltip")) + "\n"
                    + tr(GUI + "step_tooltip");
            var range = config.range(channel);
            boolean inverted = config.inverted(channel);
            panel.stepper(tr(GUI + "inverted_signal"),
                    tr(GUI + "inverted_signal." + (inverted ? "true" : "false")),
                    () -> toggleInverted(channel), () -> toggleInverted(channel));
            panel.tooltip(tr(GUI + "inverted_signal_tooltip"));
            boolean signalZeroAtMin = signalZeroAtMin(channel, inverted);
            panel.stepper(tr(GUI + "signal_zero"), endpointValue(channel, signalZeroAtMin, range),
                    () -> stepSignalRange(channel, false, -step()), () -> stepSignalRange(channel, false, step()));
            panel.tooltip(rangeTooltip);
            panel.stepper(tr(GUI + "signal_fifteen"), endpointValue(channel, !signalZeroAtMin, range),
                    () -> stepSignalRange(channel, true, -step()), () -> stepSignalRange(channel, true, step()));
            panel.tooltip(rangeTooltip);
            var pair = config.frequencies(channel);
            panel.link(tr(GUI + "link"), pair.first(), pair.second(), tr(linkStatusKey(channel)),
                    linkStatusColor(channel), tr(GUI + "slot_tooltip"),
                    (first, second) -> setFrequencies(channel, first, second));
            panel.tooltip(tr(GUI + (advanced() ? "advanced_frequency_tooltip" : "frequency_tooltip")));
        }
        return panel;
    }

    /** Cycles the side the scanner looks at; an unset scanner starts at the front (or the right, backwards). */
    void stepSide(int delta) {
        List<ScannerSide> sides = List.of(ScannerSide.FRONT, ScannerSide.REAR, ScannerSide.LEFT, ScannerSide.RIGHT);
        int current = sides.indexOf(ScannerSide.parse(side).orElse(ScannerSide.UNSET));
        int next = current < 0 ? (delta > 0 ? 0 : sides.size() - 1) : Math.floorMod(current + delta, sides.size());
        chooseSide(sides.get(next));
    }

    String channelLabel(Channel channel) {
        return tr(GUI + "channel." + channel.name().toLowerCase(Locale.ROOT) + (advanced() ? "" : "_only"));
    }

    private static int step() {
        return hasShiftDown() ? 10 : 1;
    }

    boolean channelActive(Channel channel) {
        boolean side = channel == Channel.LEFT || channel == Channel.RIGHT;
        return !side || angle > SensorOutputLogic.SIDE_SECTORS_MIN_ANGLE;
    }

    void stepAngle(int delta) {
        int updated = Math.clamp(angle + delta, TerrainScanGeometry.MIN_APERTURE_DEGREES,
                TerrainScanGeometry.MAX_APERTURE_DEGREES);
        if (!advanced() || updated == angle) return;
        angle = updated;
        apply();
    }

    /** Flips the two signal endpoints for one output channel. */
    void toggleInverted(Channel channel) {
        if (config.range(channel) == null) return;
        config.setInverted(channel, !config.inverted(channel));
        apply();
    }

    /** Whether this channel's signal 0 row edits the lower distance bound. */
    private static boolean signalZeroAtMin(Channel channel, boolean inverted) {
        return (channel == Channel.ALTITUDE) != inverted;
    }

    private String endpointValue(Channel channel, boolean atMin, SensorOutputConfig.Range range) {
        boolean altitude = channel == Channel.ALTITUDE;
        String endpoint = altitude ? (atMin ? "low" : "high") : (atMin ? "near" : "far");
        int distance = atMin ? range.min() : range.max();
        return tr(GUI + endpoint) + " · " + distance + " m";
    }

    /** Moves the distance assigned to one signal endpoint; endpoints never cross or exceed sensor reach. */
    void stepSignalRange(Channel channel, boolean signalFifteen, int delta) {
        boolean signalZeroAtMin = signalZeroAtMin(channel, config.inverted(channel));
        boolean adjustMin = signalFifteen ? !signalZeroAtMin : signalZeroAtMin;
        stepRangeEndpoint(channel, adjustMin, delta);
    }

    /** Compatibility helper for callers that address the lower/upper range directly. */
    void stepRange(Channel channel, boolean far, int delta) {
        stepRangeEndpoint(channel, !far, delta);
    }

    private void stepRangeEndpoint(Channel channel, boolean adjustMin, int delta) {
        var range = config.range(channel);
        if (range == null) return;
        var updated = adjustMin
                ? new SensorOutputConfig.Range(Math.clamp(range.min() + delta, 0, range.max() - 1), range.max())
                : new SensorOutputConfig.Range(range.min(), Math.clamp(range.max() + delta, range.min() + 1, maxRange));
        if (updated.equals(range) || !updated.valid(maxRange)) return;
        config.setRange(channel, updated);
        apply();
    }

    /** The player edited a channel's frequency slots. A sector that is off takes no frequency. */
    void setFrequencies(Channel channel, ItemStack first, ItemStack second) {
        var current = config.frequencies(channel);
        if (!channelActive(channel) || current == null) return;
        var next = new SensorOutputConfig.FrequencyPair(first, second);
        if (next.sameIdentity(current)) return;
        config.setFrequencies(channel, next);
        apply();
    }

    /** Mirrors {@link SensorOutputConfig#selectAutomaticMode()} so the player sees the routing live. */
    String linkStatusKey(Channel channel) {
        var pair = config.frequencies(channel);
        if (pair.enabled()) return GUI + "status.link";
        if (!pair.first().isEmpty() || !pair.second().isEmpty()) return GUI + "status.incomplete";
        boolean linkMode = channels().stream()
                .anyMatch(other -> other != channel && config.frequencies(other).enabled());
        return GUI + (linkMode ? "status.off" : "status.faces");
    }

    private int linkStatusColor(Channel channel) {
        var palette = HudPanel.palette();
        String key = linkStatusKey(channel);
        if (key.endsWith("status.link")) return palette.success();
        return key.endsWith("status.faces") ? palette.mutedText() : palette.warning();
    }

    private void apply() {
        config.selectAutomaticMode();
        boolean validAngle = !advanced() || angle >= TerrainScanGeometry.MIN_APERTURE_DEGREES
                && angle <= TerrainScanGeometry.MAX_APERTURE_DEGREES;
        if (!validAngle || !config.ranges().values().stream().allMatch(range -> range.valid(maxRange))) return;
        sender.accept(new ApplySensorOutputConfigPayload(position, kind, angle, side, config));
    }
}
