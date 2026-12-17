package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.Optional;

/** Navigation Display: the live display feed, and the configuration screen with its actions. */
public final class NavDisplayNetwork {
    private NavDisplayNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(NavDisplayPayload.TYPE, NavDisplayPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.NavDisplayClient.accept(payload);
                    }
                }));
        registrar.playToClient(NavDisplayScreenPayload.TYPE, NavDisplayScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.NavDisplayClient.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(NavDisplayActionPayload.TYPE, NavDisplayActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context.player())));
    }

    /** Opens the screen of the module whose origin cell is {@code column}/{@code row} of {@code table}. */
    public static void open(ServerPlayer player, ModularTableBlockEntity table, int column, int row) {
        if (!TableInteraction.canReach(player, table)) return;
        send(player, table, column, row);
    }

    private static void send(ServerPlayer player, ModularTableBlockEntity table, int column, int row) {
        var data = table.navDisplayAt(column, row).orElse(null);
        var token = table.moduleToken(column, row);
        var module = table.grid().at(column, row).orElse(null);
        if (data == null || token == null || module == null) return;
        PacketDistributor.sendToPlayer(player, screen(table, column, row, data, token, module.variant(),
                table.navSample(column, row), table.navFmsChoices()));
    }

    /** The screen payload for a sample and the FMS modules on offer; pure, so the tests build it without a world. */
    static NavDisplayScreenPayload screen(ModularTableBlockEntity table, int column, int row, NavDisplayData data,
                                          java.util.UUID token, String variant, NavDisplayFeed.Sample sample,
                                          List<ModularTableBlockEntity.NavFmsChoice> choices) {
        return screen(table.getBlockPos(), column, row, data, token, variant, sample, choices);
    }

    static NavDisplayScreenPayload screen(BlockPos position, int column, int row, NavDisplayData data,
                                          java.util.UUID token, String variant, NavDisplayFeed.Sample sample,
                                          List<ModularTableBlockEntity.NavFmsChoice> choices) {
        var active = sample.active();
        return new NavDisplayScreenPayload(position, column, row, token, sample.status().id(),
                sample.attitude().id(), sample.velocity().id(), sample.fms().id(), sample.heading(),
                data.mode().id(), data.orientation().id(), data.range(), data.cdiScale(), data.displayMode().id(),
                active == null ? "" : active.name(), active == null ? Double.NaN : active.distance(),
                sample.groundSpeed(), sample.eta(), sample.crossTrack(), data.fmsLink(),
                choices.stream().limit(NavDisplayScreenPayload.MAX_CHOICES)
                        .map(choice -> new NavDisplayScreenPayload.Choice(choice.id(), choice.table(), choice.column(),
                                choice.row(), choice.waypoint(), choice.onPanel())).toList(),
                variant, NavDisplayPayload.terrain(data.terrain(), sample.terrainSource(), sample.terrainAlert()));
    }

    private static void handle(NavDisplayActionPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        BlockPos position = payload.position();
        if (payload.column() < 0 || payload.column() >= PanelGrid.SIZE
                || payload.row() < 0 || payload.row() >= PanelGrid.SIZE
                || !serverPlayer.level().hasChunkAt(position)
                || !(serverPlayer.level().getBlockEntity(position) instanceof ModularTableBlockEntity table)
                || !TableInteraction.canReach(serverPlayer, table)
                || !payload.interactionToken().equals(table.moduleToken(payload.column(), payload.row()))
                || table.navDisplayAt(payload.column(), payload.row()).isEmpty()) return;
        if (!apply(table, payload.column(), payload.row(), payload.action(), payload.value(), payload.fms())) return;
        // Every action answers with the fresh state, so the open screen never shows a stale choice.
        send(serverPlayer, table, payload.column(), payload.row());
    }

    /** Applies one action the screen asked for; false for an action or value the display does not offer. */
    static boolean apply(ModularTableBlockEntity table, int column, int row, String action, int value,
                         Optional<java.util.UUID> fms) {
        switch (action) {
            case "mode" -> {
                if (value < 0 || value >= NavDisplayData.Mode.values().length) return false;
                table.setNavMode(column, row, NavDisplayData.Mode.values()[value]);
            }
            case "orientation" -> {
                if (value < 0 || value >= NavDisplayData.Orientation.values().length) return false;
                table.setNavOrientation(column, row, NavDisplayData.Orientation.values()[value]);
            }
            case "range" -> {
                if (!table.setNavRange(column, row, value)) return false;
            }
            case "cdi" -> {
                if (!table.setNavCdiScale(column, row, value)) return false;
            }
            case "fms" -> {
                // A link must name an FMS the display could follow; the empty one gives it back to automatic.
                if (fms.isPresent() && table.navFmsChoices().stream().noneMatch(choice -> choice.id().equals(fms.get()))) {
                    return false;
                }
                table.setNavFmsLink(column, row, fms.orElse(null));
            }
            case "terrain" -> {
                if (value != 0 && value != 1) return false;
                table.setNavTerrain(column, row, value == 1);
            }
            case "display_auto" -> table.setNavDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.AUTO);
            case "display_day" -> table.setNavDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.DAY);
            case "display_night" -> table.setNavDisplayMode(column, row, AttitudeIndicatorData.DisplayMode.NIGHT);
            case "refresh" -> { }
            default -> { return false; }
        }
        return true;
    }
}
