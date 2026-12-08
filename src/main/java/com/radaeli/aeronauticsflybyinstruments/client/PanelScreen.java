package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.ConfigureLampLinkPayload;
import com.radaeli.aeronauticsflybyinstruments.network.PanelActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.PanelScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SetModuleVariantPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.LampIndication;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Table screens (plan §5.2–5.3): the general panel (computer state, lit lamps, test and silence)
 * and one module (what it indicates; buzzers also volume; lamps in Redstone Link mode also
 * frequency pair, minimum power and lens color). Every choice applies immediately.
 */
public final class PanelScreen extends HudScreen implements FrequencyPickerHost, ModuleVariantHost {
    private static final String KEY = "gui.aeronautics_fly_by_instruments.panel.";
    private static final int WIDTH = 220;
    private PanelScreenPayload payload;
    private final Consumer<PanelActionPayload> sender;
    private final Consumer<ConfigureLampLinkPayload> linkSender;
    private final Runnable closeAction;
    /** Where a pick of the model picker goes; the tests swap it. */
    Consumer<SetModuleVariantPayload> variantSender = PacketDistributor::sendToServer;
    private final Supplier<List<ItemStack>> inventory;
    private int volume;
    private int sentVolume;
    private ItemStack linkFirst;
    private ItemStack linkSecond;
    private int linkMinPower;
    private String linkColor;
    private boolean slotSelected;
    private boolean selectedFirst;

