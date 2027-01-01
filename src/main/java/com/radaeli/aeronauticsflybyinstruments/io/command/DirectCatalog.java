package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.simibubi.create.content.contraptions.bearing.ClockworkBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.speedController.SpeedControllerBlockEntity;
import com.simibubi.create.content.kinetics.transmission.sequencer.SequencedGearshiftBlockEntity;
import com.simibubi.create.content.redstone.analogLever.AnalogLeverBlockEntity;
import com.simibubi.create.content.redstone.diodes.BrassDiodeBlockEntity;
import com.simibubi.create.content.redstone.nixieTube.NixieTubeBlock;
import com.simibubi.create.content.redstone.nixieTube.NixieTubeBlockEntity;
import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoContext;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.mixin.ScrollValueAccessor;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltControl;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.hot_air.steam_vent.SteamVentBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.propeller.bearing.propeller_bearing.PropellerBearingBlockEntity;
import dev.ryanhcode.offroad.content.blocks.borehead_bearing.BoreheadBearingBlockEntity;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.simulated_team.simulated.content.blocks.altitude_sensor.AltitudeSensorBlockEntity;
import dev.simulated_team.simulated.content.blocks.lasers.laser_pointer.LaserPointerBlockEntity;
import dev.simulated_team.simulated.content.blocks.lasers.optical_sensor.OpticalSensorBlockEntity;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterBlockEntity;
import dev.simulated_team.simulated.content.blocks.redstone.redstone_accumulator.RedstoneAccumulatorBlockEntity;
import dev.simulated_team.simulated.content.blocks.redstone.redstone_inductor.RedstoneInductorBlockEntity;
import dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlock;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import dev.simulated_team.simulated.content.blocks.torsion_spring.TorsionSpringBlockEntity;
import dev.simulated_team.simulated.content.blocks.velocity_sensor.VelocitySensorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/**
 * The direct commands of each block, through what its mod lets others call. The Physics Assembler is left out on
 * purpose: taking an aircraft apart is never a flow's job.
 */
public final class DirectCatalog {
    private final IoContext context;
    private final List<DirectCommand> commands = new ArrayList<>();

    private DirectCatalog(IoContext context) {
        this.context = context;
    }

    public static List<DirectCommand> of(IoContext context) {
        var catalog = new DirectCatalog(context);
        if (context.entity() != null) {
            catalog.simulated(context.entity());
            catalog.aeronautics(context.entity());
            catalog.create(context.entity());
        }
        catalog.overrides();
        catalog.vanilla();
        catalog.tableHolder();
        return List.copyOf(catalog.commands);
    }

