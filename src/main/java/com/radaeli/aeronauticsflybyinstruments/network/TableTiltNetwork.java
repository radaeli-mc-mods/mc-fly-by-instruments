package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltControl;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/** Table Holder ball joint: the tilt screen and the tilt it asks for. */
public final class TableTiltNetwork {
    private TableTiltNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(TableTiltScreenPayload.TYPE, TableTiltScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        com.radaeli.aeronauticsflybyinstruments.client.TableTiltScreen.openOrUpdate(payload);
                    }
                }));
        registrar.playToServer(TableTiltRequestPayload.TYPE, TableTiltRequestPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> handle(payload, context.player())));
    }

    /** Opens the tilt screen of the holder at {@code holder} for {@code player}. */
    public static void open(ServerPlayer player, BlockPos holder) {
        if (table(player, holder) == null) return;
        PacketDistributor.sendToPlayer(player, new TableTiltScreenPayload(holder, PanelTiltControl.limit(), ""));
    }

    /** The table the holder carries, when the player can reach it. */
    @Nullable
    private static ModularTableBlockEntity table(ServerPlayer player, BlockPos holder) {
        var level = player.level();
        if (!level.hasChunkAt(holder)) return null;
        BlockPos tablePos = TableHolderBlock.resolveMountedTable(level, holder);
        if (tablePos == null || !(level.getBlockEntity(tablePos) instanceof ModularTableBlockEntity table)) return null;
        return TableInteraction.canReach(player, table) ? table : null;
    }

    private static void handle(TableTiltRequestPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        var table = table(serverPlayer, payload.holder());
        if (table == null) return;
        var outcome = PanelTiltControl.request((ServerLevel) serverPlayer.level(), TablePanel.of(table),
                new PanelTilt(payload.x(), payload.y()));
        PacketDistributor.sendToPlayer(serverPlayer, new TableTiltScreenPayload(payload.holder(),
                PanelTiltControl.limit(), outcome.result().id()));
    }
}
