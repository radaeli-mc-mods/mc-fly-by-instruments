package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.io.IoLabels;
import com.radaeli.aeronauticsflybyinstruments.io.IoOutput;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.network.IoChannelRow;
import com.radaeli.aeronauticsflybyinstruments.network.IoPortActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.IoPortScreenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * I/O Port: everything its block says, live, with a label per line; the port's name; and the output. A click on a
 * line picks which label the field below edits. Text applies with Enter, on leaving the field or on closing; the
 * screen asks the server for fresh readings every half second.
 */
public final class IoPortScreen extends HudScreen {
    private static final String KEY = "gui.aeronautics_fly_by_instruments.io_port.";
    private static final int WIDTH = 250;
    private static final int REFRESH_TICKS = 10;
    private static final int VISIBLE_CHANNELS = 9;

    private enum Field { NONE, NAME, LABEL }

    private final Consumer<IoPortActionPayload> sender;
    private IoPortScreenPayload payload;
    private String selected = "";
    private String name;
    private String label = "";
    private Field editing = Field.NONE;
    private int scroll;
    private int ticks;

    public IoPortScreen(IoPortScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    IoPortScreen(IoPortScreenPayload payload, Consumer<IoPortActionPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.payload = payload;
        this.sender = sender;
        this.name = payload.name();
        select(payload.channels().isEmpty() ? "" : payload.channels().getFirst().value().channel());
    }

    public static void openOrUpdate(IoPortScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof IoPortScreen open && open.position().equals(payload.position())) {
            open.accept(payload);
        } else {
            minecraft.setScreen(new IoPortScreen(payload));
        }
    }

    BlockPos position() { return payload.position(); }

    String selected() { return selected; }

    String label() { return label; }

    void accept(IoPortScreenPayload updated) {
        payload = updated;
        if (editing != Field.NAME) name = updated.name();
        if (row(selected) == null) select(updated.channels().isEmpty() ? "" : updated.channels().getFirst().value().channel());
        else if (editing != Field.LABEL && updated.error().isEmpty()) label = row(selected).label();
    }

    private IoChannelRow row(String channel) {
        for (IoChannelRow row : payload.channels()) {
            if (row.value().channel().equals(channel)) return row;
        }
        return null;
    }

