package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.TableInteraction;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

/** Server side of the module variant picker: validates the change and answers the screen that is open. */
public final class ModuleVariantNetwork {
    private ModuleVariantNetwork() {}

    /** Applies {@link SetModuleVariantPayload} from a player; anything that does not check out is ignored. */
    public static void handle(SetModuleVariantPayload payload, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)
                || !serverPlayer.level().hasChunkAt(payload.ownerPos())
                || !(serverPlayer.level().getBlockEntity(payload.ownerPos()) instanceof ModularTableBlockEntity owner)
                || !TableInteraction.canReach(serverPlayer, owner)) return;
        var module = target(owner, payload.localColumn(), payload.localRow(), payload.moduleToken(), payload.variant());
        if (module.isEmpty()) return;
        if (!owner.setModuleVariant(module.get().column(), module.get().row(), payload.variant())) return;
        refresh(serverPlayer, owner, owner.grid().at(module.get().column(), module.get().row()).orElseThrow());
    }

    /**
     * The module the request addresses, when the cell is inside the table, the installation token is the module's
     * and its type offers the variant. Pure state checks, so they run without a player.
     */
    public static Optional<PanelGrid.Module> target(ModularTableBlockEntity owner, int column, int row, UUID token,
                                                    String variant) {
        if (column < 0 || column >= PanelGrid.SIZE || row < 0 || row >= PanelGrid.SIZE
                || token == null || variant == null) return Optional.empty();
        var module = owner.grid().at(column, row);
        if (module.isEmpty() || !token.equals(owner.moduleToken(column, row))
                || !ModuleVariants.isValid(module.get().type(), variant)) return Optional.empty();
        return module;
    }

    /** Sends the open screen of the module its fresh state, so the picker never shows a stale choice. */
    private static void refresh(ServerPlayer player, ModularTableBlockEntity owner, PanelGrid.Module module) {
        int column = module.column(), row = module.row();
        String type = module.type();
        if (type.equals("fms")) {
            FmsNetwork.open(player, owner.getBlockPos(), column, row, owner);
        } else if (PanelCoordinates.isAttitudeIndicator(type)) {
            AttitudeIndicatorNetwork.open(player, owner, column, row);
        } else if (PanelCoordinates.isNavDisplay(type)) {
            NavDisplayNetwork.open(player, owner, column, row);
        } else if (PanelCoordinates.isAltitudeModule(type)) {
            AltitudeModuleNetwork.open(player, owner, column, row);
        } else if (PanelCoordinates.isTurnCoordinator(type)) {
            TurnCoordinatorNetwork.open(player, owner, column, row);
        } else if (type.equals(ModularTableBlockEntity.GAUGE)) {
            GaugeNetwork.open(player, owner, column, row);
        } else {
            // Lamps, buzzers and input modules are shown in the panel frame of the table that owns them.
            var panel = TablePanel.of(owner);
            var placed = panel.toPanel(owner, new TablePanel.Placed(owner, module, column, row));
            if (PanelInputData.isInputType(type)) PanelInputNetwork.open(player, owner, placed);
            else PanelNetwork.open(player, owner, placed);
        }
    }
}
