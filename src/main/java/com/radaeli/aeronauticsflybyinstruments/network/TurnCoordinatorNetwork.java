package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorData;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorFeed;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.UUID;

/** Turn Coordinator: the live display feed, and the configuration screen with its actions. */
public final class TurnCoordinatorNetwork {
    private TurnCoordinatorNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(TurnCoordinatorDisplayPayload.TYPE, TurnCoordinatorDisplayPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.TurnCoordinatorDisplayClient.accept(payload);
                    }
                }));
        registrar.playToClient(TurnCoordinatorScreenPayload.TYPE, TurnCoordinatorScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.TurnCoordinatorDisplayClient.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(TurnCoordinatorActionPayload.TYPE, TurnCoordinatorActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context.player())));
    }

    /** What the screen sends to change a setting: the same addressing as the screen payload it was opened with. Client side. */
    public static void sendAction(TurnCoordinatorScreenPayload screen, String action, int value) {
        PacketDistributor.sendToServer(new TurnCoordinatorActionPayload(screen.position(), screen.column(),
                screen.row(), screen.interactionToken(), action, value));
    }

    /** Opens the screen of the module whose origin cell is {@code column}/{@code row} of {@code table}. */
    public static void open(ServerPlayer player, ModularTableBlockEntity table, int column, int row) {
        if (!TableInteraction.canReach(player, table)) return;
        send(player, table, column, row);
    }

    private static void send(ServerPlayer player, ModularTableBlockEntity table, int column, int row) {
        var data = table.turnCoordinatorAt(column, row).orElse(null);
        var token = table.moduleToken(column, row);
        var module = table.grid().at(column, row).orElse(null);
        if (data == null || token == null || module == null) return;
        PacketDistributor.sendToPlayer(player, screen(table.getBlockPos(), column, row, data, token, module.variant(),
                table.turnCoordinatorSample(column, row)));
    }

    /** The screen payload for a sample; pure, so the tests build it without a world. */
    static TurnCoordinatorScreenPayload screen(BlockPos position, int column, int row, TurnCoordinatorData data,
                                               UUID token, String variant, TurnCoordinatorFeed.Sample sample) {
        return new TurnCoordinatorScreenPayload(position, column, row, token, sample.status().id(),
                sample.attitude().id(), sample.turnRate(), sample.slip(), data.standardRate(),
                data.displayMode().id(), variant);
    }

    private static void handle(TurnCoordinatorActionPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        BlockPos position = payload.position();
        if (payload.column() < 0 || payload.column() >= PanelGrid.SIZE
                || payload.row() < 0 || payload.row() >= PanelGrid.SIZE
                || !serverPlayer.level().hasChunkAt(position)
                || !(serverPlayer.level().getBlockEntity(position) instanceof ModularTableBlockEntity table)
                || !TableInteraction.canReach(serverPlayer, table)
                || !payload.interactionToken().equals(table.moduleToken(payload.column(), payload.row()))
                || table.turnCoordinatorAt(payload.column(), payload.row()).isEmpty()) return;
        if (!apply(table, payload.column(), payload.row(), payload.action(), payload.value())) return;
        // Every action answers with the fresh state, so the open screen never shows a stale choice.
        send(serverPlayer, table, payload.column(), payload.row());
    }

    /** Applies one action the screen asked for; false for an action or value the module does not offer. */
    static boolean apply(ModularTableBlockEntity table, int column, int row, String action, int value) {
        switch (action) {
            case "standard_rate" -> {
                // Tenths of a degree per second, on the step the screen offers.
                if (value % 5 != 0 || !table.setTurnStandardRate(column, row, value / 10.0)) return false;
            }
            case "display_auto" -> table.setTurnDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.AUTO);
            case "display_day" -> table.setTurnDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.DAY);
            case "display_night" -> table.setTurnDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.NIGHT);
            case "refresh" -> { }
            default -> { return false; }
        }
        return true;
    }
}
