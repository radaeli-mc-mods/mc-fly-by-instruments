package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.SystemProbeActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SystemProbeScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * System Probe: the live reading, the alert's name (the player's own, or Fuel / Battery by default), what it reads
 * and when it alerts. The name is typed into the field and applies with Enter, on leaving the field or on closing;
 * the other settings apply at once. The screen asks the server for a fresh reading every half second.
 */
public final class SystemProbeScreen extends HudScreen {
    static final String KEY = "gui.aeronautics_fly_by_instruments.system_probe.";
    private static final int WIDTH = 220;
    private static final int REFRESH_TICKS = 10;
    static final int CAUTION_COLOR = 0xFFE0A030;
    private static final int STEP = 5;

    private final Consumer<SystemProbeActionPayload> sender;
    private SystemProbeScreenPayload payload;
    private String name;
    private boolean editing;
    private int ticks;
    /** The item filter's own page, with its nine slots. */
    private boolean filtering;
    /** The filter the player just set, shown until the server's answer carries it back. */
    private List<String> pendingFilter;

    public SystemProbeScreen(SystemProbeScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    SystemProbeScreen(SystemProbeScreenPayload payload, Consumer<SystemProbeActionPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.payload = payload;
        this.sender = sender;
        this.name = payload.label();
    }

    public static void openOrUpdate(SystemProbeScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof SystemProbeScreen open && open.position().equals(payload.position())) {
            open.accept(payload);
        } else {
            minecraft.setScreen(new SystemProbeScreen(payload));
        }
    }

    BlockPos position() { return payload.position(); }

    SystemProbeScreenPayload payload() { return payload; }

    String name() { return name; }

    boolean editing() { return editing; }

