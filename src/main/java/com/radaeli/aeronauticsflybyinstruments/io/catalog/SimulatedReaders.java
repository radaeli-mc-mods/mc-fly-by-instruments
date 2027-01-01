package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import dev.ryanhcode.sable.Sable;
import dev.simulated_team.simulated.content.blocks.altitude_sensor.AltitudeSensorBlockEntity;
import dev.simulated_team.simulated.content.blocks.analog_transmission.AnalogTransmissionBlockEntity;
import dev.simulated_team.simulated.content.blocks.docking_connector.DockingConnectorBlockEntity;
import dev.simulated_team.simulated.content.blocks.gimbal_sensor.GimbalSensorBlockEntity;
import dev.simulated_team.simulated.content.blocks.lasers.laser_pointer.LaserPointerBlockEntity;
import dev.simulated_team.simulated.content.blocks.lasers.laser_sensor.LaserSensorBlockEntity;
import dev.simulated_team.simulated.content.blocks.lasers.optical_sensor.OpticalSensorBlockEntity;
import dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity;
import dev.simulated_team.simulated.content.blocks.portable_engine.PortableEngineBlockEntity;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlockEntity;
import dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlock;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import dev.simulated_team.simulated.content.blocks.torsion_spring.TorsionSpringBlockEntity;
import dev.simulated_team.simulated.content.blocks.velocity_sensor.VelocitySensorBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.stream.Collectors;

/** Create: Simulated's controls, sensors and mechanisms. */
public final class SimulatedReaders {
    /** A key of a typewriter is a channel and a command of its own, by its keyboard code. */
    public static final String KEY_PREFIX = "key_";

    private SimulatedReaders() {
    }