    private void simulated(BlockEntity entity) {
        if (entity instanceof SteeringWheelBlockEntity wheel) {
            int limit = wheel.angleInput.getValue();
            // While someone holds the wheel it is theirs.
            hold("angle", "°", new ValueRange(-limit, limit), false, () -> wheel.targetAngleToUpdate, value -> {
                if (wheel.held) return;
                wheel.targetAngleToUpdate = (float) value;
                wheel.sendData();
            });
            scroll("angle_limit", "°", wheel, new ValueRange(1, 360));
        } else if (entity instanceof ThrottleLeverBlockEntity lever) {
            hold("position", "", ValueRange.REDSTONE, true, () -> signal(lever), value -> lever.setSignal((int) value));
            flag("inverted", () -> lever.getBlockState().getValue(ThrottleLeverBlock.INVERTED), wanted -> {
                int shown = signal(lever);
                level().setBlock(lever.getBlockPos(), lever.getBlockState().setValue(ThrottleLeverBlock.INVERTED, wanted),
                        Block.UPDATE_CLIENTS);
                lever.setSignal(shown);
            });
        } else if (entity instanceof LinkedTypewriterBlockEntity typewriter) {
            typewriter.getTypewriterEntries().getKeyMap().keySet().stream().sorted().forEach(key ->
                    add(new DirectCommand(new CommandSpec(CommandKind.HOLD, ChannelSpec.flag(KEY_PREFIX + key)),
                            () -> typewriter.getPressedKeys().contains(key), value -> {
                        boolean down = typewriter.getPressedKeys().contains(key);
                        if ((Boolean) value && !down) typewriter.pressKey(key);
                        else if (!(Boolean) value && down) typewriter.releaseKey(key);
                    }, false)));
        } else if (entity instanceof AltitudeSensorBlockEntity sensor) {
            var heights = new ValueRange(level().getMinBuildHeight(), level().getMaxBuildHeight());
            setting("signal_low", "m", heights, false, () -> sensor.toWorldHeight(sensor.lowSignal), value -> {
                sensor.lowSignal = sensor.toNormalHeight((float) value);
                changed(sensor);
            });
            setting("signal_high", "m", heights, false, () -> sensor.toWorldHeight(sensor.highSignal), value -> {
                sensor.highSignal = sensor.toNormalHeight((float) value);
                changed(sensor);
            });
        } else if (entity instanceof VelocitySensorBlockEntity sensor) {
            // getValue signs the speed with the direction; the setting itself has no sign.
            setting("speed_max", "m/s", new ValueRange(1, 50), true, () -> Math.abs(sensor.getMaxSpeed().getValue()),
                    value -> sensor.getMaxSpeed().setValue((int) value));
        } else if (entity instanceof OpticalSensorBlockEntity sensor) {
            scroll("range", "m", sensor, null);
        } else if (entity instanceof LaserPointerBlockEntity pointer) {
            scroll("range", "m", pointer, null);
        } else if (entity instanceof TorsionSpringBlockEntity spring) {
            scroll("angle_limit", "°", spring, new ValueRange(1, 360));
        } else if (entity instanceof SwivelBearingBlockEntity swivel) {
            scroll("lock_mode", "", swivel, null);
            assembly(swivel::isAssembled, () -> swivel.assembleNextTick = true, () -> swivel.assembleNextTick = true);
        } else if (entity instanceof RedstoneAccumulatorBlockEntity accumulator) {
            scroll("delay", "ticks", accumulator, new ValueRange(2, 72000));
        } else if (entity instanceof RedstoneInductorBlockEntity inductor) {
            scroll("delay", "ticks", inductor, new ValueRange(0, 72000));
        }
    }

    private void aeronautics(BlockEntity entity) {
        if (entity instanceof HotAirBurnerBlockEntity burner) {
            scroll("gas_amount", "m³", burner, null);
        } else if (entity instanceof SteamVentBlockEntity vent) {
            scroll("gas_amount", "m³", vent, null);
        } else if (entity instanceof PropellerBearingBlockEntity propeller) {
            scroll("thrust_direction", "", propeller, null);
            assembly(propeller::isRunning, () -> propeller.setAssembleNextTick(true), propeller::startDisassemblySlowdown);
        } else if (entity instanceof BoreheadBearingBlockEntity borehead) {
            assembly(borehead::isRunning, () -> borehead.setAssembleNextTick(true), borehead::startDisassemblySlowdown);
        } else if (entity instanceof WheelMountBlockEntity wheel) {
            scroll("suspension", "", wheel, new ValueRange(5, 180));
        }
    }

