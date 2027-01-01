package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.client.EicasSourceHighlight;
import com.radaeli.aeronauticsflybyinstruments.client.FbiTheme;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDocument;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowEditing;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowKeeper;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowProblem;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowVariable;
import com.radaeli.aeronauticsflybyinstruments.network.FlowActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowActionPayload.Action;
import com.radaeli.aeronauticsflybyinstruments.network.FlowDevicesPayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowDraftPayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowLivePayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowNetwork;
import com.radaeli.aeronauticsflybyinstruments.network.FlowResultPayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowStatePayload;
import com.radaeli.ruilib.ui.Alignment;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.Button;
import com.radaeli.ruilib.ui.ButtonVariant;
import com.radaeli.ruilib.ui.Column;
import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.IconButton;
import com.radaeli.ruilib.ui.Label;
import com.radaeli.ruilib.ui.Modal;
import com.radaeli.ruilib.ui.Row;
import com.radaeli.ruilib.ui.ScrollView;
import com.radaeli.ruilib.ui.Shortcut;
import com.radaeli.ruilib.ui.SidePanel;
import com.radaeli.ruilib.ui.SidePanels;
import com.radaeli.ruilib.ui.Spacer;
import com.radaeli.ruilib.ui.Stack;
import com.radaeli.ruilib.ui.SurfaceVariant;
import com.radaeli.ruilib.ui.Toggle;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContainer;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiIcons;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiText;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.graph.NodeCanvas;
import com.radaeli.ruilib.ui.graph.NodeChoice;
import com.radaeli.ruilib.ui.graph.NodePalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static com.radaeli.aeronauticsflybyinstruments.client.flow.FlowParts.*;

/** The whole editor: the bar at the top, the canvas between its panels, and the talk with the server. */
final class FlowDesk extends UiContainer implements FlowEditor.Host {
    private static final int BAR = 22, BANNER = 15;
    /** Draft goes to the server this long after the last change, so that a drag is one message. */
    private static final int SAVE_TICKS = 15, KEEP_TICKS = 60;
    private static final String DEVICES = "#devices";
    /** As the player left them, for as long as the game is open. */
    private static final int[] WIDTHS = {150, 168};
    private static final boolean[] FOLDED = {false, false};
    private static List<String> recent = List.of();

    private final BlockPos position;
    private FlowEditorScreen screen;
    private final FlowEditor editor;
    private final NodeCanvas canvas;
    private final NodePalette palette;
    private final FlowInspector inspector;
    private final FlowDevicesPage devicesPage;
    private static final int NARROW = 700;
    private final SidePanels panels;
    private boolean sized;
    private final Pages pages = new Pages();
    private final Stack middle = new Stack(Alignment.STRETCH, Alignment.STRETCH);
    private final UiComponent examples;
    private final Row bar = new Row(4, Alignment.START, Alignment.CENTER);
    private final Row tabs = new Row(2, Alignment.START, Alignment.STRETCH);
    private final Button flowButton;
    private final Button back;
    /** The flow a subflow was opened from. */
    private String cameFrom = "";
    private final Toggle enabled;
    private final Button discard;
    private final Button apply;
    private final Button problemsButton;
    private final Label status = new Label(Component.empty(), FbiTheme.CANVAS);
    private final Label banner = new Label(Component.empty(), FbiTheme.BRASS_BRIGHT).setOverflow(UiText.Overflow.ELLIPSIS, 1);
    private final IconButton[] pageButtons = new IconButton[FlowInspector.Page.values().length];
    private final Button flowTab;
    private final Button devicesTab;

    private List<FlowStatePayload.Past> history = List.of();
    private boolean mine;
    private String otherEditor = "";
    private boolean holding;
    private boolean stopped;
    private int unsaved = -1;
    private int ticks;
    private long shownRevision = -1;
    private long paletteRevision = -1;
    private boolean closed;

