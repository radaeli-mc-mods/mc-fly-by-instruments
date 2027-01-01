package com.radaeli.aeronauticsflybyinstruments.io.flow;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Something wrong with a flow.
 *
 * @param node   0 when it is about the whole flow
 * @param detail the pin or the number it is about, or ""
 */
public record FlowProblem(Code code, String flow, int node, String detail) {
    public enum Code {
        TOO_MANY_NODES(true), WRONG_TYPE(true), LOOP(true), TWO_NEXT(true), NO_VARIABLE(true), NO_SUBFLOW(true), SUBFLOW_LOOP(true),
        NO_DEVICE(false), DEVICE_MISSING(false), PIN_MISSING(false), NOT_CONNECTED(false), NEVER_RUNS(false),
        NOTHING_NEXT(false), NOTHING_TO_DO(false), TWO_WRITES(false), LOCKED(false), UNKNOWN_TYPE(false), NO_OPTION(false);

        /** Keeps the flow from being applied. */
        public final boolean blocks;

        Code(boolean blocks) {
            this.blocks = blocks;
        }
    }

    public static final StreamCodec<ByteBuf, FlowProblem> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Code.values()[i], Code::ordinal), FlowProblem::code,
            ByteBufCodecs.STRING_UTF8, FlowProblem::flow, ByteBufCodecs.VAR_INT, FlowProblem::node,
            ByteBufCodecs.STRING_UTF8, FlowProblem::detail, FlowProblem::new);
}