    void accept(SystemProbeScreenPayload updated) {
        payload = updated;
        pendingFilter = null;
        if (!editing) name = updated.label();
    }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) send("refresh", "", 0, 0);
    }

    void send(String action, String text, int first, int second) {
        sender.accept(new SystemProbeActionPayload(payload.position(), action, text, first, second));
    }

    boolean filtering() { return filtering; }

    List<String> filter() { return pendingFilter != null ? pendingFilter : payload.filterIds(); }

    /** The items page: nine ghost slots, filled from the inventory beside the panel. */
    private HudPanel buildFilter() {
        HudPanel panel = new HudPanel(WIDTH).header(tr(KEY + "filter"), payload.effectiveLabel());
        panel.section(tr(KEY + "filter_items"), tr(KEY + "info_filter"));
        List<ItemStack> stacks = new ArrayList<>();
        for (String id : filter()) {
            ResourceLocation location = ResourceLocation.tryParse(id);
            if (location != null && BuiltInRegistries.ITEM.containsKey(location)) {
                stacks.add(new ItemStack(BuiltInRegistries.ITEM.get(location)));
            }
        }
        panel.slots(tr(KEY + "filter_items"), stacks, SystemProbeConfig.MAX_FILTER, tr(KEY + "filter_slot_hint"),
                this::setFilter);
        boolean empty = filter().isEmpty();
        panel.note(tr(KEY + (empty ? "filter_empty_note" : "filter_note"), filter().size(), SystemProbeConfig.MAX_FILTER));
        panel.note(tr(KEY + (empty ? "filter_empty_note_2" : "filter_note_2"), SystemProbeConfig.MAX_FILTER));
        panel.buttons(List.of(tr(KEY + "filter_clear"), tr(KEY + "filter_done")),
                List.of(() -> setFilter(List.of()), () -> filtering = false));
        return panel;
    }

    void setFilter(List<ItemStack> stacks) {
        List<String> ids = new ArrayList<>();
        for (ItemStack stack : stacks) {
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (!ids.contains(id) && ids.size() < SystemProbeConfig.MAX_FILTER) ids.add(id);
        }
        if (ids.equals(filter())) return;
        pendingFilter = ids;
        send("filter", String.join(",", ids), 0, 0);
    }

    @Override
    protected HudPanel build() {
        if (filtering) return buildFilter();
        var palette = HudPanel.palette();
        int severityColor = payload.severity() >= 3 ? palette.warning()
                : payload.severity() >= 2 ? CAUTION_COLOR : palette.success();
        HudPanel panel = new HudPanel(WIDTH).header(tr(KEY + "title"), payload.effectiveLabel());
        if (payload.severity() >= 2) panel.accent(severityColor);

        panel.section(tr(KEY + "reading"), tr(KEY + "info_reading"));
        if (!payload.status().equals("ok")) {
            panel.row(tr(KEY + "status"), tr(KEY + "status." + payload.status()), palette.warning(), null);
            panel.note(tr(KEY + "no_target_note"));
        } else {
            boolean items = payload.kind().equals("items");
            String unit = items ? tr(KEY + "unit.slots") : payload.kind().equals("energy") ? "FE" : "mB";
            panel.row(tr(KEY + "kind"), tr(KEY + "kind." + payload.kind()));
            panel.row(tr(KEY + "level"), percent(payload.ratio()), severityColor, null);
            panel.row(tr(KEY + "amount"), items ? slots(payload.amount()) + " / " + slots(payload.capacity()) + " " + unit
                    : amount(payload.amount()) + " / " + amount(payload.capacity()) + " " + unit);
            panel.row(tr(KEY + "alert"), tr(KEY + "severity." + severity(payload.severity())), severityColor, null);
        }
        panel.row(tr(KEY + "redstone"), Integer.toString(payload.redstone())).tooltip(tr(KEY + "redstone_note"));

        panel.section(tr(KEY + "name"), tr(KEY + "info_name"));
        panel.field(tr(KEY + "name"), name, payload.kind().equals("items") || payload.kind().equals("none") && payload.mode().equals("items")
                ? SystemProbeConfig.DEFAULT_ITEMS_LABEL : payload.kind().equals("energy")
                ? SystemProbeConfig.DEFAULT_ENERGY_LABEL : SystemProbeConfig.DEFAULT_FLUID_LABEL, editing, false, () -> editing = true, this::edit);
        panel.tooltip(tr(KEY + "name_note"));
        panel.buttons(List.of(tr(KEY + "apply_name"), tr(KEY + "default_name")),
                List.of(this::commitName, this::resetName));

        panel.section(tr(KEY + "mode"), tr(KEY + "info_mode"));
        for (SystemProbeConfig.Mode mode : SystemProbeConfig.Mode.values()) {
            Runnable select = () -> { commitName(); send("mode", mode.id(), 0, 0); };
            if (mode == SystemProbeConfig.Mode.ITEMS) {
                int count = filter().size();
                panel.choice(tr(KEY + "mode." + mode.id()), payload.mode().equals(mode.id()), select,
                        tr(KEY + (count > 0 ? "filter_button_active" : "filter_button"), count), count > 0,
                        () -> { commitName(); filtering = true; })
                        .tooltip(tr(KEY + (count > 0 ? "filter_button_note_active" : "filter_button_note")));
            } else {
                panel.choice(tr(KEY + "mode." + mode.id()), "", payload.mode().equals(mode.id()), true, select);
            }
        }

        panel.section(tr(KEY + "thresholds"), tr(KEY + "info_thresholds"));
        panel.choice(tr(KEY + "direction.low"), "", !payload.inverted(), true, () -> setInverted(false))
                .tooltip(tr(KEY + "direction.low_note"));
        panel.choice(tr(KEY + "direction.high"), "", payload.inverted(), true, () -> setInverted(true))
                .tooltip(tr(KEY + "direction.high_note"));
        panel.stepper(tr(KEY + "caution"), payload.caution() + "%",
                () -> setThresholds(payload.caution() - STEP, payload.warning()),
                () -> setThresholds(payload.caution() + STEP, payload.warning()));
        panel.stepper(tr(KEY + "warning"), payload.warning() + "%",
                () -> setThresholds(payload.caution(), payload.warning() - STEP),
                () -> setThresholds(payload.caution(), payload.warning() + STEP));
        panel.note(tr(KEY + (payload.inverted() ? "thresholds_high_note" : "thresholds_low_note"),
                payload.caution(), payload.warning()));
        return panel;
    }

    private void setInverted(boolean inverted) {
        if (inverted != payload.inverted()) send("inverted", "", inverted ? 1 : 0, 0);
    }

    /** Only a valid pair is sent: caution stays on the safe side of warning. */
    void setThresholds(int caution, int warning) {
        caution = Math.clamp(caution, 0, 100);
        warning = Math.clamp(warning, 0, 100);
        boolean valid = payload.inverted() ? caution < warning : caution > warning;
        if (valid) send("thresholds", "", caution, warning);
    }

    void commitName() {
        editing = false;
        String trimmed = name.trim();
        name = trimmed;
        if (!trimmed.equals(payload.label())) send("label", trimmed, 0, 0);
    }

    void resetName() {
        name = "";
        commitName();
    }

    /** Takes what the text field now holds, keeping only what a label accepts. */
    void edit(String text) {
        if (!editing) return;
        var accepted = new StringBuilder();
        for (char character : text.toCharArray()) {
            if (StringUtil.isAllowedChatCharacter(character)
                    && accepted.length() < SystemProbeConfig.MAX_LABEL_LENGTH) accepted.append(character);
        }
        name = accepted.toString();
    }

    /** Enter or Tab leaves the field and applies the name; other keys belong to the text field. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editing && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER
                || keyCode == GLFW.GLFW_KEY_TAB)) {
            commitName();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean wasEditing = editing;
        editing = false;
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        // A click anywhere but the field leaves it and applies the name.
        if (wasEditing && !editing) commitName();
        return handled;
    }

    @Override
    public void onClose() {
        if (editing) commitName();
        super.onClose();
    }

    static String severity(int severity) {
        return severity >= 3 ? "warning" : severity >= 2 ? "caution" : "normal";
    }

    static String percent(double ratio) {
        return Double.isNaN(ratio) ? "---" : String.format(Locale.ROOT, "%.0f%%", ratio * 100);
    }

    /** Slots from the hundredths the server counts in: whole numbers when they are, else one decimal. */
    static String slots(long hundredths) {
        return hundredths % 100 == 0 ? Long.toString(hundredths / 100)
                : String.format(Locale.ROOT, "%.1f", hundredths / 100.0);
    }

    static String amount(long value) {
        if (value >= 1_000_000_000L) return String.format(Locale.ROOT, "%.1fG", value / 1e9);
        if (value >= 1_000_000L) return String.format(Locale.ROOT, "%.1fM", value / 1e6);
        if (value >= 10_000L) return String.format(Locale.ROOT, "%.1fk", value / 1e3);
        return Long.toString(value);
    }
}
