package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoContext;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * What redstone from the port does to each block: the name of the command, whether it is a yes or no or a strength,
 * and, for blocks that look at the side it comes from, which side does what.
 */
public final class RedstoneMeaning {
    /** A strength for whatever the block passes it on to. */
    public static final CommandSpec SIGNAL = strength("signal");

    private static final Map<String, Function<IoContext, CommandSpec>> BLOCKS = new HashMap<>();

    static {
        none("simulated", "steering_wheel", "throttle_lever", "linked_typewriter", "physics_assembler", "altitude_sensor",
                "velocity_sensor", "gimbal_sensor", "navigation_table", "optical_sensor", "laser_sensor", "rope_winch");
        any("simulated:laser_pointer", strength("power"));
        any("simulated:swivel_bearing", flag("swivel_lock"));
        any("simulated:torsion_spring", flag("free"));
        any("simulated:analog_transmission", strength("reduction"));
        any("simulated:docking_connector", flag("dock"));
        any("simulated:redstone_magnet", strength("strength"));
        faces("simulated:directional_gearshift", (state, face) -> {
            Direction left = state.getValue(BlockStateProperties.FACING);
            return face == left ? flag("turn_negative") : face == left.getOpposite() ? flag("turn_positive") : null;
        });
        faces("simulated:redstone_accumulator", (state, face) -> {
            Direction back = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return face == back ? flag("add") : face.getAxis() == back.getClockWise().getAxis() ? flag("subtract") : null;
        });
        faces("simulated:redstone_inductor", (state, face) -> back(state, face, strength("input")));

        any("aeronautics:adjustable_burner", strength("strength"));
        any("aeronautics:steam_vent", strength("strength"));
        any("aeronautics:gyroscopic_propeller_bearing", flag("level_disc"));
        any("aeronautics:mounted_potato_cannon", flag("fire"));
        none("aeronautics", "propeller_bearing", "andesite_propeller", "wooden_propeller", "smart_propeller");
        faces("offroad:wheel_mount", (state, face) -> {
            if (face == Direction.UP) return strength("brake");
            Direction front = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return face == front.getClockWise() ? strength("steer_cw")
                    : face == front.getCounterClockWise() ? strength("steer_ccw") : null;
        });
        none("offroad", "borehead_bearing");

        none("create", "mechanical_bearing", "windmill_bearing", "clockwork_bearing", "mechanical_piston",
                "sticky_mechanical_piston", "gantry_carriage", "rope_pulley", "elevator_pulley", "hose_pulley",
                "rotation_speed_controller", "creative_motor", "gearbox", "flywheel", "speedometer", "stressometer",
                "mechanical_press", "mechanical_mixer", "millstone", "mechanical_drill", "mechanical_saw", "encased_fan",
                "mechanical_pump", "blaze_burner", "fluid_tank", "steam_engine", "copper_backtank", "netherite_backtank",
                "basin", "depot", "item_drain", "spout", "item_vault", "analog_lever", "stockpile_switch",
                "content_observer");
        any("create:clutch", flag("disengage"));
        any("create:gearshift", flag("reverse"));
        any("create:adjustable_chain_gearshift", strength("speed"));
        any("create:sequenced_gearshift", event("start_sequence"));
        any("create:deployer", flag("pause"));
        any("create:portable_storage_interface", flag("stop_transfer"));
        any("create:contraption_controls", flag("disable"));
        any("create:sticker", event("toggle"));
        any("create:nixie_tube", strength("shown"));
        BLOCKS.put("create:redstone_link", context -> context.state().getValue(RedstoneLinkBlock.RECEIVER)
                ? null : strength("transmit"));
        for (String diode : new String[]{"pulse_repeater", "pulse_extender", "pulse_timer"}) {
            faces("create:" + diode, (state, face) -> back(state, face, flag("input")));
        }
        faces("create:powered_latch", (state, face) -> {
            Direction back = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return face == back ? flag("arm") : face.getAxis() == back.getClockWise().getAxis() ? flag("disarm") : null;
        });
        faces("create:powered_toggle_latch", (state, face) -> back(state, face, event("toggle")));

        none("minecraft", "lever", "daylight_detector", "furnace", "blast_furnace", "smoker", "composter", "cauldron",
                "water_cauldron", "lava_cauldron", "powder_snow_cauldron", "beehive", "bee_nest", "respawn_anchor",
                "jukebox", "observer", "target", "sculk_sensor");
        // The side of a repeater only listens to other diodes, so the port can feed it but not lock it.
        faces("minecraft:repeater", (state, face) -> back(state, face, flag("input")));
        faces("minecraft:comparator", (state, face) -> {
            Direction back = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return face == back ? strength("input") : face.getAxis() == back.getClockWise().getAxis() ? strength("side") : null;
        });
        any("minecraft:note_block", event("play"));
        any("minecraft:redstone_lamp", flag("light"));
        for (String piston : new String[]{"piston", "sticky_piston"}) {
            faces("minecraft:" + piston, (state, face) -> face == state.getValue(BlockStateProperties.FACING) ? null : flag("extend"));
        }
        any("minecraft:hopper", flag("lock"));
        faces("minecraft:calibrated_sculk_sensor", (state, face) ->
                face == state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite() ? strength("filter") : null);
        none("aeronautics_fly_by_instruments", "table_holder");
    }