    public PanelScreen(PanelScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer, PacketDistributor::sendToServer, null, PanelScreen::playerItems);
    }

    PanelScreen(PanelScreenPayload payload, Consumer<PanelActionPayload> sender, Runnable closeAction) {
        this(payload, sender, ignored -> { }, closeAction, PanelScreen::playerItems);
    }

    PanelScreen(PanelScreenPayload payload, Consumer<PanelActionPayload> sender,
                Consumer<ConfigureLampLinkPayload> linkSender, Runnable closeAction,
                Supplier<List<ItemStack>> inventory) {
        super(Component.translatable(KEY + "title"));
        this.sender = sender;
        this.linkSender = linkSender;
        this.closeAction = closeAction;
        this.inventory = inventory;
        accept(payload);
    }

    boolean isFor(PanelScreenPayload other) {
        // A module is the same module whichever table of a joined panel the screen was opened from.
        if (payload.localColumn() >= 0 && other.localColumn() >= 0) {
            return payload.ownerPos().equals(other.ownerPos())
                    && payload.localColumn() == other.localColumn() && payload.localRow() == other.localRow();
        }
        return payload.position().equals(other.position())
                && payload.column() == other.column()
                && payload.row() == other.row();
    }

    void accept(PanelScreenPayload updated) {
        this.payload = updated;
        this.volume = this.sentVolume = updated.volume();
        this.linkFirst = updated.linkFirst();
        this.linkSecond = updated.linkSecond();
        this.linkMinPower = updated.linkMinPower();
        this.linkColor = updated.linkColor();
    }

    boolean general() { return payload.column() < 0; }

    void send(String action) { send(action, ""); }

    void send(String action, String indication) {
        sender.accept(new PanelActionPayload(payload.position(), payload.column(), payload.row(), action, "gpws",
                indication, 2, volume, "test", 0.5, payload.interactionToken()));
    }

    void chooseIndication(String indication) { send("indication", indication); }

    void stepVolume(int delta) {
        volume = Math.clamp(volume + delta, 0, 100);
    }

    void stepMinPower(int delta) {
        int next = Math.clamp(linkMinPower + delta, 1, 15);
        if (next == linkMinPower) return;
        linkMinPower = next;
        sendLampLink();
    }

    void toggleLinkColor() {
        linkColor = "red".equals(linkColor) ? "amber" : "red";
        sendLampLink();
    }

    private void sendLampLink() {
        linkSender.accept(new ConfigureLampLinkPayload(payload.position(), payload.column(), payload.row(),
                linkFirst, linkSecond, linkMinPower, linkColor, payload.interactionToken()));
    }

    /** Volume goes to the server once, when the screen closes, not on every step. */
    @Override
    public void removed() {
        if (!general() && payload.moduleType().equals("buzzer") && volume != sentVolume) {
            sentVolume = volume;
            send("volume");
        }
        super.removed();
    }

    @Override
    public void onClose() {
        if (closeAction != null) closeAction.run();
        else super.onClose();
    }

    @Override
    protected HudPanel build() {
        return general() ? buildGeneral() : buildModule();
    }

    private HudPanel buildGeneral() {
        var palette = HudPanel.palette();
        String status = payload.status();
        int statusColor = status.equals("ok") ? palette.success() : palette.warning();
        HudPanel panel = new HudPanel(WIDTH).accent(statusColor)
                .header(tr(KEY + "title"), tr(KEY + "status." + status))
                .row(tr(KEY + "modules"), tr(KEY + "modules_value", payload.moduleCount(), payload.activeCount()))
                .row(tr(KEY + "buzzers"), tr(payload.muted() ? KEY + "buzzers_muted" : KEY + "buzzers_on"),
                        payload.muted() ? palette.warning() : palette.text(), null);
        List<String> lit = payload.litSummary().isBlank() ? List.of() : List.of(payload.litSummary().split(";"));
        if (!lit.isEmpty()) {
            panel.section(tr(KEY + "lit"));
            for (String entry : lit) {
                String[] data = entry.split(",", 5);
                if (data.length != 5) continue;
                panel.row(tr(KEY + "module." + data[0]) + " " + (Integer.parseInt(data[1]) + 1) + ", "
                                + (Integer.parseInt(data[2]) + 1), indicationLabel(data[3]),
                        data[4].equals("red") ? palette.error() : palette.warning(), null);
            }
        }
        panel.buttons(List.of(tr(KEY + "test"), tr(payload.muted() ? KEY + "unmute" : KEY + "mute")),
                List.of(() -> send("test"), () -> send(payload.muted() ? "unmute" : "mute")));
        return panel;
    }

    private HudPanel buildModule() {
        boolean buzzer = payload.moduleType().equals("buzzer");
        boolean active = payload.activeCount() > 0;
        String current = payload.indication();
        String title = tr(KEY + "module." + payload.moduleType()) + " " + (payload.column() + 1) + ", "
                + (payload.row() + 1);
        HudPanel panel = new HudPanel(WIDTH)
                .accent(colorOf(current, linkColor))
                .header(title, tr(active ? KEY + "state_on" : KEY + "state_off"));
        if (hasModelButton()) {
            panel.buttons(List.of(ModuleVariantHost.buttonLabel(payload.variant())), List.of(this::openVariantPicker));
            panel.tooltip(tr(ModuleVariantPickerScreen.KEY + "button_tooltip"));
        }
        panel.section(tr(buzzer ? KEY + "sounds_when" : KEY + "lights_when"));
        if (current.equals(LampIndication.TEST)) {
            panel.choice(tr(KEY + "indication.test"), tr(KEY + "lua"), true, true, null);
        }
        for (String choice : choices(buzzer, current, payload.probeLabels())) {
            if (choice.startsWith(LampIndication.FUNCTION) && choice.equals(LampIndication.functions().getFirst())) {
                panel.section(tr(KEY + "single_function"));
            } else if (choice.equals(LampIndication.SYSTEM_WARNING)
                    || buzzer && choice.equals(LampIndication.SYSTEM_CAUTION)) {
                panel.section(tr(KEY + "systems"));
            } else if (choice.equals(LampIndication.ALL_WARNING)
                    || buzzer && choice.equals(LampIndication.ALL_CAUTION)) {
                panel.section(tr(KEY + "all_alerts"));
            } else if (choice.equals(LampIndication.REDSTONE_LINK)) {
                panel.section(tr(KEY + "external"));
            }
            boolean available = LampIndication.available(choice);
            String note = !available ? tr(KEY + "soon") : buzzer ? "" : colorNote(choice);
            panel.choice(indicationLabel(choice), note, choice.equals(current), available,
                    () -> chooseIndication(choice));
        }
        if (!buzzer && current.equals(LampIndication.LUA)) {
            panel.section(tr(KEY + "indication.lua"));
            panel.note(tr(KEY + "lua_lamp_note"));
        }
        if (!buzzer && current.equals(LampIndication.REDSTONE_LINK)) {
            panel.section(tr(KEY + "indication.redstone_link"));
            String slotTooltip = tr(SensorOutputConfigScreen.GUI + "slot_tooltip");
            panel.items(tr(SensorOutputConfigScreen.GUI + "link"), List.of(
                    new HudPanel.Slot(linkFirst, SensorOutputConfigScreen.FIRST_FREQUENCY_COLOR, false,
                            () -> openPicker(true), () -> clearSlot(true), slotTooltip),
                    new HudPanel.Slot(linkSecond, SensorOutputConfigScreen.SECOND_FREQUENCY_COLOR, false,
                            () -> openPicker(false), () -> clearSlot(false), slotTooltip)),
                    tr(linkStatusKey()), linkStatusColor());
            panel.tooltip(tr(KEY + "link_frequency_tooltip"));
            panel.stepper(tr(KEY + "min_power"), String.valueOf(linkMinPower),
                    () -> stepMinPower(-1), () -> stepMinPower(1));
            panel.stepper(tr(KEY + "color_label"), tr(KEY + "color." + linkColor),
                    this::toggleLinkColor, this::toggleLinkColor);
        }
        if (buzzer) {
            panel.section(tr(KEY + "sound"));
            panel.stepper(tr(KEY + "volume"), volume + "%", () -> stepVolume(-10), () -> stepVolume(10));
            panel.buttons(List.of(tr(KEY + "test_sound")), List.of(() -> send("test_buzzer")));
        }
        return panel;
    }

    /** A module of a type with more than one look gets the "Model" button; the general panel has none. */
    boolean hasModelButton() {
        return !general() && ModuleVariantHost.offered(payload.moduleType());
    }

    private void openVariantPicker() {
        if (minecraft != null) minecraft.setScreen(new ModuleVariantPickerScreen(this));
    }

    private void openPicker(boolean first) {
        slotSelected = true;
        selectedFirst = first;
        if (minecraft != null) minecraft.setScreen(new FrequencyPickerScreen(this));
    }

    private int linkStatusColor() {
        var palette = HudPanel.palette();
        String key = linkStatusKey();
        if (key.endsWith("status.link")) return palette.success();
        return key.endsWith("link_unset") ? palette.mutedText() : palette.warning();
    }

    /**
     * The choices in screen order: the systems ones come right after the GPWS ones for a buzzer, and a lamp following
     * a probe label no longer on the network still shows it.
     */
    static List<String> choices(boolean buzzer, String current, List<String> probeLabels) {
        if (buzzer) return LampIndication.choices("buzzer");
        List<String> labels = new java.util.ArrayList<>(probeLabels);
        String currentLabel = LampIndication.probeLabel(current);
        if (currentLabel != null && labels.stream().noneMatch(currentLabel::equalsIgnoreCase)) labels.add(currentLabel);
        return LampIndication.choices("lamp", labels);
    }

    private String colorNote(String indication) {
        if (indication.equals(LampIndication.REDSTONE_LINK)) return tr(KEY + "color." + linkColor);
        if (indication.startsWith(LampIndication.FUNCTION) || indication.startsWith(LampIndication.SYSTEM)
                || indication.startsWith(LampIndication.PROBE) || indication.equals(LampIndication.LUA)) {
            return tr(KEY + "color.by_severity");
        }
        return tr(KEY + "color." + (LampIndication.color(indication, 0) == LampIndication.Color.RED ? "red" : "amber"));
    }

    private static int colorOf(String indication, String linkColor) {
        var palette = HudPanel.palette();
        if (LampIndication.REDSTONE_LINK.equals(indication)) {
            return "red".equals(linkColor) ? palette.error() : palette.warning();
        }
        return LampIndication.color(indication, 0) == LampIndication.Color.RED ? palette.error() : palette.warning();
    }

    static String indicationLabel(String indication) {
        String probe = LampIndication.probeLabel(indication);
        if (probe != null) return tr(KEY + "indication.probe", probe);
        if (indication.startsWith(LampIndication.SYSTEM)) {
            return tr(KEY + "indication.system." + indication.substring(LampIndication.SYSTEM.length()));
        }
        if (indication.startsWith(LampIndication.FUNCTION)) {
            return tr("gui.aeronautics_fly_by_instruments.avionics_computer.function."
                    + indication.substring(LampIndication.FUNCTION.length()));
        }
        return tr(KEY + "indication." + indication);
    }

    // --- ModuleVariantHost -----------------------------------------------------------------

    @Override public String moduleType() { return payload.moduleType(); }
    @Override public String moduleName() { return tr(KEY + "module." + payload.moduleType()); }
    @Override public String variant() { return payload.variant(); }
    @Override public void chooseVariant(String variant) {
        ModuleVariantHost.send(variantSender, payload.moduleType(), ModuleVariantHost.request(payload.ownerPos(),
                payload.localColumn(), payload.localRow(), variant, payload.interactionToken()));
    }

    // --- FrequencyPickerHost ---------------------------------------------------------------

    @Override public Screen parentScreen() { return this; }
    @Override public String channelLabel() { return tr(KEY + "indication.redstone_link"); }
    @Override public SensorOutputConfig.FrequencyPair frequencies() {
        return new SensorOutputConfig.FrequencyPair(linkFirst, linkSecond);
    }
    @Override public boolean selected(boolean first) { return slotSelected && selectedFirst == first; }
    @Override public void selectSlot(boolean first) {
        if (selected(first)) slotSelected = false;
        else { slotSelected = true; selectedFirst = first; }
    }
    @Override public void clearSlot(boolean first) {
        if ((first ? linkFirst : linkSecond).isEmpty()) return;
        if (first) linkFirst = ItemStack.EMPTY;
        else linkSecond = ItemStack.EMPTY;
        sendLampLink();
    }
    @Override public void pick(ItemStack stack) {
        if (stack.isEmpty()) return;
        boolean first;
        if (slotSelected) first = selectedFirst;
        else if (linkFirst.isEmpty()) first = true;
        else if (linkSecond.isEmpty()) first = false;
        else return;
        if (first) linkFirst = stack.copyWithCount(1);
        else linkSecond = stack.copyWithCount(1);
        if ((first ? linkSecond : linkFirst).isEmpty()) {
            slotSelected = true;
            selectedFirst = !first;
        } else {
            slotSelected = false;
        }
        sendLampLink();
    }
    @Override public void dropFrequency(boolean first, ItemStack stack) {
        slotSelected = true;
        selectedFirst = first;
        pick(stack);
    }
    @Override public String linkStatusKey() {
        if (!linkFirst.isEmpty() && !linkSecond.isEmpty()) return SensorOutputConfigScreen.GUI + "status.link";
        if (!linkFirst.isEmpty() || !linkSecond.isEmpty()) return SensorOutputConfigScreen.GUI + "status.incomplete";
        return KEY + "link_unset";
    }
    @Override public List<ItemStack> inventory() { return inventory.get(); }

    private static List<ItemStack> playerItems() {
        var player = Minecraft.getInstance().player;
        return player == null ? List.of() : List.copyOf(player.getInventory().items);
    }
}
