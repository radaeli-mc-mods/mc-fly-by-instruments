package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.AuralWarningActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.AuralWarningScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.AuralWarningData;
import com.radaeli.aeronauticsflybyinstruments.sound.Callout;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.function.Consumer;

/**
 * Aural Warning Module: volume and range, the altitude marks it calls, the minimums (typed in or followed from a
 * Minimums dial on the panel) and the alert groups it speaks. Every change applies at once.
 */
public final class AuralWarningScreen extends HudScreen {
    static final String KEY = "gui.aeronautics_fly_by_instruments.aural_warning.";
    private static final int WIDTH = 230;

    private final Consumer<AuralWarningActionPayload> sender;
    private AuralWarningScreenPayload payload;

    public AuralWarningScreen(AuralWarningScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    AuralWarningScreen(AuralWarningScreenPayload payload, Consumer<AuralWarningActionPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.payload = payload;
        this.sender = sender;
    }

    public static void openOrUpdate(AuralWarningScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof AuralWarningScreen open && open.same(payload)) open.payload = payload;
        else minecraft.setScreen(new AuralWarningScreen(payload));
    }

    boolean same(AuralWarningScreenPayload other) {
        return payload.position().equals(other.position()) && payload.column() == other.column()
                && payload.row() == other.row();
    }

    void send(String action, int value) {
        sender.accept(new AuralWarningActionPayload(payload.position(), payload.column(), payload.row(), action, value));
    }

    @Override
    protected HudPanel build() {
        AuralWarningData data = payload.data();
        HudPanel panel = new HudPanel(WIDTH).header(tr(KEY + "title"), tr(KEY + "status." + payload.status()));
        if (!payload.status().equals("speaking")) panel.note(tr(KEY + "status_note." + payload.status()));

        panel.section(tr(KEY + "sound"));
        panel.stepper(tr(KEY + "volume"), data.volume() + "%",
                () -> send("volume", data.volume() - AuralWarningData.VOLUME_STEP),
                () -> send("volume", data.volume() + AuralWarningData.VOLUME_STEP));
        panel.stepper(tr(KEY + "range"), tr(KEY + "blocks", data.range()),
                () -> send("range", data.range() - AuralWarningData.RANGE_STEP),
                () -> send("range", data.range() + AuralWarningData.RANGE_STEP));
        panel.buttons(List.of(tr(KEY + "test")), List.of(() -> send("test", 0)));

        panel.section(tr(KEY + "marks"), tr(KEY + "info_marks"));
        for (int mark : Callout.ALTITUDE_MARKS) {
            panel.choice(tr(KEY + "mark", mark), "", data.mark(mark), true, () -> send("mark", mark));
        }

        panel.section(tr(KEY + "minimums"), tr(KEY + "info_minimums"));
        panel.choice(tr(KEY + "minimums_set"), "", !data.minimumsFromDial(), true, () -> send("minimums_dial", 0));
        panel.choice(tr(KEY + "minimums_dial"), payload.dialMinimums() < 0 ? tr(KEY + "no_dial")
                : tr(KEY + "blocks", payload.dialMinimums()), data.minimumsFromDial(), true,
                () -> send("minimums_dial", 1));
        if (!data.minimumsFromDial() || payload.dialMinimums() < 0) {
            panel.stepper(tr(KEY + "decision_height"), minimumsLabel(data.minimums()),
                    () -> send("minimums", data.minimums() - AuralWarningData.MINIMUMS_STEP),
                    () -> send("minimums", data.minimums() + AuralWarningData.MINIMUMS_STEP));
        }

        panel.section(tr(KEY + "groups"), tr(KEY + "info_groups"));
        toggle(panel, "gpws", data.gpws());
        toggle(panel, "bank_angle", data.bankAngle());
        panel.choice(tr(KEY + "systems"), tr(data.systemsChime() ? KEY + "systems_chime" : KEY + "off"),
                data.systemsChime(), true, () -> send("systems", data.systemsChime() ? 0 : 1));
        return panel;
    }

    private void toggle(HudPanel panel, String group, boolean on) {
        panel.choice(tr(KEY + group), tr(on ? KEY + "on" : KEY + "off"), on, true, () -> send(group, on ? 0 : 1));
    }

    static String minimumsLabel(int minimums) {
        return minimums <= 0 ? tr(KEY + "off") : tr(KEY + "blocks", minimums);
    }
}
