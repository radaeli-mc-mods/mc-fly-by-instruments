package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;

/** I/O Port screen: everything the port reads, the labels and the output, validated on the server. */
public final class IoPortNetwork {
    private IoPortNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(IoPortScreenPayload.TYPE, IoPortScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.IoPortScreen.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(IoPortActionPayload.TYPE, IoPortActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context.player())));
    }

    public static void open(ServerPlayer player, IoPortBlockEntity port) {
        if (!PanelSpatial.canReach(player, port)) return;
        port.sample();
        PacketDistributor.sendToPlayer(player, snapshot(port, "", ""));
    }

    static IoPortScreenPayload snapshot(IoPortBlockEntity port, String error, String errorArg) {
        List<IoChannelRow> rows = new ArrayList<>();
        for (IoValue value : port.values()) rows.add(new IoChannelRow(value, port.label(value.channel())));
        BlockState host = port.hostState();
        var output = port.output();
        return new IoPortScreenPayload(port.getBlockPos(), port.name(),
                host == null || host.isAir() ? "" : host.getBlock().getDescriptionId(), rows, output.enabled(),
                output.manual(), output.safe(), output.source().ordinal(), port.outputPower(), error, errorArg);
    }

    private static void handle(IoPortActionPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !serverPlayer.level().hasChunkAt(payload.position())
                || !(serverPlayer.level().getBlockEntity(payload.position()) instanceof IoPortBlockEntity port)
                || !PanelSpatial.canReach(serverPlayer, port)) return;
        String error = "";
        String errorArg = "";
        switch (payload.action()) {
            case "name" -> port.setName(payload.text());
            case "label" -> {
                var result = port.setLabel(payload.channel(), payload.text());
                if (!result.ok()) {
                    error = result.status().name().toLowerCase(java.util.Locale.ROOT);
                    errorArg = result.holder();
                }
            }
            case "enabled" -> port.setOutputEnabled(payload.value() != 0);
            case "manual" -> port.setManualOutput(payload.value());
            case "safe" -> port.setSafeOutput(payload.value());
            case "refresh" -> { }
            default -> { return; }
        }
        PacketDistributor.sendToPlayer(serverPlayer, snapshot(port, error, errorArg));
    }
}
