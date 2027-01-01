package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.ScannerSide;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputLogic;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanContact;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanGeometry;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScannerBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Both Terrain Scanners. The {@code contact} input picks one return of the scan, 1 being the nearest. */
final class TerrainScannerAdapter extends SensorAdapter<TerrainScannerBlockEntity> {
    static final String CONTACT = "contact";
    private static final ValueRange DIRECTION = new ValueRange(-1, 1);

    TerrainScannerAdapter() {
        super(TerrainScannerBlockEntity.class);
    }

    @Override
    void pins(DeviceContext context, TerrainScannerBlockEntity scanner, DevicePins pins) {
        var scan = scanner.reading();
        boolean operating = operating(context, scanner.sensorAvailability());
        NoReading missing = missing(scan.status(), operating);
        var reach = reach();
        pins.common(missing == null, READING_STATUSES, id(scan.status()), operating, age(context, scan.gameTime()));
        pins.number("nearest", "m", reach, scan.contacts().isEmpty() && missing == null
                ? DeviceValue.none(NoReading.NO_TARGET) : measured(missing, scan.nearestDistance()));
        pins.number("contacts", "", null, measured(missing, scan.contacts().size()));
        pins.number("coverage", "%", new ValueRange(0, 100), measured(missing, scan.coverage() * 100));
        pins.number("sampled_rays", "", null, measured(missing, scan.sampledRays()));
        pins.number("total_rays", "", null, measured(missing, scan.totalRays()));
        pins.option("side", ids(ScannerSide.values()), scanner.side().id());
        pins.number("opening_angle", "°", new ValueRange(TerrainScanGeometry.MIN_APERTURE_DEGREES,
                TerrainScanGeometry.MAX_APERTURE_DEGREES), scanner.advanced() ? scanner.openingAngle()
                : TerrainScanGeometry.SIMPLE_APERTURE_DEGREES);
        for (var channel : SensorOutputConfig.Channel.values()) {
            var range = scanner.outputConfig().range(channel);
            if (range == null) continue;
            String name = id(channel);
            if (channel == SensorOutputConfig.Channel.FRONT
                    || scanner.openingAngle() > SensorOutputLogic.SIDE_SECTORS_MIN_ANGLE) {
                pins.number("signal_" + name, "", ValueRange.REDSTONE, scanner.outputLevels().getOrDefault(channel, 0));
            }
            pins.number("range_" + name + "_min", "m", reach, range.min());
            pins.number("range_" + name + "_max", "m", reach, range.max());
        }
        contact(pins, missing, missing == null && !scan.contacts().isEmpty() ? nearestFirst(scan.contacts()).getFirst() : null);
    }

    @Override
    public List<ChannelSpec> inputs(DeviceContext context) {
        return List.of(ChannelSpec.number(CONTACT, "", null));
    }

    @Override
    public DeviceSample sample(DeviceContext context) {
        var scanner = (TerrainScannerBlockEntity) context.entity();
        NoReading missing = missing(scanner.reading().status(), operating(context, scanner.sensorAvailability()));
        List<TerrainScanContact> contacts = nearestFirst(scanner.reading().contacts());
        return DeviceSample.of(super.sample(context).values(), inputs -> contact(contacts, missing, inputs));
    }

    private static Map<String, DeviceValue> contact(List<TerrainScanContact> contacts, @Nullable NoReading missing,
                                                    Map<String, Double> inputs) {
        long number = Math.round(inputs.getOrDefault(CONTACT, 1.0));
        DevicePins pins = new DevicePins();
        contact(pins, missing, missing == null && number >= 1 && number <= contacts.size()
                ? contacts.get((int) number - 1) : null);
        return pins.values();
    }

    private static void contact(DevicePins pins, @Nullable NoReading missing, @Nullable TerrainScanContact contact) {
        NoReading reason = missing == null ? NoReading.NO_TARGET : missing;
        pins.flag("contact_exists", missing == null ? DeviceValue.of(contact != null) : DeviceValue.none(missing));
        pins.number("contact_distance", "m", reach(), contact == null ? DeviceValue.none(reason) : DeviceValue.of(contact.distance()));
        pins.number("contact_x", "", DIRECTION, contact == null ? DeviceValue.none(reason) : DeviceValue.of(contact.directionX()));
        pins.number("contact_y", "", DIRECTION, contact == null ? DeviceValue.none(reason) : DeviceValue.of(contact.directionY()));
        pins.number("contact_z", "", DIRECTION, contact == null ? DeviceValue.none(reason) : DeviceValue.of(contact.directionZ()));
        pins.number("contact_age", "ticks", null, contact == null ? DeviceValue.none(reason) : DeviceValue.of((double) contact.ageTicks()));
        pins.number("contact_ray", "", null, contact == null ? DeviceValue.none(reason) : DeviceValue.of((double) contact.rayIndex()));
    }

    private static ValueRange reach() {
        return new ValueRange(0, ModConfig.TERRAIN_SCANNER_MAX_RANGE.get());
    }

    private static List<TerrainScanContact> nearestFirst(List<TerrainScanContact> contacts) {
        return contacts.stream().sorted(Comparator.comparingDouble(TerrainScanContact::distance)
                .thenComparingInt(TerrainScanContact::rayIndex)).toList();
    }
}