    private interface ByFace {
        @Nullable CommandSpec of(BlockState state, Direction face);
    }

    private RedstoneMeaning() {
    }

    /**
     * The redstone command of the block as the port sees it, or null where its signal reaches nothing. A block the
     * tables do not know, and a solid one that passes the signal on, take a plain strength.
     */
    @Nullable
    public static CommandSpec of(IoContext context) {
        BlockState state = context.state();
        var known = known(state);
        CommandSpec found = known == null ? SIGNAL : known.apply(context);
        if (found != null) return found;
        return state.isRedstoneConductor(context.level(), context.pos()) ? SIGNAL : null;
    }

    /** Whether someone decided what redstone does to this block, even if the answer is nothing. */
    public static boolean declares(BlockState state) {
        return known(state) != null;
    }

    @Nullable
    private static Function<IoContext, CommandSpec> known(BlockState state) {
        if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock) {
            return context -> flag("open");
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String name = id.toString();
        if (name.startsWith("create:") && name.endsWith("_nixie_tube")) name = "create:nixie_tube";
        if (name.startsWith("simulated:") && name.endsWith("_portable_engine")) return context -> null;
        return BLOCKS.get(name);
    }

    private static void none(String namespace, String... blocks) {
        for (String block : blocks) BLOCKS.put(namespace + ":" + block, context -> null);
    }

    private static void any(String block, CommandSpec command) {
        BLOCKS.put(block, context -> command);
    }

    private static void faces(String block, ByFace command) {
        BLOCKS.put(block, context -> command.of(context.state(), context.face()));
    }

    @Nullable
    private static CommandSpec back(BlockState state, Direction face, CommandSpec command) {
        return face == state.getValue(BlockStateProperties.HORIZONTAL_FACING) ? command : null;
    }

    private static CommandSpec strength(String name) {
        return new CommandSpec(name, CommandKind.HOLD,
                ChannelSpec.number(CommandSpec.REDSTONE, "", ValueRange.REDSTONE), false);
    }

    private static CommandSpec flag(String name) {
        return new CommandSpec(name, CommandKind.HOLD, ChannelSpec.flag(CommandSpec.REDSTONE), false);
    }

    /** The block acts when the signal rises: the port gives it a short pulse. */
    private static CommandSpec event(String name) {
        return new CommandSpec(name, CommandKind.EVENT, ChannelSpec.flag(CommandSpec.REDSTONE), false);
    }
}