    private void create(BlockEntity entity) {
        if (entity instanceof SpeedControllerBlockEntity controller) {
            scroll("target_rpm", "RPM", controller, null);
        } else if (entity instanceof CreativeMotorBlockEntity motor) {
            scroll("target_rpm", "RPM", motor, null);
        } else if (entity instanceof PropellerBearingBlockEntity || entity instanceof BoreheadBearingBlockEntity) {
            return;
        } else if (entity instanceof MechanicalBearingBlockEntity bearing) {
            scroll(entity instanceof WindmillBearingBlockEntity ? "turn_direction" : "mode", "", bearing, null);
            assembly(bearing::isRunning, bearing::assemble, bearing::disassemble);
        } else if (entity instanceof ClockworkBearingBlockEntity clockwork) {
            scroll("mode", "", clockwork, null);
            assembly(clockwork::isRunning, clockwork::assemble, clockwork::disassemble);
        } else if (entity instanceof LinearActuatorBlockEntity actuator) {
            scroll("mode", "", actuator, null);
            // It assembles by itself when it is given rotation.
            event("disassemble", true, () -> {
                if (actuator.running) actuator.disassemble();
            });
        } else if (entity instanceof SequencedGearshiftBlockEntity sequencer) {
            add(new DirectCommand(new CommandSpec(CommandKind.EVENT, ChannelSpec.number("run_step", "", new ValueRange(1, 5))),
                    () -> 1.0, value -> sequencer.run((int) Math.round((Double) value) - 1), true));
        } else if (entity instanceof ThresholdSwitchBlockEntity threshold) {
            var levels = new ValueRange(0, Math.max(1, Math.max(threshold.getMaxLevel(), threshold.onWhenAbove)));
            setting("level_on", "", levels, true, () -> threshold.onWhenAbove, value -> {
                threshold.onWhenAbove = (int) value;
                threshold.updatePowerAfterDelay();
                threshold.notifyUpdate();
            });
            setting("level_off", "", levels, true, () -> threshold.offWhenBelow, value -> {
                threshold.offWhenBelow = (int) value;
                threshold.updatePowerAfterDelay();
                threshold.notifyUpdate();
            });
            flag("inverted", threshold::isInverted, wanted -> {
                threshold.setInverted(wanted);
                threshold.notifyUpdate();
            });
        } else if (entity instanceof BrassDiodeBlockEntity diode) {
            scroll("delay", "ticks", diode, null);
        } else if (entity instanceof AnalogLeverBlockEntity lever) {
            hold("position", "", ValueRange.REDSTONE, true, lever::getState, value -> {
                while (lever.getState() != (int) value) lever.changeState(lever.getState() > (int) value);
            });
        } else if (entity instanceof NixieTubeBlockEntity nixie) {
            add(new DirectCommand(new CommandSpec(CommandKind.HOLD, ChannelSpec.text("text")),
                    () -> nixie.getFullText().getString(), value -> write(nixie, (String) value), false)
                    .releasedBy(() -> NixieTubeBlock.walkNixies(level(), nixie.getBlockPos(), true, (at, index) -> {
                        if (level().getBlockEntity(at) instanceof NixieTubeBlockEntity tube) {
                            tube.updateRedstoneStrength(tube.getRedstoneStrength());
                        }
                    })));
        }
    }

    private void write(NixieTubeBlockEntity nixie, String text) {
        String json = Component.Serializer.toJson(Component.literal(text), level().registryAccess());
        NixieTubeBlock.walkNixies(level(), nixie.getBlockPos(), true, (at, index) -> {
            if (level().getBlockEntity(at) instanceof NixieTubeBlockEntity tube) tube.displayCustomText(json, index);
        });
    }

    /** Blocks that only know redstone, reached through the mixins that read {@link DirectOverrides}. */
    private void overrides() {
        if (!(context.state().getBlock() instanceof DirectOverrides.Target)) return;
        switch (BuiltInRegistries.BLOCK.getKey(context.state().getBlock()).getPath()) {
            case "directional_gearshift" -> override(ChannelSpec.number("direction", "", new ValueRange(-1, 1)));
            case "redstone_accumulator" -> {
                override(ChannelSpec.flag("add"));
                override(ChannelSpec.flag("subtract"));
            }
            case "redstone_inductor" -> override(ChannelSpec.number("input", "", ValueRange.REDSTONE));
            case "wheel_mount" -> {
                override(ChannelSpec.number("steer", "", new ValueRange(-15, 15)));
                override(ChannelSpec.number("brake", "", ValueRange.REDSTONE));
            }
            default -> { }
        }
    }

