package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleFeed;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.UUID;

/** Altimeter Module and Vertical Speed Indicator: the live display feed, and the configuration screen with its actions. */
public final class AltitudeModuleNetwork {
    private AltitudeModuleNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(AltitudeDisplayPayload.TYPE, AltitudeDisplayPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayClient.accept(payload);
                    }
                }));
        registrar.playToClient(AltitudeModuleScreenPayload.TYPE, AltitudeModuleScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayClient.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(AltitudeModuleActionPayload.TYPE, AltitudeModuleActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context.player())));
    }

    /**
     * What the screen sends to change a setting: the same addressing as the screen payload it was opened with
     * ({@link AltitudeModuleActionPayload} lists the actions). Client side.
     */
    public static void sendAction(AltitudeModuleScreenPayload screen, String action, int value) {
        PacketDistributor.sendToServer(new AltitudeModuleActionPayload(screen.position(), screen.column(), screen.row(),
                screen.interactionToken(), action, value));
    }

    /** Opens the screen of the module whose origin cell is {@code column}/{@code row} of {@code table}. */
    public static void open(ServerPlayer player, ModularTableBlockEntity table, int column, int row) {
        if (!TableInteraction.canReach(player, table)) return;
        send(player, table, column, row);
    }

    private static void send(ServerPlayer player, ModularTableBlockEntity table, int column, int row) {
        var data = table.altitudeModuleAt(column, row).orElse(null);
        var token = table.moduleToken(column, row);
        var module = table.grid().at(column, row).orElse(null);
        if (data == null || token == null || module == null) return;
        PacketDistributor.sendToPlayer(player, screen(table.getBlockPos(), column, row, data, token, module.variant(),
                table.altitudeSample(column, row)));
    }

    /** The screen payload for a sample; pure, so the tests build it without a world. */
    static AltitudeModuleScreenPayload screen(BlockPos position, int column, int row, AltitudeModuleData data,
                                              UUID token, String variant, AltitudeModuleFeed.Sample sample) {
        return new AltitudeModuleScreenPayload(position, column, row, token, data.kind().id(), sample.status().id(),
                sample.attitude().id(), sample.altitude(), sample.verticalSpeed(), data.reference().id(),
                data.fieldElevation(), data.selectedAltitude(), data.alertEnabled(), sample.alert().id(),
                data.unit().id(), data.displayMode().id(), variant);
    }

    private static void handle(AltitudeModuleActionPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        BlockPos position = payload.position();
        if (payload.column() < 0 || payload.column() >= PanelGrid.SIZE
                || payload.row() < 0 || payload.row() >= PanelGrid.SIZE
                || !serverPlayer.level().hasChunkAt(position)
                || !(serverPlayer.level().getBlockEntity(position) instanceof ModularTableBlockEntity table)
                || !TableInteraction.canReach(serverPlayer, table)
                || !payload.interactionToken().equals(table.moduleToken(payload.column(), payload.row()))
                || table.altitudeModuleAt(payload.column(), payload.row()).isEmpty()) return;
        if (!apply(table, payload.column(), payload.row(), payload.action(), payload.value())) return;
        // Every action answers with the fresh state, so the open screen never shows a stale choice.
        send(serverPlayer, table, payload.column(), payload.row());
    }

    /** Applies one action the screen asked for; false for an action or value the module does not offer. */
    static boolean apply(ModularTableBlockEntity table, int column, int row, String action, int value) {
        switch (action) {
            case "reference" -> {
                if (value < 0 || value >= AltitudeModuleData.Reference.values().length) return false;
                table.setAltitudeReference(column, row, AltitudeModuleData.Reference.values()[value]);
            }
            case "field_elevation" -> {
                if (!table.setAltitudeFieldElevation(column, row, value)) return false;
            }
            case "field_here" -> {
                // Zero on the runway: the field becomes where the aircraft is now. Needs an altitude to take.
                double raw = table.altitudeSample(column, row).rawAltitude();
                if (!Double.isFinite(raw) || !table.setAltitudeFieldElevation(column, row, (int) Math.round(raw))) {
                    return false;
                }
            }
            case "selected_altitude" -> {
                if (!table.setAltitudeSelected(column, row, value)) return false;
            }
            case "alert" -> {
                if (value != 0 && value != 1) return false;
                table.setAltitudeAlert(column, row, value == 1);
            }
            case "unit" -> {
                if (value < 0 || value >= AltitudeModuleData.Unit.values().length) return false;
                table.setAltitudeUnit(column, row, AltitudeModuleData.Unit.values()[value]);
            }
            case "display_auto" -> table.setAltitudeDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.AUTO);
            case "display_day" -> table.setAltitudeDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.DAY);
            case "display_night" -> table.setAltitudeDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.NIGHT);
            case "refresh" -> { }
            default -> { return false; }
        }
        return true;
    }
}
