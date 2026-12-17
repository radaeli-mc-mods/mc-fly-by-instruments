package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** System Probe screen: the live reading and the player's settings, validated on the server. */
public final class SystemProbeNetwork {
    private SystemProbeNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(SystemProbeScreenPayload.TYPE, SystemProbeScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.SystemProbeScreen.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(SystemProbeActionPayload.TYPE, SystemProbeActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context.player())));
    }

    public static void open(ServerPlayer player, SystemProbeBlockEntity probe) {
        if (!PanelSpatial.canReach(player, probe)) return;
        PacketDistributor.sendToPlayer(player, snapshot(probe));
    }

    static SystemProbeScreenPayload snapshot(SystemProbeBlockEntity probe) {
        var config = probe.config();
        var reading = probe.reading();
        return new SystemProbeScreenPayload(probe.getBlockPos(), config.label(), probe.label(), config.mode().id(),
                config.cautionPercent(), config.warningPercent(), config.inverted(), reading.status().id(),
                reading.kind().id(), reading.amount(), reading.capacity(), probe.severity(), probe.outputPower(),
                config.filter().stream().map(Object::toString).collect(java.util.stream.Collectors.joining(",")));
    }

    /** Known item ids only (no air), at most nine: whatever a client sends, the filter stays valid. */
    static java.util.List<net.minecraft.resources.ResourceLocation> parseFilter(String text) {
        java.util.List<net.minecraft.resources.ResourceLocation> result = new java.util.ArrayList<>();
        for (String part : text.split(",")) {
            var id = net.minecraft.resources.ResourceLocation.tryParse(part.trim());
            if (id == null || !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id)
                    || net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id) == net.minecraft.world.item.Items.AIR) continue;
            result.add(id);
        }
        return SystemProbeConfig.normalizeFilter(result);
    }

    private static void handle(SystemProbeActionPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !serverPlayer.level().hasChunkAt(payload.position())
                || !(serverPlayer.level().getBlockEntity(payload.position()) instanceof SystemProbeBlockEntity probe)
                || !PanelSpatial.canReach(serverPlayer, probe)) return;
        SystemProbeConfig config = probe.config();
        switch (payload.action()) {
            case "label" -> probe.applyConfig(config.withLabel(payload.text()));
            case "mode" -> probe.applyConfig(config.withMode(SystemProbeConfig.Mode.byId(payload.text())));
            case "filter" -> probe.applyConfig(config.withFilter(parseFilter(payload.text())));
            case "thresholds" -> probe.applyConfig(config.withThresholds(payload.first(), payload.second()));
            case "inverted" -> probe.applyConfig(config.withInverted(payload.first() != 0));
            case "refresh" -> { }
            default -> { return; }
        }
        PacketDistributor.sendToPlayer(serverPlayer, snapshot(probe));
    }
}