    FlowDesk(FlowStatePayload payload) {
        position = payload.position();
        editor = new FlowEditor(this);
        canvas = new NodeCanvas(editor, editor);
        canvas.setRecent(recent);
        canvas.fitReadable();
        palette = new NodePalette(canvas);
        inspector = new FlowInspector(this, editor);
        devicesPage = new FlowDevicesPage(this, editor);
        examples = new Centered(examples());
        middle.add(canvas);

        for (FlowInspector.Page page : FlowInspector.Page.values()) {
            var icon = switch (page) {
                case NODE -> FlowLook.CONTROL;
                case PROBLEMS -> FlowLook.WARNING;
                case VARIABLES -> FlowLook.VARIABLE;
                case HISTORY -> UiIcons.HISTORY;
            };
            IconButton button = new IconButton(FlowText.tr("page." + page.name().toLowerCase(java.util.Locale.ROOT)), icon, () -> page(page));
            button.setPreferredSize(24, 16);
            pageButtons[page.ordinal()] = tabs.add(button);
        }
        UiContainer side = new UiContainer() {
            {
                add(tabs);
                add(inspector);
            }

            @Override
            protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
                return new UiSize(maxWidth, maxHeight);
            }

            @Override
            protected void layoutChildren(Font font, UiTheme theme) {
                tabs.layout(font, theme, new Bounds(bounds().x(), bounds().y(), bounds().width(), Math.min(16, bounds().height())));
                inspector.layout(font, theme, new Bounds(bounds().x(), bounds().y() + 20, bounds().width(), Math.max(0, bounds().height() - 20)));
            }
        };
        panels = new SidePanels(remembered(0, new SidePanel(FlowText.tr("palette"), palette)), middle,
                remembered(1, new SidePanel(FlowText.tr("details"), side)));
        pages.show(panels);