    private void override(ChannelSpec value) {
        Level level = level();
        BlockPos pos = context.pos();
        boolean flag = value.range() == null;
        add(new DirectCommand(new CommandSpec(CommandKind.HOLD, value), () -> {
            Double set = DirectOverrides.get(level, pos, value.id());
            return flag ? (Object) (set != null && set > 0) : (Object) (set == null ? 0.0 : set);
        }, wanted -> {
            DirectOverrides.set(level, pos, value.id(), wanted instanceof Boolean on ? (on ? 15 : 0) : (Double) wanted);
            wake(level, pos);
        }, true).releasedBy(() -> {
            DirectOverrides.clear(level, pos, value.id());
            wake(level, pos);
        }));
    }

    /** As if the redstone around the block had changed. */
    private static void wake(Level level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        level.neighborChanged(pos, block, pos);
    }

    private void vanilla() {
        BlockState state = context.state();
        if (state.getBlock() instanceof LeverBlock lever) {
            add(new DirectCommand(new CommandSpec(CommandKind.HOLD, ChannelSpec.flag("powered")),
                    () -> state().getValue(LeverBlock.POWERED), value -> {
                if (state().getValue(LeverBlock.POWERED) != (Boolean) value) lever.pull(state(), level(), context.pos(), null);
            }, false));
        } else if (state.getBlock() instanceof RepeaterBlock) {
            setting("delay", "", new ValueRange(1, 4), true, () -> state().getValue(RepeaterBlock.DELAY),
                    value -> put(RepeaterBlock.DELAY, (int) value));
        } else if (state.getBlock() instanceof ComparatorBlock) {
            option("mode", List.of("compare", "subtract"), () -> state().getValue(ComparatorBlock.MODE).getSerializedName(), value -> {
                put(ComparatorBlock.MODE, "subtract".equals(value)
                        ? net.minecraft.world.level.block.state.properties.ComparatorMode.SUBTRACT
                        : net.minecraft.world.level.block.state.properties.ComparatorMode.COMPARE);
                wake(level(), context.pos());
            });
        } else if (state.getBlock() instanceof DaylightDetectorBlock) {
            flag("inverted", () -> state().getValue(DaylightDetectorBlock.INVERTED), value -> put(DaylightDetectorBlock.INVERTED, value));
        } else if (state.getBlock() instanceof NoteBlock) {
            setting("note", "", new ValueRange(0, 24), true, () -> state().getValue(BlockStateProperties.NOTE),
                    value -> put(BlockStateProperties.NOTE, (int) value));
        }
    }

    private void tableHolder() {
        if (!(context.state().getBlock() instanceof TableHolderBlock) || !(level() instanceof ServerLevel server)) return;
        int limit = PanelTiltControl.limit();
        BlockPos at = TableHolderBlock.resolveMountedTable(level(), context.pos());
        if (limit <= 0 || at == null || !(level().getBlockEntity(at) instanceof ModularTableBlockEntity table)) return;
        var range = new ValueRange(-limit, limit);
        tilt(server, TablePanel.of(table), "tilt_x", range, limit, true);
        tilt(server, TablePanel.of(table), "tilt_y", range, limit, false);
    }

    private void tilt(ServerLevel level, TablePanel panel, String id, ValueRange range, int limit, boolean sideways) {
        hold(id, "°", range, false, () -> sideways ? panel.leader().tiltState().tilt().x() : panel.leader().tiltState().tilt().y(),
                value -> {
                    var now = panel.leader().tiltState().tilt();
                    PanelTiltControl.request(level, panel, PanelTilt.snap(sideways ? value : now.x(), sideways ? now.y() : value, limit));
                });
    }

