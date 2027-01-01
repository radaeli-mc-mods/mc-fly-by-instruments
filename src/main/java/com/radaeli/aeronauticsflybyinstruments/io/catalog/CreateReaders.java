package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import com.simibubi.create.content.contraptions.bearing.ClockworkBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.elevator.ElevatorPulleyBlockEntity;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;
import com.simibubi.create.content.equipment.armor.BacktankBlockEntity;
import com.simibubi.create.content.fluids.hosePulley.HosePulleyBlockEntity;
import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.gauge.StressGaugeBlockEntity;
import com.simibubi.create.content.kinetics.speedController.SpeedControllerBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import com.simibubi.create.content.kinetics.transmission.sequencer.SequencedGearshiftBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.redstone.analogLever.AnalogLeverBlockEntity;
import com.simibubi.create.content.redstone.nixieTube.NixieTubeBlockEntity;
import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/** Create's mechanisms and redstone devices. */
final class CreateReaders {
    private static final List<String> HEAT_LEVELS = Arrays.stream(BlazeBurnerBlock.HeatLevel.values())
            .map(BlazeBurnerBlock.HeatLevel::getSerializedName).toList();

    private CreateReaders() {
    }

    static void read(IoContext context, IoSink sink) {
        BlockEntity entity = context.entity();
        if (entity instanceof StressGaugeBlockEntity gauge) {
            sink.number("stress", "su", gauge::getNetworkStress);
            sink.number("stress_capacity", "su", gauge::getNetworkCapacity);
            sink.number("stress_percent", "%", () -> gauge.getNetworkCapacity() <= 0 ? null
                    : 100.0 * gauge.getNetworkStress() / gauge.getNetworkCapacity());
        } else if (entity instanceof MechanicalBearingBlockEntity bearing) {
            sink.number("angle", "°", () -> degrees(bearing.getInterpolatedAngle(0)));
            sink.flag("running", bearing::isRunning);
        } else if (entity instanceof ClockworkBearingBlockEntity clockwork) {
            sink.number("angle", "°", () -> degrees(clockwork.getInterpolatedAngle(0)));
            sink.flag("running", clockwork::isRunning);
        } else if (entity instanceof SpeedControllerBlockEntity controller) {
            sink.number("target_rpm", "RPM", () -> controller.targetSpeed.getValue());
        } else if (entity instanceof ElevatorPulleyBlockEntity elevator) {
            sink.number("rope_length", "m", elevator::getCurrentValue);
            sink.number("rope_speed", "m/s", elevator::getMovementSpeed);
            sink.flag("moving", () -> elevator.running);
        } else if (entity instanceof PulleyBlockEntity pulley) {
            sink.number("rope_length", "m", pulley::getCurrentValue);
            sink.flag("moving", () -> pulley.running);
        } else if (entity instanceof LinearActuatorBlockEntity actuator) {
            sink.number("extension", "m", () -> actuator.offset);
            sink.flag("moving", () -> actuator.running);
        } else if (entity instanceof HosePulleyBlockEntity hose) {
            sink.number("rope_length", "m", () -> hose.getInterpolatedOffset(0));
        } else if (entity instanceof SequencedGearshiftBlockEntity sequencer) {
            sink.flag("idle", sequencer::isIdle);
        } else if (entity instanceof ThresholdSwitchBlockEntity threshold) {
            sink.number("level", "", () -> threshold.getStockLevel() < 0 ? null : threshold.getStockLevel());
            sink.number("level_min", "", threshold::getMinLevel);
            sink.number("level_max", "", threshold::getMaxLevel);
        } else if (entity instanceof NixieTubeBlockEntity nixie) {
            sink.text("text", () -> {
                var shown = nixie.getDisplayedStrings();
                return shown.getFirst() + shown.getSecond();
            });
            sink.number("strength", "", nixie::getRedstoneStrength);
        } else if (entity instanceof BlazeBurnerBlockEntity blaze) {
            sink.option("heat_level", HEAT_LEVELS, () -> blaze.getHeatLevelFromBlock().getSerializedName());
            sink.number("remaining_time", "s", () -> blaze.getRemainingBurnTime() / 20.0);
        } else if (entity instanceof FluidTankBlockEntity tank) {
            boiler(sink, () -> tank);
        } else if (entity instanceof SteamEngineBlockEntity engine) {
            boiler(sink, engine::getTank);
        } else if (entity instanceof AnalogLeverBlockEntity lever) {
            sink.number("position", "", lever::getState);
        } else if (entity instanceof BacktankBlockEntity backtank) {
            sink.number("air", "", backtank::getAirLevel);
        }
        int step = property(context, "state");
        if (step >= 0 && entity instanceof SequencedGearshiftBlockEntity) sink.number("step", "", new ValueRange(0, 5), () -> step);
    }

    /** A boiler's readings, from any block of the tank; unavailable while the tank is not a boiler. */
    private static void boiler(IoSink sink, Supplier<FluidTankBlockEntity> tank) {
        sink.number("boiler_heat", "", () -> active(tank) instanceof BoilerData boiler ? boiler.activeHeat : null);
        sink.number("boiler_water", "", () -> active(tank) instanceof BoilerData boiler ? boiler.waterSupply : null);
        sink.number("boiler_engines", "", () -> active(tank) instanceof BoilerData boiler ? boiler.attachedEngines : null);
    }

    private static BoilerData active(Supplier<FluidTankBlockEntity> tank) {
        FluidTankBlockEntity part = tank.get();
        FluidTankBlockEntity controller = part == null ? null : part.getControllerBE();
        return controller != null && controller.boiler.isActive() ? controller.boiler : null;
    }

    private static double degrees(float angle) {
        return ((angle % 360) + 360) % 360;
    }

    private static int property(IoContext context, String name) {
        var property = context.state().getBlock().getStateDefinition().getProperty(name);
        return property != null && context.state().getValue(property) instanceof Integer value ? value : -1;
    }
}
