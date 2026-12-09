package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Payloads and handlers for configuring cockpit input modules (switch, button, dial). */
public final class PanelInputNetwork {
    private PanelInputNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(PanelInputScreenPayload.TYPE, PanelInputScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.PanelClient.openInput(payload);
                    }
                }));
        registrar.playToServer(ConfigurePanelInputPayload.TYPE, ConfigurePanelInputPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) handle(payload, player);
                }));
    }

    public static void open(ServerPlayer player, ModularTableBlockEntity clicked, TablePanel.Placed placed) {
        if (placed == null || !TableInteraction.canReach(player, clicked)) return;
        var module = placed.module();
        if (!PanelInputData.isInputType(module.type())) return;
        var owner = placed.owner();
        var data = owner.inputDataAt(module.column(), module.row()).orElse(null);
        var token = owner.moduleToken(module.column(), module.row());
        if (data == null || token == null) return;
        PacketDistributor.sendToPlayer(player, new PanelInputScreenPayload(
                clicked.getBlockPos(), placed.column(), placed.row(), module.type(), data,
                owner.isButtonPressed(module), token, module.variant(), owner.getBlockPos(),
                module.column(), module.row()));
    }

    private static void handle(ConfigurePanelInputPayload p, ServerPlayer player) {
        int limit = PanelGrid.SIZE * TablePanel.MAX_TABLES;
        if (p.column() < 0 || p.column() >= limit || p.row() < 0 || p.row() >= limit
                || !player.level().hasChunkAt(p.position())
                || !(player.level().getBlockEntity(p.position()) instanceof ModularTableBlockEntity clicked)
                || !TableInteraction.canReach(player, clicked)) return;
        var panel = TablePanel.of(clicked);
        var placed = panel.at(p.column(), p.row()).orElse(null);
        if (placed == null || !PanelInputData.isInputType(placed.module().type())) return;
        var owner = placed.owner();
        int col = placed.module().column();
        int row = placed.module().row();
        var expectedToken = owner.moduleToken(col, row);
        if (expectedToken == null || !expectedToken.equals(p.interactionToken())) return;
        if (owner.configureInputModule(col, row, p.data())) {
            open(player, clicked, panel.at(p.column(), p.row()).orElse(null));
        }
    }
}
