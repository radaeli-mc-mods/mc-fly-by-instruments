package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.InventoryGrid;
import com.radaeli.ruilib.ui.Panel;
import com.radaeli.ruilib.ui.Spacer;
import com.radaeli.ruilib.ui.UiContainer;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;

/**
 * The player's inventory and hotbar on a plate of their own, to the left of a screen with ghost slots.
 * It is R-UI Lib's picker grid: an item can be dragged, or clicked and then clicked onto a slot, and
 * nothing ever leaves the inventory. {@link HudScreen} shows it for any panel with a
 * {@link HudPanel#link link} line, so screens never add it themselves.
 */
final class InventoryPanel extends UiContainer {
    private static final int COLUMNS = 9, ROWS = 4;
    private static final int SLOT_GAP = 1;
    /** The extra air R-UI Lib leaves between the main inventory and the hotbar. */
    private static final int HOTBAR_GAP = 5;
    private static final int GRID_WIDTH = COLUMNS * HudPanel.SLOT + (COLUMNS - 1) * SLOT_GAP;
    private static final int GRID_HEIGHT = ROWS * HudPanel.SLOT + (ROWS - 1) * SLOT_GAP + HOTBAR_GAP;
    static final int WIDTH = GRID_WIDTH + 2 * HudPanel.PAD;
    static final int HEIGHT = HudPanel.PAD + HudPanel.HEADER + GRID_HEIGHT + HudPanel.PAD - 2;
    /** Distance to the screen's own panel. */
    static final int GAP = 6;

    private final String title;
    private final Panel plate = new Panel(Spacer.fixed(0, 0));
    private final InventoryGrid grid = InventoryGrid.playerInventory()
            .setSlotSize(HudPanel.SLOT)
            .setGap(SLOT_GAP);

    InventoryPanel(String title) {
        this.title = title;
        add(plate);
        add(grid);
    }

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(WIDTH, HEIGHT);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        Bounds area = bounds();
        plate.layout(font, theme, area);
        grid.layout(font, theme, new Bounds(area.x() + HudPanel.PAD, area.y() + HudPanel.PAD + HudPanel.HEADER,
                GRID_WIDTH, GRID_HEIGHT));
    }

    @Override
    public void render(UiContext context) {
        plate.render(context);
        Bounds area = bounds();
        HudView.paintHeader(context.graphics(), context.font(), new Bounds(area.x() + HudPanel.PAD,
                        area.y() + HudPanel.PAD, GRID_WIDTH, HudPanel.HEADER), title, "",
                HudPanel.palette().accent());
        grid.render(context);
    }
}
