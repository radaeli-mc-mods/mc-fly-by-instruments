package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.client.FbiTheme;
import com.radaeli.aeronauticsflybyinstruments.network.FlowStatePayload;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiScreen;

/** The I/O Manager on the whole window: its flows, and what is on its network. */
public final class FlowEditorScreen extends UiScreen {
    private final FlowDesk desk;
    private boolean opened;

    FlowEditorScreen(FlowStatePayload payload) {
        this(new FlowDesk(payload));
    }

    private FlowEditorScreen(FlowDesk desk) {
        super(FlowText.tr("title"), desk, FbiTheme.THEME);
        this.desk = desk;
        desk.attach(this);
    }

    FlowDesk desk() {
        return desk;
    }

    void focus(UiComponent part) {
        focusComponent(part);
    }

    @Override
    protected void init() {
        super.init();
        if (opened) return;
        opened = true;
        desk.opened();
        desk.focusCanvas();
    }

    /** The world goes on, so the values on the nodes do too. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected int uiPixelScale(int windowWidth, int windowHeight) {
        return guiScaleWithRoom(windowWidth, windowHeight, 600, 320);
    }

    @Override
    public void tick() {
        super.tick();
        desk.tick();
    }

    @Override
    public void removed() {
        super.removed();
        desk.close();
    }
}
