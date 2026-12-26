package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.io.IoManagerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** I/O Manager screen: the ports of its network, read only. */
public final class IoManagerNetwork {
    private IoManagerNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(IoManagerScreenPayload.TYPE, IoManagerScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.IoManagerScreen.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(IoManagerRefreshPayload.TYPE, IoManagerRefreshPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player && player.level().hasChunkAt(payload.position())
                            && player.level().getBlockEntity(payload.position()) instanceof IoManagerBlockEntity manager) {
                        open(player, manager);
                    }
                }));
    }

    public static void open(ServerPlayer player, IoManagerBlockEntity manager) {
        if (!PanelSpatial.canReach(player, manager)) return;
        PacketDistributor.sendToPlayer(player, snapshot(manager));
    }

    static IoManagerScreenPayload snapshot(IoManagerBlockEntity manager) {
        List<IoManagerScreenPayload.Port> ports = new ArrayList<>();
        for (IoPortBlockEntity port : sorted(IoPortBlockEntity.networkPorts(manager.getLevel(), manager.getBlockPos()))) {
            if (ports.size() == IoManagerScreenPayload.MAX_PORTS) break;
            List<IoChannelRow> rows = new ArrayList<>();
            var labels = port.publishedLabels();
            for (IoValue value : port.values()) rows.add(new IoChannelRow(value, labels.getOrDefault(value.channel(), "")));
            BlockState host = port.hostState();
            ports.add(new IoManagerScreenPayload.Port(port.getBlockPos(), port.name(),
                    host == null || host.isAir() ? "" : host.getBlock().getDescriptionId(), port.output().enabled(),
                    port.outputPower(), rows));
        }
        return new IoManagerScreenPayload(manager.getBlockPos(), ports);
    }

    /** Named ports first by name, then the rest by position, so the list does not jump between refreshes. */
    private static List<IoPortBlockEntity> sorted(List<IoPortBlockEntity> ports) {
        List<IoPortBlockEntity> result = new ArrayList<>(ports);
        result.sort(Comparator.<IoPortBlockEntity, Boolean>comparing(port -> port.name().isEmpty())
                .thenComparing(port -> port.name().toLowerCase(java.util.Locale.ROOT))
                .thenComparingLong(port -> port.getBlockPos().asLong()));
        return result;
    }
}