    void select(String channel) {
        selected = channel;
        IoChannelRow row = row(channel);
        label = row == null ? "" : row.label();
    }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) send("refresh", "", 0);
    }

    void send(String action, String text, int value) {
        sender.accept(new IoPortActionPayload(payload.position(), action, selected, text, value));
    }

    @Override
    protected HudPanel build() {
        var palette = HudPanel.palette();
        String title = payload.name().isEmpty() ? tr(KEY + "title") : payload.name();
        HudPanel panel = new HudPanel(WIDTH).header(title, IoText.host(payload.host()));
        if (payload.value() > 0) panel.accent(palette.warning());

        panel.section(tr(KEY + "readings"), tr(KEY + "info_readings"));
        panel.scroll(VISIBLE_CHANNELS, scroll, row -> scroll = row, list -> {
            for (IoChannelRow row : payload.channels()) {
                String channel = row.value().channel();
                String text = IoText.channel(channel) + (row.label().isEmpty() ? "" : "  [" + row.label() + "]");
                list.row(text, IoText.value(row.value()),
                        channel.equals(selected) ? palette.accent() : palette.text(), () -> pick(channel));
                list.tooltip(tr(KEY + "row_note", channel));
            }
        });
        if (!selected.isEmpty()) {
            boolean refused = payload.error().equals("duplicate") || payload.error().equals("unknown_channel");
            panel.field(tr(KEY + "label"), label, tr(KEY + "label_empty"), editing == Field.LABEL, refused,
                    () -> focus(Field.LABEL), this::editLabel);
            panel.tooltip(tr(KEY + "label_note", IoText.channel(selected)));
            if (payload.error().equals("duplicate")) {
                panel.note(tr(KEY + "label_taken", payload.errorArg().isEmpty() ? tr(KEY + "unnamed") : payload.errorArg()));
            }
        }

        panel.section(tr(KEY + "name"), tr(KEY + "info_name"));
        panel.field(tr(KEY + "name"), name, tr(KEY + "name_empty"), editing == Field.NAME, false,
                () -> focus(Field.NAME), this::editName);

        panel.section(tr(KEY + "output"), tr(KEY + "info_output"));
        panel.choice(tr(KEY + "output_off"), "", !payload.enabled(), true, () -> setEnabled(false));
        panel.choice(tr(KEY + "output_on"), "", payload.enabled(), true, () -> setEnabled(true))
                .tooltip(tr(KEY + "output_on_note"));
        var control = payload.control();
        if (payload.enabled()) {
            panel.row(tr(KEY + "drives"), control.redstone().isEmpty() ? tr(KEY + "drives_nothing") : IoText.command(control.redstone()))
                    .tooltip(tr(KEY + "drives_note"));
            panel.stepper(tr(KEY + "manual"), Integer.toString(payload.manual()),
                    () -> setValue("manual", payload.manual() - 1), () -> setValue("manual", payload.manual() + 1))
                    .tooltip(tr(KEY + "manual_note"));
            panel.stepper(tr(KEY + "safe"), Integer.toString(payload.safe()),
                    () -> setValue("safe", payload.safe() - 1), () -> setValue("safe", payload.safe() + 1))
                    .tooltip(tr(KEY + "safe_note"));
            IoOutput.Source source = IoOutput.Source.values()[Math.clamp(payload.source(), 0, 2)];
            panel.row(tr(KEY + "driving"), payload.value() + "  (" + tr(KEY + "source." + source.name().toLowerCase(java.util.Locale.ROOT)) + ")");
            if (control.owner() >= 0) panel.row(tr(KEY + "owner"), IoText.owner(control.owner(), control.ownerName()));
            boolean mine = control.owner() == CommandOwner.Kind.SCREEN.ordinal();
            panel.buttons(List.of(tr(KEY + (mine ? "give_back" : "take_over"))),
                    List.of(() -> send("owner", "", mine ? 0 : 1))).tooltip(tr(KEY + "take_over_note"));
        }

        if (control.directCount() > 0) {
            panel.section(tr(KEY + "direct"), tr(KEY + "info_direct"));
            panel.choice(tr(KEY + "output_off"), "", !control.direct(), true, () -> send("direct", "", 0));
            panel.choice(tr(KEY + "output_on"), "", control.direct(), true, () -> send("direct", "", 1));
            if (control.hasAssembly() && control.direct()) {
                panel.choice(tr(KEY + "assembly"), "", control.assembly(), true,
                        () -> send("assembly", "", control.assembly() ? 0 : 1)).tooltip(tr(KEY + "assembly_note"));
            }
        }

        panel.section(tr(KEY + "link"), tr(KEY + "info_link"));
        panel.slots("", stacks(control.linkFirst(), control.linkSecond()), 2, tr(KEY + "link_hint"),
                items -> send("link", id(items, 0) + " " + id(items, 1), 0));
        return panel;
    }

    private static List<ItemStack> stacks(String first, String second) {
        List<ItemStack> result = new ArrayList<>();
        for (String id : List.of(first, second)) {
            if (!id.isEmpty()) result.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))));
        }
        return result;
    }

    private static String id(List<ItemStack> items, int slot) {
        return slot < items.size() && !items.get(slot).isEmpty()
                ? BuiltInRegistries.ITEM.getKey(items.get(slot).getItem()).toString() : "-";
    }

    private void pick(String channel) {
        commit();
        select(channel);
    }

    private void setEnabled(boolean enabled) {
        if (enabled != payload.enabled()) send("enabled", "", enabled ? 1 : 0);
    }

    void setValue(String action, int value) {
        send(action, "", Math.clamp(value, 0, IoOutput.MAX));
    }

    private void focus(Field field) {
        if (editing != field) commit();
        editing = field;
    }

    void editName(String text) {
        if (editing == Field.NAME) name = IoText.accept(text, IoLabels.MAX_LENGTH);
    }

    void editLabel(String text) {
        if (editing == Field.LABEL) label = IoText.accept(text, IoLabels.MAX_LENGTH);
    }

    /** Sends the text of the field being left, when it changed. */
    void commit() {
        Field left = editing;
        editing = Field.NONE;
        if (left == Field.NAME) {
            name = name.strip();
            if (!name.equals(payload.name())) send("name", name, 0);
        } else if (left == Field.LABEL && row(selected) != null) {
            label = label.strip();
            if (!label.equals(row(selected).label())) send("label", label, 0);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editing != Field.NONE && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER
                || keyCode == GLFW.GLFW_KEY_TAB)) {
            commit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Field before = editing;
        String typedName = name;
        String typedLabel = label;
        editing = Field.NONE;
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        // A click anywhere but the field leaves it and applies what was typed.
        if (before != Field.NONE && editing != before) {
            Field focused = editing;
            editing = before;
            if (before == Field.NAME) name = typedName;
            else label = typedLabel;
            commit();
            editing = focused;
        }
        return handled;
    }

    @Override
    public void onClose() {
        commit();
        super.onClose();
    }
}
