package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Live snapshot for the Avionics Computer screen: overall state, sensors with roles, the GPWS functions, and the
 * systems sources and alerts. The open screen asks for a fresh one every half second.
 */
public record AvionicsComputerScreenPayload(BlockPos position, String state, String alert, String sensitivity,
                                            String phase, String network, List<SensorLine> sensors,
                                            List<FunctionLine> functions, List<SystemLine> systems,
                                            List<FunctionLine> systemAlerts, boolean lowAltitude)
        implements CustomPacketPayload {
    public static final Type<AvionicsComputerScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "avionics_computer_screen"));
    public static final StreamCodec<ByteBuf, AvionicsComputerScreenPayload> STREAM_CODEC = StreamCodec.of(
            AvionicsComputerScreenPayload::encode, AvionicsComputerScreenPayload::decode);
    private static final int MAX_LINES = 64;

    /** {@code value} is NaN when the sensor has no usable reading. */
    public record SensorLine(String type, String role, String status, double value, String issue) {}

    /** {@code state}: inactive, active, unavailable or inhibited; {@code reason} explains unavailable. */
    public record FunctionLine(String id, String state, String severity, String reason) {}

    /**
     * One systems source: a System Probe ({@code label} its alert name), a Stressometer or a Speedometer.
     * {@code ratio}, {@code value} and {@code capacity} are NaN where they do not apply.
     */
    public record SystemLine(String type, String label, String status, String kind, double ratio, double value,
                             double capacity, String unit, int severity) {}

    public AvionicsComputerScreenPayload(BlockPos position, String state, String alert, String sensitivity,
                                         String phase, String network, List<SensorLine> sensors,
                                         List<FunctionLine> functions) {
        this(position, state, alert, sensitivity, phase, network, sensors, functions, List.of(), List.of(), false);
    }

    public AvionicsComputerScreenPayload {
        position = position.immutable();
        sensors = List.copyOf(sensors);
        functions = List.copyOf(functions);
        systems = systems == null ? List.of() : List.copyOf(systems);
        systemAlerts = systemAlerts == null ? List.of() : List.copyOf(systemAlerts);
    }

    private static void encode(ByteBuf buf, AvionicsComputerScreenPayload p) {
        BlockPos.STREAM_CODEC.encode(buf, p.position);
        for (String value : List.of(p.state, p.alert, p.sensitivity, p.phase, p.network)) {
            ByteBufCodecs.STRING_UTF8.encode(buf, value);
        }
        ByteBufCodecs.VAR_INT.encode(buf, Math.min(MAX_LINES, p.sensors.size()));
        for (SensorLine line : p.sensors.subList(0, Math.min(MAX_LINES, p.sensors.size()))) {
            ByteBufCodecs.STRING_UTF8.encode(buf, line.type());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.role());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.status());
            buf.writeDouble(line.value());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.issue());
        }
        ByteBufCodecs.VAR_INT.encode(buf, Math.min(MAX_LINES, p.functions.size()));
        for (FunctionLine line : p.functions.subList(0, Math.min(MAX_LINES, p.functions.size()))) {
            ByteBufCodecs.STRING_UTF8.encode(buf, line.id());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.state());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.severity());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.reason());
        }
        ByteBufCodecs.VAR_INT.encode(buf, Math.min(MAX_LINES, p.systems.size()));
        for (SystemLine line : p.systems.subList(0, Math.min(MAX_LINES, p.systems.size()))) {
            ByteBufCodecs.STRING_UTF8.encode(buf, line.type());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.label());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.status());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.kind());
            buf.writeDouble(line.ratio());
            buf.writeDouble(line.value());
            buf.writeDouble(line.capacity());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.unit());
            ByteBufCodecs.VAR_INT.encode(buf, line.severity());
        }
        ByteBufCodecs.VAR_INT.encode(buf, Math.min(MAX_LINES, p.systemAlerts.size()));
        for (FunctionLine line : p.systemAlerts.subList(0, Math.min(MAX_LINES, p.systemAlerts.size()))) {
            ByteBufCodecs.STRING_UTF8.encode(buf, line.id());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.state());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.severity());
            ByteBufCodecs.STRING_UTF8.encode(buf, line.reason());
        }
        buf.writeBoolean(p.lowAltitude);
    }

    private static AvionicsComputerScreenPayload decode(ByteBuf buf) {
        BlockPos position = BlockPos.STREAM_CODEC.decode(buf);
        String state = ByteBufCodecs.STRING_UTF8.decode(buf);
        String alert = ByteBufCodecs.STRING_UTF8.decode(buf);
        String sensitivity = ByteBufCodecs.STRING_UTF8.decode(buf);
        String phase = ByteBufCodecs.STRING_UTF8.decode(buf);
        String network = ByteBufCodecs.STRING_UTF8.decode(buf);
        int sensorCount = Math.min(MAX_LINES, ByteBufCodecs.VAR_INT.decode(buf));
        List<SensorLine> sensors = new ArrayList<>();
        for (int index = 0; index < sensorCount; index++) {
            sensors.add(new SensorLine(ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), buf.readDouble(), ByteBufCodecs.STRING_UTF8.decode(buf)));
        }
        int functionCount = Math.min(MAX_LINES, ByteBufCodecs.VAR_INT.decode(buf));
        List<FunctionLine> functions = new ArrayList<>();
        for (int index = 0; index < functionCount; index++) {
            functions.add(new FunctionLine(ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf)));
        }
        int systemCount = Math.min(MAX_LINES, ByteBufCodecs.VAR_INT.decode(buf));
        List<SystemLine> systems = new ArrayList<>();
        for (int index = 0; index < systemCount; index++) {
            systems.add(new SystemLine(ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf)));
        }
        int alertCount = Math.min(MAX_LINES, ByteBufCodecs.VAR_INT.decode(buf));
        List<FunctionLine> systemAlerts = new ArrayList<>();
        for (int index = 0; index < alertCount; index++) {
            systemAlerts.add(new FunctionLine(ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf)));
        }
        return new AvionicsComputerScreenPayload(position, state, alert, sensitivity, phase, network, sensors,
                functions, systems, systemAlerts, buf.readBoolean());
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