        flowButton = button(Component.empty(), this::flowMenu);
        back = button(Component.literal("\u2039"), () -> openFlow(parent()));
        back.setPreferredSize(16, LINE);
        flowTab = button(FlowText.tr("tab.flow"), () -> tab(false));
        devicesTab = button(FlowText.tr("tab.devices"), () -> tab(true));
        flowTab.setVariant(ButtonVariant.PRIMARY);
        enabled = new Toggle(FlowText.tr("enabled"), this::enable);
        problemsButton = button(Component.empty(), () -> {
            tab(false);
            panels.right().setFolded(false);
            page(FlowInspector.Page.PROBLEMS);
            relayout(panels);
        });
        discard = button(FlowText.tr("discard"), this::discard);
        apply = button(FlowText.tr("apply"), this::apply);
        apply.setVariant(ButtonVariant.PRIMARY);
        arrangeBar();
        add(bar);
        add(banner);
        add(pages);
        receive(payload);
    }

    /** In the middle of the canvas, which keeps every click beside it. */
    private static final class Centered extends UiContainer {
        private final UiComponent part;

        private Centered(UiComponent part) {
            this.part = add(part);
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, maxHeight);
        }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            int width = Math.min(230, bounds().width());
            int height = Math.min(part.measure(font, theme, width, bounds().height()).height(), bounds().height());
            part.layout(font, theme, new Bounds(bounds().centerX() - width / 2, bounds().centerY() - height / 2, width, height));
        }

        @Override
        public UiComponent hitTest(double mouseX, double mouseY) {
            UiComponent hit = super.hitTest(mouseX, mouseY);
            return hit != null && hit.isFocusable() ? hit : null;
        }

        /** What is dragged from the list falls on the canvas behind. */
        @Override
        public UiComponent inspectionHitTest(double mouseX, double mouseY) {
            return null;
        }
    }

    private void arrangeBar() {
        for (UiComponent part : List.copyOf(bar.children())) bar.remove(part);
        bar.add(flowTab);
        bar.add(devicesTab);
        bar.add(Spacer.fixed(4, 1));
        if (editor.isSubflow()) bar.add(back);
        bar.add(flowButton);
        bar.add(enabled);
        bar.add(Spacer.flex());
        bar.add(problemsButton);
        bar.add(status);
        bar.add(discard);
        bar.add(apply);
    }

    private static SidePanel remembered(int side, SidePanel panel) {
        panel.setPanelWidth(WIDTHS[side]).setFolded(FOLDED[side]);
        return panel.setOnChange(() -> {
            WIDTHS[side] = panel.panelWidth();
            FOLDED[side] = panel.isFolded();
        });
    }

    private Column examples() {
        Column column = new Column(4, Alignment.CENTER, Alignment.STRETCH);
        column.setPreferredSize(230, null);
        column.add(heading(FlowText.tr("empty.title")));
        column.add(note(FlowText.tr("empty.hint")));
        for (String example : FlowExamples.ALL) {
            Button button = button(FlowText.tr("example." + example), () -> {
                editor.insert(FlowExamples.of(example, editor.devices()), 0, 0);
                focusCanvas();
                canvas.fitReadable();
            });
            button.setPreferredSize(null, 18);
            column.add(button);
        }
        return column;
    }

    void attach(FlowEditorScreen screen) {
        this.screen = screen;
        var keys = screen.shortcuts();
        keys.bind(Shortcut.character('['), FlowText.tr("key.fold_left"), () -> fold(panels.left()));
        keys.bind(Shortcut.character(']'), FlowText.tr("key.fold_right"), () -> fold(panels.right()));
        keys.bind(Shortcut.character('?'), FlowText.tr("shortcuts"), this::shortcuts);
        keys.bind(Shortcut.key(GLFW.GLFW_KEY_C), FlowText.tr("key.fold_node"), () -> {
            if (!canvas.selection().isEmpty()) editor.fold(canvas.selection());
        });
        keys.bind(Shortcut.command(GLFW.GLFW_KEY_S), FlowText.tr("apply"), this::apply);
    }

    private void fold(SidePanel panel) {
        panel.setFolded(!panel.isFolded());
        FOLDED[panel == panels.left() ? 0 : 1] = panel.isFolded();
        relayout(panels);
    }

    // Layout

    @Override
    protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
        return new UiSize(maxWidth, maxHeight);
    }

    @Override
    protected void layoutChildren(Font font, UiTheme theme) {
        Bounds at = bounds();
        int top = BAR + (bannerText.isEmpty() ? 0 : BANNER);
        bar.layout(font, theme, new Bounds(at.x() + 4, at.y(), Math.max(0, at.width() - 8), BAR));
        banner.layout(font, theme, new Bounds(at.x() + 6, at.y() + BAR + 3, Math.max(0, at.width() - 12), bannerText.isEmpty() ? 0 : 9));
        // On a small window the canvas comes first; the details open at the arrow.
        if (!sized && at.width() > 0) {
            sized = true;
            if (at.width() < NARROW && !FOLDED[1]) panels.right().setFolded(true);
        }
        pages.layout(font, theme, new Bounds(at.x(), at.y() + top, at.width(), Math.max(0, at.height() - top)));
    }

    @Override
    public void render(UiContext context) {
        UiPaint.rect(context, bounds(), FbiTheme.METAL_DARK);
        UiPaint.rect(context, new Bounds(bounds().x(), bounds().y() + BAR - 1, bounds().width(), 1), FbiTheme.BRASS_SHADE);
        if (!bannerText.isEmpty()) UiPaint.rect(context, new Bounds(bounds().x(), bounds().y() + BAR, bounds().width(), BANNER), FbiTheme.METAL_LIGHT);
        super.render(context);
    }

    private String bannerText = "";

    private void banner(Component text) {
        String words = text.getString();
        if (words.equals(bannerText)) return;
        bannerText = words;
        banner.setText(text);
        relayout(this);
    }

    /** Places a part again after its content changed. */
    void relayout(UiComponent part) {
        if (screen == null || part.bounds().width() == 0 && part != this) return;
        part.layout(Minecraft.getInstance().font, FbiTheme.THEME, part.bounds());
    }

    // What is on screen

    List<FlowStatePayload.Past> history() { return history; }
    Set<Integer> selected() { return canvas.selection(); }

    private void page(FlowInspector.Page page) {
        inspector.page(page);
        for (IconButton button : pageButtons) button.setSelected(button == pageButtons[page.ordinal()]);
    }

    private boolean showsDevices() { return pages.shown() == devicesPage; }

    private void tab(boolean devices) {
        pages.show(devices ? devicesPage : panels);
        flowTab.setVariant(devices ? ButtonVariant.DEFAULT : ButtonVariant.PRIMARY);
        devicesTab.setVariant(devices ? ButtonVariant.PRIMARY : ButtonVariant.DEFAULT);
        relayout(pages);
        if (devices) devicesPage.rebuild();
        keep();
        refresh();
        if (!devices) focusCanvas();
    }

    void focusCanvas() {
        if (screen != null) screen.focus(canvas);
    }

    /** Brings everything around the canvas up to date. */
    private void refresh() {
        boolean editable = !editor.readOnly();
        Flow flow = editor.flow();
        flowButton.setLabel(Component.literal((editor.isSubflow() ? "\u25B8 " : "") + flow.name() + "  \u25BE"));
        Flow running = editor.applied().flow(flow.id());
        if (bar.children().contains(back) != editor.isSubflow()) arrangeBar();
        if (editor.isSubflow()) back.tooltip(FlowText.tr("back_to", editor.document().flow(parent()).name()));
        enabled.setSelected(flow.enabled());
        enabled.setEnabled(editable && !editor.isSubflow());
        int blocked = (int) editor.problems().stream().filter(problem -> problem.code().blocks).count(), all = editor.problems().size();
        problemsButton.setLabel(Component.literal("\u26A0 " + all));
        problemsButton.tooltip(FlowText.tr(all == 0 ? "no_problems" : "problems_count", all));
        problemsButton.setEnabled(all > 0);
        int changes = editor.changes();
        status.setText(stopped ? FlowText.tr("status.steps") : running == null && changes == 0 ? Component.empty()
                : changes > 0 ? FlowText.tr(changes == 1 ? "change" : "changes", changes)
                : !flow.enabled() ? FlowText.tr("status.off") : FlowText.tr("status.current"));
        discard.setEnabled(editable && changes > 0);
        apply.setEnabled(editable && changes > 0);
        apply.tooltip(blocked > 0 ? FlowText.tr("apply.blocked") : FlowText.tr("apply.hint"));
        banner(!mine ? FlowText.tr("banner.other", otherEditor) : holding ? FlowText.tr("banner.holding") : Component.empty());
        boolean empty = flow.isEmpty() && editable;
        if (empty != middle.children().contains(examples)) {
            if (empty) {
                middle.add(examples);
            } else {
                middle.remove(examples);
            }
            relayout(middle);
        }
        relayout(bar);
    }

    void tick() {
        ticks++;
        if (unsaved >= 0 && --unsaved < 0) save();
        if (ticks % KEEP_TICKS == 0) keep();
        boolean news = shownRevision != editor.revision();
        if (paletteRevision != editor.revision()) {
            paletteRevision = editor.revision();
            palette.setChoices(editor.readOnly() ? List.of() : new FlowPalette(editor).everything());
        }
        if (news && !inspector.busy() && !devicesPage.busy()) {
            shownRevision = editor.revision();
            inspector.rebuild();
            if (showsDevices()) devicesPage.rebuild();
        }
        recent = canvas.recent();
    }

    private String parent() {
        return editor.document().flow(cameFrom) != null ? cameFrom : editor.document().flows().getFirst().id();
    }

    // From the editor

    @Override
    public void changed() {
        unsaved = SAVE_TICKS;
        refresh();
    }

    @Override
    public void selectionChanged() {
        if (inspector == null) return;
        if (!canvas.selection().isEmpty() && inspector.page() != FlowInspector.Page.NODE) page(FlowInspector.Page.NODE);
        else inspector.rebuild();
    }

    @Override
    public void warn(Component message) {
        screen.toastHost().warning(message);
    }

    void menu(Bounds anchor, List<ContextMenu.Item> items) {
        if (!items.isEmpty()) screen.showOverlay(new ContextMenu(anchor, items));
    }

    @Override
    public void point(int id) {
        FlowNode node = editor.flow().node(id);
        if (node == null || editor.readOnly()) return;
        List<DeviceInfo> fitting = FlowCards.pointable(node, editor.devices());
        if (fitting.isEmpty()) {
            warn(FlowText.tr("nothing_to_point"));
            return;
        }
        String was = node.device() == null ? "" : node.device().type();
        List<DeviceInfo> sorted = fitting.stream().sorted(java.util.Comparator.<DeviceInfo, Boolean>comparing(info -> !info.type().equals(was))
                .thenComparing(FlowText::device, String.CASE_INSENSITIVE_ORDER)).toList();
        Bounds area = canvas.nodeArea(id);
        List<ContextMenu.Item> items = new ArrayList<>();
        for (DeviceInfo info : sorted) {
            FlowLook look = FlowLook.device(info.type());
            String detail = FlowText.detail(info, editor.devices()), name = FlowText.device(info);
            items.add(ContextMenu.Item.action(Component.literal(detail.isEmpty() ? name : name + " \u00B7 " + detail), () -> {
                FlowNode now = editor.flow().node(id);
                if (now != null) editor.pointTo(now, info);
            }).withIcon(look));
        }
        menu(area == null ? canvas.bounds() : area, items);
    }

    @Override
    public void openFlow(String id) {
        if (!editor.isSubflow()) cameFrom = editor.flowId();
        editor.show(id);
        canvas.clearSelection();
        canvas.fitReadable();
        keep();
        refresh();
        inspector.rebuild();
    }

    @Override
    public void offer(List<NodeChoice> choices, double x, double y, Consumer<NodeChoice> chosen) {
        List<ContextMenu.Item> items = new ArrayList<>();
        for (NodeChoice choice : choices) items.add(ContextMenu.Item.action(FlowText.tr("put_between", choice.label()), () -> chosen.accept(choice)).withIcon(choice.icon()));
        screen.showOverlay(new ContextMenu(x, y, items));
    }

    @Override
    public void newVariable(int node) {
        Entry name = new Entry(FlowText.tr("variable.name_hint"), "", 32, typed -> { });
        FlowType[] type = {FlowType.NUMBER};
        boolean sums = node != 0 && editor.flow().node(node).type().equals(FlowNodes.ADD);
        Button[] kind = new Button[1];
        kind[0] = button(Component.literal(FlowText.dataType(type[0])), () -> menu(kind[0].bounds(),
                List.of(FlowType.NUMBER, FlowType.BOOL, FlowType.TEXT).stream().map(each -> ContextMenu.Item.action(Component.literal(FlowText.dataType(each)), () -> {
                    type[0] = each;
                    kind[0].setLabel(Component.literal(FlowText.dataType(each)));
                })).toList()));
        kind[0].setEnabled(!sums);
        Runnable create = () -> {
            String typed = name.value().strip();
            if (typed.isEmpty()) {
                name.setInvalid(true);
                return;
            }
            String id = FlowEditing.newId();
            var variables = new ArrayList<>(editor.document().variables());
            variables.add(new FlowVariable(id, typed, type[0], type[0] == FlowType.BOOL ? "false" : type[0] == FlowType.NUMBER ? "0" : ""));
            FlowDocument changed = editor.document().withVariables(variables);
            FlowNode target = node == 0 ? null : editor.flow().node(node);
            if (target != null) changed = changed.with(FlowEditing.with(editor.flow(), target.with(FlowNodes.VARIABLE, id)));
            editor.change(changed, null);
            screen.closeModal();
        };
        name.onEnter(create);
        dialog(FlowText.tr("variable.new"), 220, 104, create, FlowText.tr("create"), new Pair(FlowText.tr("name"), name),
                new Pair(FlowText.tr("variable.type"), kind[0]));
        screen.focus(name);
    }

    private Button dialog(Component title, int width, int height, Runnable action, Component label, UiComponent... parts) {
        Column column = column(parts);
        column.add(Spacer.flex());
        Row buttons = new Row(4, Alignment.END, Alignment.CENTER);
        buttons.add(button(FlowText.tr("cancel"), screen::closeModal));
        Button confirm = button(label, action);
        confirm.setVariant(ButtonVariant.PRIMARY);
        buttons.add(confirm);
        column.add(buttons);
        screen.showModal(new Modal(title, column, width, height));
        return confirm;
    }

    @Override
    public List<ContextMenu.Item> menu(Set<Integer> ids) {
        List<ContextMenu.Item> items = new ArrayList<>();
        FlowNode node = ids.size() == 1 ? editor.flow().node(ids.iterator().next()) : null;
        boolean editable = !editor.readOnly();
        DeviceInfo info = node == null ? null : editor.context().device(node.device());
        if (node != null && node.type().equals(FlowNodes.SUBFLOW)) items.add(ContextMenu.Item.action(FlowText.tr("open_subflow"), () -> openFlow(node.text(FlowNodes.FLOW, ""))));
        if (node != null && editable && (node.type().equals(FlowNodes.DEVICE) || node.device() != null)) {
            items.add(ContextMenu.Item.action(FlowText.tr(info == null ? "point" : "point_other"), () -> point(node.id())));
        }
        if (info != null) items.add(ContextMenu.Item.action(FlowText.tr("show_in_world"), () -> showInWorld(info)));
        boolean groupable = ids.stream().map(editor.flow()::node).anyMatch(each -> each != null
                && !each.type().equals(FlowNodes.SUBFLOW_IN) && !each.type().equals(FlowNodes.SUBFLOW_OUT));
        if (editable && groupable) {
            items.add(ContextMenu.Item.action(FlowText.tr("key.fold_node"), () -> editor.fold(ids)).withShortcut(Shortcut.key(GLFW.GLFW_KEY_C)));
            items.add(ContextMenu.Item.action(FlowText.tr("make_subflow"), () -> group(ids)));
        }
        return items;
    }

    private void group(Set<Integer> ids) {
        String id = FlowEditing.newId(), name = FlowText.str("new_subflow", editor.document().subflows().size() + 1);
        FlowDocument grouped = FlowEditing.group(editor.document(), editor.flowId(), ids, id, name, editor.devices(), (node, pin) -> {
            String words = FlowText.pin(node, pin, editor.context());
            return words.isBlank() ? FlowText.dataType(pin.type()) : words;
        });
        if (grouped == null) warn(FlowText.tr("cannot_group"));
        else editor.change(grouped, null);
    }

    // The bar

    private void flowMenu() {
        List<ContextMenu.Item> items = new ArrayList<>();
        boolean editable = !editor.readOnly();
        for (Flow flow : editor.document().flows()) {
            items.add(ContextMenu.Item.action(Component.literal((flow.enabled() ? "" : "\u25CB ") + flow.name()), () -> openFlow(flow.id()))
                    .withIcon(flow.id().equals(editor.flowId()) ? UiIcons.CONFIRM : null));
        }
        for (Flow flow : editor.document().subflows()) {
            items.add(ContextMenu.Item.action(Component.literal("\u25B8 " + flow.name()), () -> openFlow(flow.id()))
                    .withIcon(flow.id().equals(editor.flowId()) ? UiIcons.CONFIRM : null));
        }
        items.add(ContextMenu.Item.SEPARATOR);
        if (editable) {
            items.add(ContextMenu.Item.action(FlowText.tr("menu.new_flow"), () -> {
                String id = FlowEditing.newId();
                editor.change(editor.document().with(Flow.empty(id, FlowText.str("new_flow", editor.document().flows().size() + 1))), null);
                openFlow(id);
            }).withIcon(UiIcons.PLUS));
            items.add(ContextMenu.Item.action(FlowText.tr("menu.new_subflow"), () -> {
                String id = FlowEditing.newId();
                List<Flow> subflows = new ArrayList<>(editor.document().subflows());
                subflows.add(FlowEditing.emptySubflow(id, FlowText.str("new_subflow", subflows.size() + 1)));
                editor.change(editor.document().withSubflows(subflows), null);
                openFlow(id);
            }).withIcon(UiIcons.PLUS));
            items.add(ContextMenu.Item.action(FlowText.tr("menu.rename"), this::rename));
        }
        items.add(ContextMenu.Item.action(FlowText.tr("menu.export"), () -> {
            Flow flow = editor.flow();
            List<Integer> all = new ArrayList<>(flow.nodes().stream().map(FlowNode::id).toList());
            flow.frames().forEach(area -> all.add(area.id()));
            flow.notes().forEach(area -> all.add(area.id()));
            if (all.isEmpty()) return;
            FlowEditor.setClipboard(FlowEditing.clip(FlowEditing.remembering(editor.document(), editor.devices()), flow.id(), all));
            screen.toastHost().success(FlowText.tr("exported"));
        }));
        if (editable) {
            items.add(ContextMenu.Item.action(FlowText.tr("menu.import"), this::importFlow));
            items.add(ContextMenu.Item.SEPARATOR);
            items.add(ContextMenu.Item.action(FlowText.tr("menu.delete"), this::delete));
        }
        menu(flowButton.bounds(), items);
    }

    private void rename() {
        Entry name = new Entry(Component.empty(), editor.flow().name(), 48, typed -> { });
        Runnable save = () -> {
            if (!name.value().isBlank()) editor.change(editor.flow().named(name.value().strip()), null);
            screen.closeModal();
        };
        name.onEnter(save);
        dialog(FlowText.tr("menu.rename"), 220, 84, save, FlowText.tr("save"), new Pair(FlowText.tr("name"), name));
        screen.focus(name);
    }

    private void importFlow() {
        FlowDocument clip = FlowEditor.parse(Minecraft.getInstance().keyboardHandler.getClipboard());
        if (clip == null) {
            warn(FlowText.tr("nothing_to_import"));
            return;
        }
        String id = FlowEditing.newId(), given = clip.flows().getFirst().name();
        FlowDocument with = editor.document().with(Flow.empty(id, given.isBlank() ? FlowText.str("new_flow", editor.document().flows().size() + 1) : freeName(given)));
        editor.change(FlowEditing.paste(with, id, clip, 0, 0, editor.devices()).document(), null);
        openFlow(id);
    }

    /** The name itself or, when another flow has it, the name and a number. */
    private String freeName(String wanted) {
        var taken = editor.document().flows().stream().map(flow -> flow.name().toLowerCase(java.util.Locale.ROOT)).toList();
        String name = wanted;
        for (int number = 2; taken.contains(name.toLowerCase(java.util.Locale.ROOT)); number++) name = wanted + " " + number;
        return name;
    }

    private void delete() {
        Flow flow = editor.flow();
        dialog(FlowText.tr("menu.delete"), 240, 96, () -> {
            screen.closeModal();
            FlowDocument document = editor.document();
            if (editor.isSubflow()) {
                document = document.withSubflows(document.subflows().stream().filter(each -> !each.id().equals(flow.id())).toList());
            } else {
                document = document.withFlows(document.flows().stream().filter(each -> !each.id().equals(flow.id())).toList());
                if (document.flows().isEmpty()) document = document.with(Flow.empty(FlowEditing.newId(), FlowText.str("first_flow")));
            }
            editor.change(document, null);
        }, FlowText.tr("delete"), note(FlowText.tr("delete_sure", flow.name())));
    }

    private void enable(boolean on) {
        Flow flow = editor.flow();
        // The switch works at once on what runs; a flow that was never applied only remembers it.
        save();
        send(Action.ENABLE, flow.id(), "", on ? 1 : 0);
    }

    private void discard() {
        dialog(FlowText.tr("discard"), 240, 96, () -> {
            screen.closeModal();
            unsaved = -1;
            sendDraft();
            send(Action.DISCARD, "", "", 0);
        }, FlowText.tr("discard"), note(FlowText.tr("discard_sure", editor.changes())));
    }

    private void apply() {
        if (editor.readOnly() || editor.changes() == 0) return;
        if (editor.problems().stream().anyMatch(problem -> problem.code().blocks)) {
            panels.right().setFolded(false);
            tab(false);
            page(FlowInspector.Page.PROBLEMS);
            warn(FlowText.tr("apply.blocked"));
            return;
        }
        List<DeviceInfo> off = FlowKeeper.toTurnOn(editor.context());
        if (off.isEmpty()) {
            sendApply();
            return;
        }
        ScrollView names = new ScrollView(1).setSurface(SurfaceVariant.PLAIN);
        for (DeviceInfo info : off) {
            FlowLook look = FlowLook.device(info.type());
            names.add(new Line(Component.literal(FlowText.device(info)), () -> Component.literal(FlowText.detail(info, editor.devices())), null).icon(look, look.color));
        }
        names.setPreferredSize(null, Math.min(5, off.size()) * 14);
        // Ctrl+S and then Enter is enough to apply.
        Button confirm = dialog(FlowText.tr("apply"), 260, 104 + Math.min(5, off.size()) * 14, () -> {
            screen.closeModal();
            sendApply();
        }, FlowText.tr("apply"), note(FlowText.tr("turns_on")), names);
        screen.focus(confirm);
    }

    private void sendApply() {
        unsaved = -1;
        sendDraft();
        send(Action.APPLY, "", "", 0);
    }

    void goTo(FlowProblem problem) {
        if (!problem.flow().equals(editor.flowId())) openFlow(problem.flow());
        if (problem.node() == 0) return;
        canvas.select(problem.node());
        canvas.reveal(problem.node());
        focusCanvas();
    }

    void shortcuts() {
        ScrollView keys = new ScrollView(2).setSurface(SurfaceVariant.PLAIN);
        for (String key : List.of("add", "pull", "pan", "zoom", "select", "select_all", "undo", "copy", "duplicate", "delete", "frame", "arrange",
                "fit", "pins", "write", "fold_node", "fold_panels", "apply", "close")) {
            keys.add(new Line(FlowText.tr("key." + key), () -> FlowText.tr("key." + key + ".keys"), null));
        }
        screen.showModal(new Modal(FlowText.tr("shortcuts"), keys, 320, 240));
    }

    // To the server

    private void send(Action action, String target, String text, int value) {
        PacketDistributor.sendToServer(new FlowActionPayload(position, action, target, text, value));
    }

    private void keep() {
        if (!closed) send(Action.KEEP, showsDevices() ? DEVICES : editor.flowId(), "", 0);
    }

    private void save() {
        unsaved = -1;
        if (mine) sendDraft();
    }

    private void sendDraft() {
        PacketDistributor.sendToServer(new FlowDraftPayload(position, FlowEditing.remembering(editor.document(), editor.devices())));
    }

    void restore(int index) {
        unsaved = -1;
        send(Action.RESTORE, "", "", index);
    }

    void rename(DeviceInfo info, String name) {
        send(Action.NAME, info.ref().id().toString(), name.strip(), 0);
    }

    void label(DeviceInfo info, String channel, String label) {
        send(Action.LABEL, info.ref().id() + " " + channel, label.strip(), 0);
    }

    void resetVariable(FlowVariable variable) {
        send(Action.VARIABLE, variable.id(), variable.initial(), 0);
    }

    void showInWorld(DeviceInfo info) {
        EicasSourceHighlight.showFor(position.offset(info.ref().offset()), 10);
        Minecraft.getInstance().setScreen(null);
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(FlowText.tr("shown_in_world", FlowText.device(info)), true);
    }

    /** What was not sent yet goes now; it is a draft, so nothing starts to run. */
    void close() {
        if (closed) return;
        if (unsaved >= 0) save();
        send(Action.CLOSE, "", "", 0);
        closed = true;
    }

    // From the server

    boolean isFor(BlockPos pos) {
        return position.equals(pos);
    }

    void receive(FlowStatePayload payload) {
        mine = payload.mine();
        otherEditor = payload.editor();
        history = payload.history();
        boolean first = payload.reason() == FlowStatePayload.Reason.OPEN;
        // While someone else edits, every draft of theirs is shown; one's own is only replaced when it was asked for.
        if (first || payload.reason() == FlowStatePayload.Reason.DRAFT || !mine) {
            boolean same = !first && payload.draft().equals(FlowEditing.remembering(editor.document(), payload.devices()));
            if (same) editor.update(payload.applied(), payload.devices(), mine);
            else editor.load(payload.draft(), payload.applied(), payload.devices(), mine, payload.maxNodes());
        } else {
            editor.update(payload.applied(), payload.devices(), mine);
        }
        if (first) page(FlowInspector.Page.NODE);
        if (screen != null) {
            refresh();
            keep();
        }
    }

    void opened() {
        refresh();
        keep();
    }

    void receive(FlowDevicesPayload payload) {
        holding = payload.holding();
        editor.devices(payload.devices());
        refresh();
    }

    void receive(FlowLivePayload payload) {
        if (!payload.flow().equals(showsDevices() ? DEVICES : editor.flowId())) return;
        editor.live(payload.fresh(), payload.changed(), payload.fired(), payload.ran());
        if (stopped != payload.stopped()) {
            stopped = payload.stopped();
            refresh();
        }
    }

    void receive(FlowResultPayload payload) {
        switch (payload.kind()) {
            case APPLIED -> screen.toastHost().success(FlowText.tr("applied"));
            case REFUSED -> {
                page(FlowInspector.Page.PROBLEMS);
                warn(payload.problems().isEmpty() ? FlowText.tr("apply.blocked") : Component.literal(FlowText.problem(payload.problems().getFirst(), null)));
            }
            case NOT_YOUR_TURN -> warn(FlowText.tr("banner.other", otherEditor));
            case LABEL_TAKEN -> warn(FlowText.tr("devices.taken", payload.detail()));
            case GONE -> {
                closed = true;
                Minecraft.getInstance().setScreen(null);
                var player = Minecraft.getInstance().player;
                if (player != null) player.displayClientMessage(FlowText.tr("gone"), true);
            }
        }
    }
}
