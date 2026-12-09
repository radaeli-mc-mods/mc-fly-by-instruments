package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Gauge Module screen: which systems source a gauge follows, validated on the server. */
public final class GaugeNetwork {
    private GaugeNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(GaugeScreenPayload.TYPE, GaugeScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.GaugeScreen.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(GaugeActionPayload.TYPE, GaugeActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context.player())));
    }

    /** {@code owner} is the table that holds the gauge; the cell may be any of the gauge's own. */
    public static void open(ServerPlayer player, ModularTableBlockEntity owner, int column, int row) {
        if (!PanelSpatial.canReach(player, owner) || owner.gaugeSourceAt(column, row).isEmpty()) return;
        owner.refreshGauges();
        PacketDistributor.sendToPlayer(player, snapshot(owner, column, row));
    }

    static GaugeScreenPayload snapshot(ModularTableBlockEntity owner, int column, int row) {
        String source = owner.gaugeSourceAt(column, row).orElse(GaugeModuleLogic.AUTO);
        var module = owner.grid().at(column, row).orElseThrow();
        return new GaugeScreenPayload(owner.getBlockPos(), column, row, source,
                GaugeModuleLogic.withCurrent(owner.gaugeOptions(), source), owner.gaugeDisplayAt(column, row),
                module.variant(), owner.moduleToken(column, row));
    }

    private static void handle(GaugeActionPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !serverPlayer.level().hasChunkAt(payload.position())
                || !(serverPlayer.level().getBlockEntity(payload.position()) instanceof ModularTableBlockEntity owner)
                || !PanelSpatial.canReach(serverPlayer, owner)
                || owner.gaugeSourceAt(payload.column(), payload.row()).isEmpty()) return;
        switch (payload.action()) {
            case "source" -> {
                if (!owner.setGaugeSource(payload.column(), payload.row(), payload.source())) return;
            }
            case "refresh" -> owner.refreshGauges();
            default -> { return; }
        }
        PacketDistributor.sendToPlayer(serverPlayer, snapshot(owner, payload.column(), payload.row()));
    }
}
