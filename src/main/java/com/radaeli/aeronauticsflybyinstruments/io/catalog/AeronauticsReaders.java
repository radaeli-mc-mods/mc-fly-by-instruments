package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.Balloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.hot_air.steam_vent.SteamVentBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.mounted_potato_cannon.MountedPotatoCannonBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.propeller.bearing.propeller_bearing.PropellerBearingBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.smart_propeller.SmartPropellerBlockEntity;
import dev.ryanhcode.offroad.content.blocks.borehead_bearing.BoreheadBearingBlockEntity;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.function.Supplier;

/** Create Aeronautics' lift and propulsion, and Offroad's wheels and drill. */
final class AeronauticsReaders {
    private AeronauticsReaders() {
    }

    static void read(IoContext context, IoSink sink) {
        BlockEntity entity = context.entity();
        if (entity instanceof PropellerBearingBlockEntity propeller) {
            sink.number("thrust", "pN", propeller::getThrust);
            sink.number("airflow", "m/s", propeller::getAirflow);
            sink.flag("active", propeller::isActive);
            sink.number("sail_power", "", () -> propeller.totalSailPower);
        } else if (entity instanceof BasePropellerBlockEntity propeller) {
            sink.number("thrust", "pN", propeller::getThrust);
            sink.number("airflow", "m/s", propeller::getAirflow);
            sink.flag("active", propeller::isActive);
            if (propeller instanceof SmartPropellerBlockEntity smart) {
                sink.number("hinge_angle", "°", () -> smart.hingeAngle.getValue());
            }
        } else if (entity instanceof HotAirBurnerBlockEntity burner) {
            sink.number("strength", "", burner::getSignalStrength);
            sink.number("gas", "m³", burner::getGasOutput);
            balloon(sink, burner::getBalloon);
        } else if (entity instanceof SteamVentBlockEntity vent) {
            sink.number("strength", "", () -> vent.signalStrength);
            sink.number("gas", "m³", vent::getGasOutput);
            balloon(sink, vent::getBalloon);
        } else if (entity instanceof MountedPotatoCannonBlockEntity cannon) {
            sink.flag("blocked", cannon::isBlocked);
        } else if (entity instanceof WheelMountBlockEntity wheel) {
            sink.number("extension", "m", new ValueRange(-0.45, 0.65), () -> wheel.getLerpedExtension(1));
            sink.text("tyre", () -> wheel.getHeldItem().isEmpty() ? null : wheel.getHeldItem().getHoverName().getString());
            sink.text("tyre_id", () -> SimulatedReaders.itemId(wheel.getHeldItem()));
        } else if (entity instanceof BoreheadBearingBlockEntity borehead) {
            sink.flag("active", borehead::isActive);
            sink.flag("stalled", borehead::isStalled);
            sink.number("drill_speed", "RPM", borehead::getRotationSpeed);
        }
    }

    /** The balloon above a burner or vent; unavailable until there is one. */
    private static void balloon(IoSink sink, Supplier<Balloon> balloon) {
        sink.number("balloon_capacity", "m³", () -> {
            Balloon found = balloon.get();
            return found == null ? null : found.getCapacity();
        });
        sink.number("balloon_volume", "m³", () -> balloon.get() instanceof ServerBalloon server
                ? server.getTotalFilledVolume() : null);
        sink.number("balloon_lift", "", () -> balloon.get() instanceof ServerBalloon server ? server.getTotalLift() : null);
    }
}