    /** Prefix of the command of one key of a Linked Typewriter; the GLFW code follows. */
    public static final String KEY_PREFIX = com.radaeli.aeronauticsflybyinstruments.io.catalog.SimulatedReaders.KEY_PREFIX;

    private Level level() {
        return context.level();
    }

    private BlockState state() {
        return level().getBlockState(context.pos());
    }

    private <T extends Comparable<T>> void put(Property<T> property, T value) {
        level().setBlock(context.pos(), state().setValue(property, value), Block.UPDATE_ALL);
    }

    private static int signal(ThrottleLeverBlockEntity lever) {
        return lever.getBlockState().getValue(ThrottleLeverBlock.INVERTED) ? 15 - lever.getState() : lever.getState();
    }

    private static void changed(AltitudeSensorBlockEntity sensor) {
        sensor.updateSignal();
        sensor.notifyUpdate();
    }

    private void add(DirectCommand command) {
        commands.add(command);
    }

    private void hold(String id, String unit, ValueRange range, boolean whole, DoubleSupplier current, DoubleConsumer apply) {
        number(CommandKind.HOLD, id, unit, range, whole, current, apply);
    }

    private void setting(String id, String unit, ValueRange range, boolean whole, DoubleSupplier current, DoubleConsumer apply) {
        number(CommandKind.SETTING, id, unit, range, whole, current, apply);
    }

    private void number(CommandKind kind, String id, String unit, ValueRange range, boolean whole, DoubleSupplier current,
                        DoubleConsumer apply) {
        add(new DirectCommand(new CommandSpec(kind, ChannelSpec.number(id, unit, range)), current::getAsDouble,
                value -> apply.accept((Double) value), whole));
    }

    private void flag(String id, BooleanSupplier current, Consumer<Boolean> apply) {
        add(new DirectCommand(new CommandSpec(CommandKind.SETTING, ChannelSpec.flag(id)), current::getAsBoolean,
                value -> apply.accept((Boolean) value), false));
    }

    private void option(String id, List<String> options, java.util.function.Supplier<String> current, Consumer<String> apply) {
        add(new DirectCommand(new CommandSpec(CommandKind.SETTING, ChannelSpec.option(id, options)), current::get,
                value -> apply.accept((String) value), false));
    }

    private void event(String id, boolean locked, Runnable action) {
        add(new DirectCommand(new CommandSpec(id, CommandKind.EVENT, ChannelSpec.flag(id), locked), () -> false,
                value -> {
                    if ((Boolean) value) action.run();
                }, false));
    }

    private void assembly(BooleanSupplier assembled, Runnable assemble, Runnable disassemble) {
        event("assemble", true, () -> {
            if (!assembled.getAsBoolean()) assemble.run();
        });
        event("disassemble", true, () -> {
            if (assembled.getAsBoolean()) disassemble.run();
        });
    }

    /** The value a player scrolls on the block, a number or one of its options. */
    private void scroll(String id, String unit, SmartBlockEntity entity, @Nullable ValueRange range) {
        ScrollValueBehaviour scroll = entity.getBehaviour(ScrollValueBehaviour.TYPE);
        if (scroll == null) return;
        if (scroll instanceof ScrollOptionBehaviour<?> choice) {
            Enum<?>[] values = (Enum<?>[]) ((Enum<?>) choice.get()).getDeclaringClass().getEnumConstants();
            List<String> options = Arrays.stream(values).map(value -> value.name().toLowerCase(Locale.ROOT)).toList();
            option(id, options, () -> options.get(Math.clamp(choice.getValue(), 0, options.size() - 1)),
                    value -> choice.setValue(Math.max(0, options.indexOf(value))));
            return;
        }
        var bounds = (ScrollValueAccessor) scroll;
        var limits = range != null ? range : new ValueRange(bounds.aeronauticsFlyByInstruments$min(), bounds.aeronauticsFlyByInstruments$max());
        setting(id, unit, limits, true, scroll::getValue, value -> scroll.setValue((int) value));
    }
}
