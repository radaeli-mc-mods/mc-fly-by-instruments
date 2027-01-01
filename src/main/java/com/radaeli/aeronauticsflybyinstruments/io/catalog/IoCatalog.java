package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.Consumer;

/**
 * Everything an I/O Port can say about its host: what was picked block by block (this mod, Simulated, Aeronautics and
 * Offroad, Create, Vanilla), what its blockstate shows, its shaft if it has one, and the redstone around it. A channel keeps
 * the first value found, so the block-specific readers win over the generic ones.
 */
public final class IoCatalog {
    private IoCatalog() {
    }

    public static List<IoValue> read(IoContext context, Consumer<Throwable> failures) {
        IoSink sink = new IoSink(failures);
        run(context, sink);
        return sink.values();
    }

    /**
     * The channels of the block, by the same readers but without fetching a value: a channel with nothing to read now
     * is listed too. The ranges are only those the block itself states; {@code IoRanges} adds the others.
     */
    public static List<ChannelSpec> describe(IoContext context) {
        IoSink sink = IoSink.describing();
        run(context, sink);
        return sink.specs();
    }

    private static void run(IoContext context, IoSink sink) {
        InstrumentReaders.read(context, sink);
        SimulatedReaders.read(context, sink);
        AeronauticsReaders.read(context, sink);
        CreateReaders.read(context, sink);
        VanillaReaders.read(context, sink);
        kinetic(context, sink);
        redstone(context, sink);
    }

    private static void kinetic(IoContext context, IoSink sink) {
        if (context.entity() instanceof KineticBlockEntity kinetic) {
            sink.number("rpm", "RPM", kinetic::getSpeed);
            sink.flag("overstressed", kinetic::isOverStressed);
        }
    }

    /**
     * The redstone the host gives the port, what reaches the host from everywhere but the port, and the comparator
     * value. None of them counts the port's own output, except through dust the port itself lit.
     */
    private static void redstone(IoContext context, IoSink sink) {
        Level level = context.level();
        BlockPos pos = context.pos();
        BlockState state = context.state();
        Direction toHost = context.face().getOpposite();
        sink.number("redstone_out", "", () -> {
            int own = state.getSignal(level, pos, toHost);
            return state.shouldCheckWeakPower(level, pos, toHost) ? Math.max(own, strongInto(level, pos, context.face())) : own;
        });
        sink.number("redstone_in", "", () -> {
            int power = 0;
            for (Direction direction : Direction.values()) {
                if (direction != context.face()) power = Math.max(power, level.getSignal(pos.relative(direction), direction));
            }
            return power;
        });
        if (state.hasAnalogOutputSignal()) sink.number("comparator", "", () -> state.getAnalogOutputSignal(level, pos));
    }

    private static int strongInto(Level level, BlockPos pos, Direction except) {
        int power = 0;
        for (Direction direction : Direction.values()) {
            if (direction != except) power = Math.max(power, level.getDirectSignal(pos.relative(direction), direction));
        }
        return power;
    }
}
