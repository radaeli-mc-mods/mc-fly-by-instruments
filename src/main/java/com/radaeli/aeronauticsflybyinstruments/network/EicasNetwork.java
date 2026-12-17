package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.EicasPanel;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The EICAS screens on the wire (docs/eicas-plan.md §6.2): readings out to everyone watching, the layout on request,
 * the editor and its edits and quick actions in.
 */
public final class EicasNetwork {
    private EicasNetwork() {}

    /** A client may ask for the same screen's layout once a second. */
    static final long LAYOUT_REQUEST_TICKS = 20;
    /** How far a player may watch a screen and ask for its layout (blocks, squared). */
    private static final double SIGHT_SQUARED = 128.0 * 128.0;
    /** How far from the master's table the editor still applies (blocks, squared): the screen may span tables. */
    private static final double EDIT_REACH_SQUARED = 12.0 * 12.0;
    private static final Map<String, Long> LAST_REQUEST = new HashMap<>();

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(EicasReadingsPayload.TYPE, EicasReadingsPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.EicasClient.accept(payload);
                    }
                }));
        registrar.playToClient(EicasLayoutPayload.TYPE, EicasLayoutPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.EicasClient.accept(payload);
                    }
                }));
        registrar.playToClient(EicasScreenPayload.TYPE, EicasScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.EicasEditorScreen.open(payload);
                    }
                }));
        registrar.playToClient(EicasEditResultPayload.TYPE, EicasEditResultPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.EicasClient.accept(payload);
                    }
                }));
        registrar.playToServer(EicasLayoutRequestPayload.TYPE, EicasLayoutRequestPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context)));
        registrar.playToServer(EicasEditPayload.TYPE, EicasEditPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context)));
        registrar.playToServer(EicasActionPayload.TYPE, EicasActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context)));
    }

    // ---- server -> clients -------------------------------------------------------------------------------------

    /** Tells the players tracking the table what a screen shows now. */
    public static void broadcast(ServerLevel level, BlockPos table, int column, int row, EicasSampling.Sample sample) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(table),
                EicasReadingsPayload.of(table, column, row, sample));
    }

    /**
     * Sneak + R-Click on a tile: opens the editor of the screen it belongs to. {@code hit} is the tile in the frame
     * of {@code clicked}, the table that was clicked (it may belong to a table before it).
     */
    public static void open(ServerPlayer player, ModularTableBlockEntity clicked, TablePanel.Placed hit) {
        if (!TableInteraction.canReach(player, clicked)) return;
        var panel = TablePanel.of(clicked);
        var tile = panel.toPanel(clicked, hit);
        var screen = EicasPanel.screenAt(panel, tile.column(), tile.row()).orElse(null);
        if (screen == null) return;
        send(player, screen);
    }

    /** Sends the player the editor of this screen, with the slot grid it has now. */
    private static void send(ServerPlayer player, EicasPanel.Screen screen) {
        var owner = screen.owner();
        var token = owner.moduleToken(screen.master().column(), screen.master().row());
        if (token == null) return;
        var layout = owner.eicasDataAt(screen.master().column(), screen.master().row())
                .orElse(EicasScreenData.EMPTY);
        var sources = owner.systemSources(player.serverLevel(), player.serverLevel().getGameTime());
        PacketDistributor.sendToPlayer(player, screen(owner.getBlockPos(), screen.master().column(),
                screen.master().row(), token, layout, screen.slots(), screen.width(), screen.height(),
                screen.variant(), EicasPanel.limits(), sources));
    }

    /** The screen payload; pure, so the tests build it without a world. */
    static EicasScreenPayload screen(BlockPos position, int column, int row, UUID token, EicasScreenData layout,
                                     com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLayout.Slots slots,
                                     int cellsW, int cellsH, String variant, EicasScreenData.Limits limits,
                                     List<SystemSource> sources) {
        return new EicasScreenPayload(position, column, row, token, layout, slots.width(), slots.height(), cellsW,
                cellsH, variant, limits, sourceOptions(sources));
    }

    /** The sources a widget may follow: {@link GaugeModuleLogic#options} with where each one is. */
    public static List<EicasScreenPayload.Source> sourceOptions(List<SystemSource> sources) {
        Map<String, SystemSource> first = new HashMap<>();
        for (var source : sources) first.putIfAbsent(GaugeModuleLogic.key(source).toLowerCase(java.util.Locale.ROOT),
                source);
        List<EicasScreenPayload.Source> result = new ArrayList<>();
        for (var option : GaugeModuleLogic.options(sources)) {
            var at = first.get(option.key().toLowerCase(java.util.Locale.ROOT));
            result.add(new EicasScreenPayload.Source(option.key(), option.label(), option.kind(), option.status(),
                    at != null, at == null ? 0 : at.x(), at == null ? 0 : at.y(), at == null ? 0 : at.z()));
        }
        return List.copyOf(result);
    }

    // ---- clients -> server -------------------------------------------------------------------------------------

    private static ModularTableBlockEntity table(ServerPlayer player, BlockPos position, int column, int row) {
        if (column < 0 || column >= PanelGrid.SIZE || row < 0 || row >= PanelGrid.SIZE
                || !player.level().hasChunkAt(position)) return null;
        return player.level().getBlockEntity(position) instanceof ModularTableBlockEntity found ? found : null;
    }

    private static boolean within(ServerPlayer player, ModularTableBlockEntity table, double squared) {
        return player.level() == table.getLevel()
                && PanelSpatial.entityWorldPosition(player).distanceToSqr(PanelSpatial.tableWorldPosition(table)) <= squared;
    }

    /** The screen the table masters at this origin cell right now, or null. */
    private static EicasPanel.Screen mastered(ModularTableBlockEntity table, int column, int row) {
        return EicasPanel.masteredAt(TablePanel.of(table), table, column, row).orElse(null);
    }

    static void handle(EicasLayoutRequestPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        var table = table(player, payload.position(), payload.column(), payload.row());
        if (table == null || !within(player, table, SIGHT_SQUARED)) return;
        var layout = table.eicasDataAt(payload.column(), payload.row()).orElse(null);
        if (layout == null || !allowRequest(player.getUUID(), payload, player.level().getGameTime())) return;
        PacketDistributor.sendToPlayer(player,
                new EicasLayoutPayload(payload.position(), payload.column(), payload.row(), layout));
    }

    /** Whether a layout request is the first of this player for this screen in the last second. */
    static boolean allowRequest(UUID player, EicasLayoutRequestPayload payload, long now) {
        synchronized (LAST_REQUEST) {
            if (LAST_REQUEST.size() > 4096) LAST_REQUEST.values().removeIf(at -> now - at > LAYOUT_REQUEST_TICKS);
            String key = player + "|" + payload.position().asLong() + "|" + payload.column() + "|" + payload.row();
            Long last = LAST_REQUEST.get(key);
            if (last != null && now >= last && now - last < LAYOUT_REQUEST_TICKS) return false;
            LAST_REQUEST.put(key, now);
            return true;
        }
    }

    static void handle(EicasEditPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        var table = table(player, payload.position(), payload.column(), payload.row());
        if (table == null) return;
        var reply = edit(player, table, payload);
        PacketDistributor.sendToPlayer(player, reply);
    }

    /** Checks and applies an edit; the answer carries the stored layout or the reason it was refused. */
    static EicasEditResultPayload edit(ServerPlayer player, ModularTableBlockEntity table, EicasEditPayload payload) {
        var held = table.eicasDataAt(payload.column(), payload.row()).orElse(EicasScreenData.EMPTY);
        if (!within(player, table, EDIT_REACH_SQUARED)) return refuse(payload, "out of reach", held);
        if (!payload.token().equals(table.moduleToken(payload.column(), payload.row()))) {
            return refuse(payload, "the tile was replaced: open the editor again", held);
        }
        if (mastered(table, payload.column(), payload.row()) == null) {
            return refuse(payload, "this tile is no longer the master of a screen", held);
        }
        return applyEdit(table, payload, held);
    }

    /** The validation and the store of an edit, without the player checks (the tests call this one). */
    static EicasEditResultPayload applyEdit(ModularTableBlockEntity table, EicasEditPayload payload,
                                            EicasScreenData held) {
        var verdict = payload.layout().validate(EicasPanel.limits());
        if (!verdict.ok()) return refuse(payload, verdict.reason(), held);
        var stored = table.applyEicasEdit(payload.column(), payload.row(), payload.layout());
        return new EicasEditResultPayload(payload.position(), payload.column(), payload.row(), true, "", stored);
    }

    private static EicasEditResultPayload refuse(EicasEditPayload payload, String reason, EicasScreenData held) {
        return new EicasEditResultPayload(payload.position(), payload.column(), payload.row(), false, reason, held);
    }

    static void handle(EicasActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        var table = table(player, payload.position(), payload.column(), payload.row());
        if (table == null || !within(player, table, EDIT_REACH_SQUARED)
                || mastered(table, payload.column(), payload.row()) == null) return;
        if (apply(table, payload) && payload.action() == EicasActionPayload.Action.TURN) {
            var turned = mastered(table, payload.column(), payload.row());
            if (turned != null) send(player, turned);
        }
    }

    /** One quick action; false for a value the screen does not offer. */
    static boolean apply(ModularTableBlockEntity table, EicasActionPayload payload) {
        return switch (payload.action()) {
            case PAGE -> table.setEicasPage(payload.column(), payload.row(), payload.value());
            case AUTO_PAGE -> table.setEicasAutoPage(payload.column(), payload.row(), payload.value() != 0);
            case MODE -> payload.value() >= 0 && payload.value() < EicasScreenData.DisplayMode.values().length
                    && table.setEicasMode(payload.column(), payload.row(),
                    EicasScreenData.DisplayMode.values()[payload.value()]);
            case TURN -> (payload.value() == 1 || payload.value() == -1)
                    && table.turnEicasMaster(payload.column(), payload.row(), payload.value());
        };
    }

    // ---- client side senders (the editor and the header click go through EicasClient) ---------------------------

    public static void sendToServer(net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    /**
     * R-Click on a screen's face, client side: lets the client turn it into a tab pick. Called by the table block,
     * which runs on both sides.
     */
    public static void clientClick(ModularTableBlockEntity table, TablePanel.Placed hit,
                                   net.minecraft.world.phys.BlockHitResult click) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.radaeli.aeronauticsflybyinstruments.client.EicasClient.onClick(table, hit, click);
        }
    }
}