    static void read(IoContext context, IoSink sink) {
        BlockEntity entity = context.entity();
        if (entity instanceof SteeringWheelBlockEntity wheel) {
            sink.number("angle", "°", wheel::getAngle);
            sink.number("angle_limit", "°", () -> wheel.angleInput.getValue());
            sink.flag("in_use", () -> wheel.held);
        } else if (entity instanceof ThrottleLeverBlockEntity lever) {
            sink.number("position", "", lever::getState);
            sink.flag("inverted", () -> context.state().getValue(ThrottleLeverBlock.INVERTED));
        } else if (entity instanceof LinkedTypewriterBlockEntity typewriter) {
            sink.text("keys", () -> keys(typewriter.getPressedKeys()));
            sink.flag("in_use", typewriter::isInUse);
            typewriter.getTypewriterEntries().getKeyMap().keySet().stream().sorted().forEach(key ->
                    sink.flag(KEY_PREFIX + key, () -> typewriter.getPressedKeys().contains(key)));
        } else if (entity instanceof PhysicsAssemblerBlockEntity assembler) {
            sink.flag("assembled", () -> Sable.HELPER.getContaining(assembler) != null);
        } else if (entity instanceof AltitudeSensorBlockEntity altitude) {
            sink.number("altitude", "m", altitude::getWorldHeight);
            sink.number("air_pressure", "", altitude::getAirPressure);
            sink.number("signal", "", altitude::getSignal);
            sink.number("signal_low", "m", () -> altitude.toWorldHeight(altitude.lowSignal));
            sink.number("signal_high", "m", () -> altitude.toWorldHeight(altitude.highSignal));
        } else if (entity instanceof VelocitySensorBlockEntity velocity) {
            sink.number("speed", "m/s", velocity::getAdjustedVelocity);
            // The sensor keeps the direction it was set for in the sign.
            sink.number("speed_max", "m/s", () -> Math.abs(velocity.getMaxSpeed().getValue()));
            sink.number("signal", "", velocity::getRedstoneStrength);
        } else if (entity instanceof GimbalSensorBlockEntity gimbal) {
            sink.number("angle_x", "°", () -> Math.toDegrees(gimbal.getXAngle()));
            sink.number("angle_z", "°", () -> Math.toDegrees(gimbal.getZAngle()));
        } else if (entity instanceof NavTableBlockEntity table) {
            sink.number("relative_angle", "°", table::getRelativeAngle);
            sink.number("distance", "m", table::distanceToTarget);
            sink.text("item", () -> table.getHeldItem().isEmpty() ? null : table.getHeldItem().getHoverName().getString());
            sink.text("item_id", () -> itemId(table.getHeldItem()));
        } else if (entity instanceof OpticalSensorBlockEntity optical) {
            sink.flag("hit", optical::hasHit);
            sink.number("distance", "m", () -> optical.hasHit() ? optical.getRayDistance() : null);
            sink.text("block", () -> optical.hasHit() && optical.getHitBlock() != null
                    ? optical.getHitBlock().getName().getString() : null);
            sink.text("block_id", () -> optical.hasHit() && optical.getHitBlock() != null
                    ? BuiltInRegistries.BLOCK.getKey(optical.getHitBlock()).toString() : null);
            sink.number("range", "m", optical::getRange);
        } else if (entity instanceof LaserSensorBlockEntity sensor) {
            sink.number("power", "", () -> sensor.currentPower);
            sink.number("distance", "m", () -> sensor.closestHitDistance == Double.MAX_VALUE ? null : sensor.closestHitDistance);
        } else if (entity instanceof LaserPointerBlockEntity pointer) {
            sink.number("power", "", pointer::getPower);
            sink.number("beam_length", "m", pointer::getRaycastLength);
        } else if (entity instanceof SwivelBearingBlockEntity swivel) {
            sink.number("target_angle", "°", swivel::getTargetAngleDegrees);
            sink.flag("assembled", swivel::isAssembled);
        } else if (entity instanceof PortableEngineBlockEntity engine) {
            sink.number("burn_time", "s", () -> engine.getCurrentBurnTime() / 20.0);
            sink.number("burn_time_total", "s", () -> engine.getTotalBurnTime() / 20.0);
            sink.flag("super_heated", engine::isSuperHeated);
            sink.flag("infinite_fuel", engine::isCurrentFuelInfinite);
        } else if (entity instanceof TorsionSpringBlockEntity spring) {
            sink.number("angle", "°", spring::getAngle);
            sink.number("angle_limit", "°", () -> spring.angleInput.getValue());
        } else if (entity instanceof AnalogTransmissionBlockEntity transmission) {
            sink.number("ratio", "", transmission::getRotationModifier);
        } else if (entity instanceof RopeWinchBlockEntity winch) {
            sink.number("rope_length", "m", winch::getCurrentValue);
            sink.number("rope_max", "m", winch::getMaxValue);
            sink.number("rope_speed", "m/s", winch::getMovementSpeed);
        } else if (entity instanceof DockingConnectorBlockEntity docking) {
            sink.flag("docked", () -> docking.getOtherConnector() != null);
        }
        direction(context, sink);
    }

    /** The directional gearshift turns its output one way or the other by the side that is powered. */
    private static void direction(IoContext context, IoSink sink) {
        var properties = context.state().getProperties();
        BooleanProperty left = null;
        BooleanProperty right = null;
        for (var property : properties) {
            if (property instanceof BooleanProperty flag && flag.getName().equals("left_powered")) left = flag;
            if (property instanceof BooleanProperty flag && flag.getName().equals("right_powered")) right = flag;
        }
        if (left == null || right == null) return;
        boolean toLeft = context.state().getValue(left);
        boolean toRight = context.state().getValue(right);
        sink.number("direction", "", () -> toLeft == toRight ? 0 : toLeft ? -1 : 1);
    }

    /** Key codes as the letters and digits they are (GLFW uses ASCII for them), others by number. */
    /** Null for an empty hand: the id of an item is the same in every language. */
    static String itemId(ItemStack stack) {
        return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static String keys(List<Integer> codes) {
        return codes.stream()
                .map(code -> code >= 'A' && code <= 'Z' || code >= '0' && code <= '9'
                        ? Character.toString((int) code) : code == ' ' ? "SPACE" : "#" + code)
                .collect(Collectors.joining(" "));
    }
}
