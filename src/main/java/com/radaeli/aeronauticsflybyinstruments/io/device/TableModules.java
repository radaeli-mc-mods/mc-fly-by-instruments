package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** The modules of a Modular Table that are devices of their own on the network. */
public final class TableModules {
    public static final String FMS = "fms";
    public static final String LAMP = "flight_deck_lamp";
    public static final String BUZZER = "flight_deck_buzzer";
    public static final String SWITCH = "flight_deck_switch";
    public static final String BUTTON = "flight_deck_button";
    public static final String DIAL = "flight_deck_dial";
    private static final Set<String> TYPES = Set.of(FMS, LAMP, BUZZER, SWITCH, BUTTON, DIAL);

    private TableModules() {
    }

    public static boolean is(String type) {
        return TYPES.contains(type);
    }

    /** The type of device a module is; null for one that only shows things. */
    @Nullable
    public static String type(PanelGrid.Module module) {
        if (ModularTableBlockEntity.isLampModule(module)) return LAMP;
        return switch (module.type()) {
            case "fms" -> FMS;
            case "buzzer" -> BUZZER;
            case PanelInputData.SWITCH -> SWITCH;
            case PanelInputData.BUTTON -> BUTTON;
            case PanelInputData.DIAL -> DIAL;
            default -> null;
        };
    }

    @Nullable
    static PanelGrid.Module find(BlockEntity entity, Device device) {
        if (!(entity instanceof ModularTableBlockEntity table)) return null;
        return table.moduleByDeviceId(device.id()).filter(module -> device.type().equals(type(module))).orElse(null);
    }

    /** The module of a context that has one. */
    public static PanelGrid.Module of(DeviceContext context) {
        return ((ModularTableBlockEntity) context.entity()).moduleByDeviceId(context.module()).orElseThrow();
    }

    /** Where the module is on its panel, as "column, row" counted from 1; "" for other devices. */
    public static String cell(BlockEntity entity, Device device) {
        var module = is(device.type()) ? find(entity, device) : null;
        if (module == null) return "";
        var table = (ModularTableBlockEntity) entity;
        var panel = TablePanel.of(table);
        return panel.originColumn(table) + module.column() + 1 + ", " + (panel.originRow(table) + module.row() + 1);
    }
}
