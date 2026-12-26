package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.io.IoDirectory;
import com.radaeli.aeronauticsflybyinstruments.io.IoLabels;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.network.IoChannelRow;
import com.radaeli.aeronauticsflybyinstruments.network.IoManagerRefreshPayload;
import com.radaeli.aeronauticsflybyinstruments.network.IoManagerScreenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * I/O Manager: every port on the network with its labelled values and output, searchable. Read only. Pointing at a
 * port outlines it in the world.
 */
public final class IoManagerScreen extends HudScreen {
    private static final String KEY = "gui.aeronautics_fly_by_instruments.io_manager.";
    private static final int WIDTH = 270;
    private static final int REFRESH_TICKS = 10;
    private static final int VISIBLE_LINES = 16;
    /** Channels shown for a port without labels, so it still says something. */
    private static final int UNLABELLED_SHOWN = 2;

    private IoManagerScreenPayload payload;
    private String search = "";
    private boolean searching;
    private int scroll;
    private int ticks;
    /** Port under the mouse, by the tooltip of its line. */
    private final Map<String, BlockPos> lines = new HashMap<>();

    IoManagerScreen(IoManagerScreenPayload payload) {
        super(Component.translatable(KEY + "title"));
        this.payload = payload;
    }

    public static void openOrUpdate(IoManagerScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof IoManagerScreen open && open.payload.position().equals(payload.position())) {
            open.payload = payload;
        } else {
            minecraft.setScreen(new IoManagerScreen(payload));
        }
    }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) {
            PacketDistributor.sendToServer(new IoManagerRefreshPayload(payload.position()));
        }
        BlockPos pointed = pointedTooltip() == null ? null : lines.get(pointedTooltip());
        if (pointed == null) EicasSourceHighlight.clear();
        else EicasSourceHighlight.show(List.of(pointed));
    }

    @Override
    public void removed() {
        EicasSourceHighlight.clear();
        super.removed();
    }

    /** The ports whose name, block or labels contain the search. */
    List<IoManagerScreenPayload.Port> shown() {
        String wanted = search.strip().toLowerCase(Locale.ROOT);
        if (wanted.isEmpty()) return payload.ports();
        List<IoManagerScreenPayload.Port> result = new ArrayList<>();
        for (var port : payload.ports()) {
            StringBuilder text = new StringBuilder(port.name()).append(' ').append(IoText.host(port.host()));
            port.channels().forEach(row -> text.append(' ').append(row.label()));
            if (text.toString().toLowerCase(Locale.ROOT).contains(wanted)) result.add(port);
        }
        return result;
    }

    private Set<String> duplicates() {
        IoDirectory<BlockPos> directory = new IoDirectory<>();
        for (var port : payload.ports()) {
            Map<String, String> labels = new LinkedHashMap<>();
            port.channels().forEach(row -> {
                if (!row.label().isEmpty()) labels.put(row.value().channel(), row.label());
            });
            directory.add(port.position(), labels);
        }
        return directory.duplicates();
    }

    @Override
    protected HudPanel build() {
        var palette = HudPanel.palette();
        Set<String> duplicates = duplicates();
        HudPanel panel = new HudPanel(WIDTH).header(tr(KEY + "title"), tr(KEY + "count", payload.ports().size()));
        if (!duplicates.isEmpty()) panel.accent(palette.warning()).highlight(tr(KEY + "duplicates"), palette.warning());
        panel.field(tr(KEY + "search"), search, tr(KEY + "search_empty"), searching, false,
                () -> searching = true, text -> {
                    if (searching) {
                        search = IoText.accept(text, IoLabels.MAX_LENGTH);
                        scroll = 0;
                    }
                });
        lines.clear();
        List<IoManagerScreenPayload.Port> ports = shown();
        if (payload.ports().isEmpty()) panel.note(tr(KEY + "empty"));
        else if (ports.isEmpty()) panel.note(tr(KEY + "no_match"));
        else panel.scroll(VISIBLE_LINES, scroll, row -> scroll = row, list -> {
            int number = 0;
            for (var port : ports) port(list, port, ++number, duplicates);
        });
        return panel;
    }

    private void port(HudPanel list, IoManagerScreenPayload.Port port, int number, Set<String> duplicates) {
        var palette = HudPanel.palette();
        String title = port.name().isEmpty() ? tr(KEY + "unnamed", number) : port.name();
        BlockPos at = port.position();
        String hint = tr(KEY + "port_note", at.getX(), at.getY(), at.getZ());
        lines.put(hint, at);
        if (port.host().isEmpty()) {
            list.row(title, IoText.host(port.host()), palette.warning(), null);
        } else {
            list.row(title, IoText.host(port.host()), palette.accent(), null);
        }
        list.tooltip(hint);
        List<IoChannelRow> rows = new ArrayList<>();
        for (IoChannelRow row : port.channels()) {
            if (!row.label().isEmpty()) rows.add(row);
        }
        if (rows.isEmpty()) {
            for (IoChannelRow row : port.channels()) {
                if (rows.size() < UNLABELLED_SHOWN && !row.value().channel().equals(IoPortBlockEntity.OUTPUT_CHANNEL)) {
                    rows.add(row);
                }
            }
        }
        for (IoChannelRow row : rows) {
            boolean duplicated = !row.label().isEmpty() && duplicates.contains(IoLabels.key(row.label()));
            String name = row.label().isEmpty() ? IoText.channel(row.value().channel()) : row.label();
            list.row("   " + (duplicated ? "⚠ " : "") + name, IoText.value(row.value()),
                    duplicated ? palette.warning() : palette.text(), null);
            list.tooltip(hint);
        }
        if (port.enabled()) {
            list.row("   " + tr(KEY + "output"), Integer.toString(port.value()),
                    port.value() > 0 ? palette.warning() : palette.text(), null);
            list.tooltip(hint);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        searching = false;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (searching && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            searching = false;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
