package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertState;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsSensor;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * State of the Avionics Computer. The first row is the one alert that matters now
 * ({@code WARNING: PULL UP}); the following rows list the other active alerts, then the health of
 * the sensors.
 */
public final class GpwsStatusDisplaySource extends LineBlockDisplaySource {
    /** Most rows one link fills; further rows of a larger board stay free for other links. */
    static final int MAX_ROWS = 4;

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof AvionicsComputerBlockEntity computer)) return EMPTY;
        boolean live = DisplayText.fresh(computer.latestSample().gameTime(), context.level().getGameTime(),
                DisplayText.maxAge());
        return format(computer.status(), computer.evaluation().alerts(), computer.sensors(), live,
                compact(context), stats.maxRows());
    }

    static List<MutableComponent> format(AvionicsComputerStatus status, Map<AlertChannel, AlertReading> alerts,
                                         List<AvionicsSensor> sensors, boolean live, boolean compact, int maxRows) {
        AvionicsComputerStatus shown = live ? status
                : new AvionicsComputerStatus(AvionicsComputerStatus.Level.INOP, AlertChannel.SENSOR_FAIL);
        if (compact) return List.of(DisplayText.tr("gpws.compact." + shown.level().id()));
        MutableComponent headline = switch (shown.level()) {
            case CAUTION, WARNING -> alert(shown.level().id(), shown.channel());
            case NORMAL, INOP, TEST -> DisplayText.tr("gpws." + shown.level().id());
        };
        if (maxRows <= 1) return List.of(headline);

        List<MutableComponent> body = new ArrayList<>();
        // During a self-test every channel is forced active; listing them would say nothing.
        if (live && shown.level() != AvionicsComputerStatus.Level.TEST) {
            for (AlertSeverity severity : List.of(AlertSeverity.WARNING, AlertSeverity.CAUTION)) {
                for (AlertChannel channel : AvionicsComputerStatus.PRIORITY) {
                    AlertReading reading = alerts.get(channel);
                    if (channel != shown.channel() && reading != null && reading.state() == AlertState.ACTIVE
                            && reading.severity() == severity) {
                        body.add(alert(severity == AlertSeverity.WARNING ? "warning" : "caution", channel));
                    }
                }
            }
        }
        if (live) addSensors(body, sensors);

        int rows = Math.min(maxRows, MAX_ROWS);
        List<MutableComponent> lines = new ArrayList<>();
        lines.add(headline);
        if (body.size() <= rows - 1) {
            lines.addAll(body);
        } else {
            lines.addAll(body.subList(0, rows - 2));
            // With two rows the single body row carries the first entry rather than only a count.
            lines.add(rows == 2 ? body.getFirst() : DisplayText.tr("gpws.more", body.size() - (rows - 2)));
        }
        return block(rows, lines);
    }

    private static MutableComponent alert(String level, AlertChannel channel) {
        return DisplayText.tr("gpws." + level, DisplayText.tr("gpws.alert." + channel.id()));
    }

    private static void addSensors(List<MutableComponent> body, List<AvionicsSensor> sensors) {
        if (sensors.isEmpty()) {
            body.add(DisplayText.tr("gpws.sensors.none"));
            return;
        }
        List<AvionicsSensor> faulty = sensors.stream()
                .filter(sensor -> !sensor.status().equals(AvionicsSensor.OK)).toList();
        if (faulty.isEmpty()) {
            body.add(DisplayText.tr("gpws.sensors.ok", sensors.size()));
            return;
        }
        body.add(DisplayText.tr("gpws.sensors.fault", faulty.size(), sensors.size()));
        for (AvionicsSensor sensor : faulty) {
            body.add(DisplayText.tr("gpws.sensor", DisplayText.tr("gpws.sensor.type." + sensor.type()),
                    DisplayText.tr("gpws.sensor.status." + sensor.status())));
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
                                         boolean isFirstLine) {
        if (isFirstLine) DisplayConfigWidgets.format(builder);
    }
}
