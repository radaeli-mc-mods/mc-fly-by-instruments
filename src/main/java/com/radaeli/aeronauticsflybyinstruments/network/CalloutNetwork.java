package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.AuralWarningData;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputActions;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.aeronauticsflybyinstruments.sound.Callout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Callouts and the Aural Warning Module screen. The server decides what is said and by which module; clients only
 * play it at the module, following the table (and its aircraft), and cut it when told.
 */
public final class CalloutNetwork {
    private CalloutNetwork() {}

    /** Players this much past a module's range still get its stop (they may have walked out mid-word). */
    private static final double STOP_MARGIN = 16;
    /** The screen's test button speaks at most once a second per player. */
    private static final int TEST_COOLDOWN_TICKS = 20;
    private static final Map<UUID, Long> LAST_TEST = new WeakHashMap<>();
    private static int testUtterance = Integer.MIN_VALUE / 2;

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(CalloutPlayPayload.TYPE, CalloutPlayPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.CalloutAudio.play(payload);
                    }
                }));
        registrar.playToClient(CalloutStopPayload.TYPE, CalloutStopPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.CalloutAudio.stop(payload);
                    }
                }));
        registrar.playToClient(AuralWarningScreenPayload.TYPE, AuralWarningScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.AuralWarningScreen.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(AuralWarningActionPayload.TYPE, AuralWarningActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context.player())));
    }

    // --- Playback ------------------------------------------------------------------------------

    /** Speaks {@code callout} from the module at {@code column}/{@code row} of {@code table} to every player in range. */
    public static void play(ServerLevel level, BlockPos table, int column, int row, Callout callout, int volume,
                            int range, int utterance) {
        Vec3 source = moduleSource(level, table, column, row);
        if (source == null || volume <= 0) return;
        var payload = new CalloutPlayPayload(table, column, row, callout.id(), volume, range, utterance);
        for (ServerPlayer player : level.players()) {
            if (PanelSpatial.entityWorldPosition(player).distanceTo(source) < range) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    /** Cuts {@code utterance} for every player who may be hearing it. */
    public static void stop(ServerLevel level, BlockPos table, int column, int row, int range, int utterance) {
        Vec3 source = moduleSource(level, table, column, row);
        var payload = new CalloutStopPayload(utterance);
        for (ServerPlayer player : level.players()) {
            if (source == null || PanelSpatial.entityWorldPosition(player).distanceTo(source) < range + STOP_MARGIN) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    private static Vec3 moduleSource(ServerLevel level, BlockPos table, int column, int row) {
        if (!level.hasChunkAt(table) || !(level.getBlockEntity(table) instanceof ModularTableBlockEntity owner)) {
            return null;
        }
        return owner.grid().at(column, row).filter(module -> module.type().equals(ModularTableBlockEntity.AURAL_WARNING))
                .map(module -> PanelSpatial.moduleWorldPosition(owner, module)).orElse(null);
    }

    // --- Screen --------------------------------------------------------------------------------

    /** {@code owner} is the table that holds the module; the cell is its origin. */
    public static void open(ServerPlayer player, ModularTableBlockEntity owner, int column, int row) {
        if (!PanelSpatial.canReach(player, owner) || owner.auralWarningAt(column, row).isEmpty()) return;
        PacketDistributor.sendToPlayer(player, snapshot(player.serverLevel(), owner, column, row));
    }

    static AuralWarningScreenPayload snapshot(ServerLevel level, ModularTableBlockEntity owner, int column, int row) {
        AuralWarningData data = owner.auralWarningAt(column, row).orElseGet(AuralWarningData::new);
        int dial = owner.minimumsDial().map(AuralWarningData::dialMinimums).orElse(-1);
        var computer = PanelInputActions.findAvionicsComputer(level, TablePanel.of(owner));
        String status = computer.isEmpty() ? "no_computer"
                : computer.get().callouts().speaks(owner.getBlockPos(), column, row) ? "speaking" : "standby";
        return new AuralWarningScreenPayload(owner.getBlockPos(), column, row, data, dial, status);
    }

    private static void handle(AuralWarningActionPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !serverPlayer.level().hasChunkAt(payload.position())
                || !(serverPlayer.level().getBlockEntity(payload.position()) instanceof ModularTableBlockEntity owner)
                || !PanelSpatial.canReach(serverPlayer, owner)) return;
        int column = payload.column(), row = payload.row(), value = payload.value();
        var current = owner.auralWarningAt(column, row).orElse(null);
        if (current == null) return;
        boolean on = value != 0;
        switch (payload.action()) {
            case "volume" -> owner.changeAuralWarning(column, row, data -> set(data, data.volume(), value,
                    AuralWarningData::setVolume, AuralWarningData::volume));
            case "range" -> owner.changeAuralWarning(column, row, data -> set(data, data.range(), value,
                    AuralWarningData::setRange, AuralWarningData::range));
            case "minimums" -> owner.changeAuralWarning(column, row, data -> set(data, data.minimums(), value,
                    AuralWarningData::setMinimums, AuralWarningData::minimums));
            case "mark" -> owner.changeAuralWarning(column, row, data -> data.setMark(value, !data.mark(value)));
            case "minimums_dial" -> owner.changeAuralWarning(column, row, data -> {
                if (data.minimumsFromDial() == on) return false;
                data.setMinimumsFromDial(on);
                return true;
            });
            case "gpws" -> owner.changeAuralWarning(column, row, data -> {
                if (data.gpws() == on) return false;
                data.setGpws(on);
                return true;
            });
            case "bank_angle" -> owner.changeAuralWarning(column, row, data -> {
                if (data.bankAngle() == on) return false;
                data.setBankAngle(on);
                return true;
            });
            case "systems" -> owner.changeAuralWarning(column, row, data -> {
                if (data.systemsChime() == on) return false;
                data.setSystemsChime(on);
                return true;
            });
            case "test" -> test(serverPlayer, owner, column, row, current);
            default -> { return; }
        }
        PacketDistributor.sendToPlayer(serverPlayer, snapshot(serverPlayer.serverLevel(), owner, column, row));
    }

    private static boolean set(AuralWarningData data, int before, int value,
                               java.util.function.ObjIntConsumer<AuralWarningData> setter,
                               java.util.function.ToIntFunction<AuralWarningData> getter) {
        setter.accept(data, value);
        return getter.applyAsInt(data) != before;
    }

    /** Speaks a sample from this module alone, outside the network's queue. */
    private static void test(ServerPlayer player, ModularTableBlockEntity owner, int column, int row,
                             AuralWarningData data) {
        long now = player.serverLevel().getGameTime();
        Long last = LAST_TEST.get(player.getUUID());
        if (last != null && now - last < TEST_COOLDOWN_TICKS && now >= last) return;
        LAST_TEST.put(player.getUUID(), now);
        var module = owner.grid().at(column, row).orElseThrow();
        play(player.serverLevel(), owner.getBlockPos(), module.column(), module.row(), Callout.MINIMUMS,
                data.volume(), data.range(), testUtterance++);
    }
}
