package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.io.IoManagerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.device.Device;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceDirectory;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceRef;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceValue;
import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowContext;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDevice;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDevices;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDocument;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowGraph;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowKeeper;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowPin;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowRuntime;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The flow editor between the players who have it open and the Manager. One player edits at a time and the others watch.
 * The server trusts nothing but the draft itself: reach, turn, size and graph are checked here.
 */
public final class FlowNetwork {
    /** Without a word from the screen for this long, the player is gone and the turn is free. */
    public static final int LEASE_TICKS = 300;
    public static final int LIVE_TICKS = 4;
    private static final int DEVICE_TICKS = 10;

    private static final class Viewer {
        private final UUID player;
        private String flow = "";
        private long seenAt;
        private Map<String, FlowLivePayload.Live> sent = new HashMap<>();
        private String sentFlow;

        private Viewer(UUID player, long now) {
            this.player = player;
            this.seenAt = now;
        }
    }

    private static final class Session {
        private final Map<UUID, Viewer> viewers = new LinkedHashMap<>();
        private UUID editor;
        private List<DeviceInfo> devices = List.of();
        private boolean holding;
        private int revision;
    }

    private static final Map<IoManagerBlockEntity, Session> SESSIONS = new WeakHashMap<>();

    private FlowNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NetworkProtocol.VERSION);
        registrar.playToClient(FlowStatePayload.TYPE, FlowStatePayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) com.radaeli.aeronauticsflybyinstruments.client.flow.FlowClient.state(payload);
        }));
        registrar.playToClient(FlowDevicesPayload.TYPE, FlowDevicesPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) com.radaeli.aeronauticsflybyinstruments.client.flow.FlowClient.devices(payload);
        }));
        registrar.playToClient(FlowResultPayload.TYPE, FlowResultPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) com.radaeli.aeronauticsflybyinstruments.client.flow.FlowClient.result(payload);
        }));
        registrar.playToClient(FlowLivePayload.TYPE, FlowLivePayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) com.radaeli.aeronauticsflybyinstruments.client.flow.FlowClient.live(payload);
        }));
        registrar.playToServer(FlowDraftPayload.TYPE, FlowDraftPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() ->
                draft(context.player(), payload)));
        registrar.playToServer(FlowActionPayload.TYPE, FlowActionPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() ->
                action(context.player(), payload)));
    }

    private static IoManagerBlockEntity manager(Player player, BlockPos position) {
        return player instanceof ServerPlayer server && server.level().hasChunkAt(position)
                && server.level().getBlockEntity(position) instanceof IoManagerBlockEntity manager
                && PanelSpatial.canReach(server, manager) ? manager : null;
    }

    public static void open(ServerPlayer player, IoManagerBlockEntity manager) {
        if (!PanelSpatial.canReach(player, manager)) return;
        Session session = SESSIONS.computeIfAbsent(manager, ignored -> new Session());
        long now = player.level().getGameTime();
        if (session.viewers.isEmpty()) {
            session.devices = describe(manager);
            session.revision = manager.flows().revision();
        }
        session.viewers.put(player.getUUID(), new Viewer(player.getUUID(), now));
        boolean free = session.editor == null;
        if (free) {
            session.editor = player.getUUID();
            // What was left undone last time can still be had back after this visit changes it.
            manager.flows().keepDraft(player.getGameProfile().getName());
        }
        send(manager, session, player, FlowStatePayload.Reason.OPEN);
    }

    private static List<DeviceInfo> describe(IoManagerBlockEntity manager) {
        var level = manager.getLevel();
        List<DeviceInfo> all = FlowDevices.describe(level, DeviceDirectory.of(level, manager.getBlockPos()));
        return all.size() > FlowStatePayload.MAX_DEVICES ? all.subList(0, FlowStatePayload.MAX_DEVICES) : all;
    }

    private static void send(IoManagerBlockEntity manager, Session session, ServerPlayer player, FlowStatePayload.Reason reason) {
        FlowKeeper flows = manager.flows();
        boolean mine = player.getUUID().equals(session.editor);
        ServerPlayer editor = session.editor == null ? null : player.server.getPlayerList().getPlayer(session.editor);
        PacketDistributor.sendToPlayer(player, new FlowStatePayload(manager.getBlockPos(), reason, flows.applied(), flows.draft(), mine,
                mine || editor == null ? "" : editor.getGameProfile().getName(), ModConfig.FLOW_MAX_NODES.get(),
                flows.history().stream().map(past -> new FlowStatePayload.Past(past.applied(), past.time(), past.player(),
                        past.document().nodeCount())).toList(), session.devices));
    }

    private static void draft(Player player, FlowDraftPayload payload) {
        IoManagerBlockEntity manager = manager(player, payload.position());
        Session session = manager == null ? null : SESSIONS.get(manager);
        if (session == null) return;
        if (!player.getUUID().equals(session.editor)) {
            answer(player, payload.position(), FlowResultPayload.Kind.NOT_YOUR_TURN, "");
            return;
        }
        // Far past what may run there is nothing to save: the editor warns long before.
        if (payload.draft().nodeCount() > 4 * ModConfig.FLOW_MAX_NODES.get()) return;
        manager.flows().saveDraft(payload.draft(), player.getGameProfile().getName());
        tell(manager, session, FlowStatePayload.Reason.DRAFT, player.getUUID());
    }

    private static void answer(Player player, BlockPos position, FlowResultPayload.Kind kind, String detail) {
        PacketDistributor.sendToPlayer((ServerPlayer) player, new FlowResultPayload(position, kind, detail, List.of()));
    }

    /** Sends the documents to everyone looking, but for one player. */
    private static void tell(IoManagerBlockEntity manager, Session session, FlowStatePayload.Reason reason, UUID except) {
        session.revision = manager.flows().revision();
        for (UUID each : session.viewers.keySet()) {
            ServerPlayer player = ((ServerLevel) manager.getLevel()).getServer().getPlayerList().getPlayer(each);
            if (player != null && !each.equals(except)) send(manager, session, player, reason);
        }
    }

    private static void action(Player player, FlowActionPayload payload) {
        if (!(player instanceof ServerPlayer server)) return;
        IoManagerBlockEntity manager = manager(player, payload.position());
        Session session = manager == null ? null : SESSIONS.get(manager);
        Viewer viewer = session == null ? null : session.viewers.get(player.getUUID());
        if (viewer == null) {
            if (payload.action() != FlowActionPayload.Action.CLOSE) answer(player, payload.position(), FlowResultPayload.Kind.GONE, "");
            return;
        }
        viewer.seenAt = player.level().getGameTime();
        FlowKeeper flows = manager.flows();
        String name = player.getGameProfile().getName();
        switch (payload.action()) {
            case KEEP -> {
                viewer.flow = payload.target();
                if (session.editor == null) {
                    session.editor = player.getUUID();
                    tell(manager, session, FlowStatePayload.Reason.UPDATE, null);
                }
                return;
            }
            case CLOSE -> {
                leave(manager, session, player.getUUID());
                return;
            }
            default -> {
            }
        }
        if (!player.getUUID().equals(session.editor)) {
            answer(player, payload.position(), FlowResultPayload.Kind.NOT_YOUR_TURN, "");
            return;
        }
        switch (payload.action()) {
            case APPLY -> {
                var result = flows.apply(name);
                PacketDistributor.sendToPlayer(server, new FlowResultPayload(payload.position(),
                        result.ok() ? FlowResultPayload.Kind.APPLIED : FlowResultPayload.Kind.REFUSED,
                        Integer.toString(result.turnedOn().size()), result.problems()));
                if (!result.ok()) return;
                session.devices = describe(manager);
                tell(manager, session, FlowStatePayload.Reason.DRAFT, null);
            }
            case DISCARD -> {
                flows.discard(name);
                tell(manager, session, FlowStatePayload.Reason.DRAFT, null);
            }
            case RESTORE -> {
                flows.restore(payload.value(), name);
                tell(manager, session, FlowStatePayload.Reason.DRAFT, null);
            }
            case ENABLE -> {
                if (flows.setEnabled(payload.target(), payload.value() != 0)) tell(manager, session, FlowStatePayload.Reason.UPDATE, null);
            }
            case VARIABLE -> {
                var variable = flows.applied().variable(payload.target());
                if (variable != null) flows.setVariable(variable.id(), variable.parse(payload.text()).value());
            }
            case NAME, LABEL -> rename(server, manager, payload);
            default -> {
            }
        }
    }

    private static void rename(ServerPlayer player, IoManagerBlockEntity manager, FlowActionPayload payload) {
        String[] parts = payload.target().split(" ", 2);
        Device device = DeviceDirectory.of(manager.getLevel(), manager.getBlockPos()).devices().stream()
                .filter(each -> each.id().toString().equals(parts[0])).findFirst().orElse(null);
        if (device == null || !(manager.getLevel().getBlockEntity(device.pos()) instanceof IoPortBlockEntity port)) return;
        if (payload.action() == FlowActionPayload.Action.NAME) {
            port.setName(payload.text());
        } else if (parts.length == 2) {
            var result = port.setLabel(parts[1], payload.text());
            if (!result.ok()) answer(player, payload.position(), FlowResultPayload.Kind.LABEL_TAKEN, result.holder());
        }
    }

    private static void leave(IoManagerBlockEntity manager, Session session, UUID player) {
        session.viewers.remove(player);
        if (player.equals(session.editor)) {
            session.editor = null;
            // The first of those watching gets the turn.
            if (!session.viewers.isEmpty()) {
                session.editor = session.viewers.keySet().iterator().next();
                tell(manager, session, FlowStatePayload.Reason.UPDATE, null);
            }
        }
        if (session.viewers.isEmpty()) SESSIONS.remove(manager);
    }

    /** Keeps the open screens up to date. Costs nothing while nobody is looking. */
    public static void tick(IoManagerBlockEntity manager) {
        Session session = SESSIONS.get(manager);
        if (session == null) return;
        ServerLevel level = (ServerLevel) manager.getLevel();
        long now = level.getGameTime();
        for (Viewer viewer : List.copyOf(session.viewers.values())) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(viewer.player);
            boolean reaches = player != null && PanelSpatial.canReach(player, manager);
            if (reaches && now - viewer.seenAt <= LEASE_TICKS) continue;
            if (player != null) answer(player, manager.getBlockPos(), FlowResultPayload.Kind.GONE, "");
            leave(manager, session, viewer.player);
        }
        if (session.viewers.isEmpty()) return;
        // Changed by something that is not a screen: a computer, or the aircraft was assembled.
        if (session.revision != manager.flows().revision()) tell(manager, session, FlowStatePayload.Reason.UPDATE, null);
        if (now % DEVICE_TICKS == 0) {
            List<DeviceInfo> devices = describe(manager);
            boolean holding = DeviceDirectory.of(level, manager.getBlockPos()).holding();
            if (!devices.equals(session.devices) || holding != session.holding) {
                session.devices = devices;
                session.holding = holding;
                for (UUID each : session.viewers.keySet()) {
                    PacketDistributor.sendToPlayer(level.getServer().getPlayerList().getPlayer(each),
                            new FlowDevicesPayload(manager.getBlockPos(), holding, devices));
                }
            }
        }
        if (now % LIVE_TICKS == 0) {
            Map<String, FlowLivePayload> byFlow = new HashMap<>();
            for (Viewer viewer : session.viewers.values()) {
                FlowLivePayload all = byFlow.computeIfAbsent(viewer.flow, flow -> live(manager, session, flow));
                live(level, viewer, all);
            }
        }
    }

    private static void live(ServerLevel level, Viewer viewer, FlowLivePayload all) {
        boolean fresh = !all.flow().equals(viewer.sentFlow);
        Map<String, FlowLivePayload.Live> changed = new HashMap<>(all.changed());
        if (!fresh) {
            changed.entrySet().removeIf(entry -> entry.getValue().equals(viewer.sent.get(entry.getKey())));
            // What is no longer there is not worth a message of its own: a fresh one says it all.
            fresh = !all.changed().keySet().containsAll(viewer.sent.keySet());
            if (fresh) changed = new HashMap<>(all.changed());
        }
        viewer.sent = all.changed();
        viewer.sentFlow = all.flow();
        if (!fresh && changed.isEmpty() && all.fired().isEmpty() && all.ran().isEmpty() && !all.stopped()) return;
        PacketDistributor.sendToPlayer(level.getServer().getPlayerList().getPlayer(viewer.player), new FlowLivePayload(
                all.position(), all.flow(), fresh, changed, all.fired(), all.ran(), all.stopped()));
    }

    public static String key(DeviceRef ref) {
        return ref.id() + "@" + ref.offset().asLong();
    }

    private static FlowLivePayload live(IoManagerBlockEntity manager, Session session, String id) {
        FlowKeeper flows = manager.flows();
        Map<String, FlowLivePayload.Live> values = new HashMap<>();
        List<String> fired = new ArrayList<>();
        List<Integer> ran = new ArrayList<>();
        var directory = DeviceDirectory.of(manager.getLevel(), manager.getBlockPos());
        // The page that lists the devices reads all of them.
        if (id.equals("#devices")) for (Device each : directory.devices()) device(manager, directory, new FlowDevice(each.ref(), each.type(), ""), values);
        for (FlowDocument document : List.of(flows.applied(), flows.draft())) {
            Flow drawn = document.flow(id) != null ? document.flow(id) : document.subflow(id);
            if (drawn == null) continue;
            for (FlowNode node : drawn.nodes()) device(manager, directory, node.device(), values);
        }
        FlowRuntime runtime = flows.running(id);
        String place = "";
        Flow flow = flows.applied().flow(id);
        // A subflow shows the first place it runs in.
        if (flow == null && flows.applied().subflow(id) != null) {
            for (Flow each : flows.applied().flows()) {
                FlowRuntime running = runtime == null ? flows.running(each.id()) : null;
                if (running == null || running.plan().place(id) == null) continue;
                runtime = running;
                place = running.plan().place(id);
                flow = flows.applied().subflow(id);
            }
        }
        if (runtime != null && flow != null) {
            var graph = new FlowGraph(flow, FlowContext.of(flows.applied(), session.devices));
            runtime.looking(true);
            for (FlowNode node : flow.nodes()) node(runtime, place, graph, node, values, fired, ran);
            runtime.looking(false);
        }
        flows.variables().forEach((name, value) -> values.put("variable:" + name, FlowLivePayload.Live.of(value)));
        return new FlowLivePayload(manager.getBlockPos(), id, false, values, fired, ran, runtime != null && runtime.stoppedWithin(40));
    }

    private static void device(IoManagerBlockEntity manager, DeviceDirectory directory, FlowDevice device,
                               Map<String, FlowLivePayload.Live> values) {
        Device there = device == null ? null : directory.find(device.ref()).device();
        if (there == null || values.containsKey(key(there.ref()) + ">")) return;
        // Marks the device as read, and keeps a device without channels from being read twice.
        values.put(key(there.ref()) + ">", new FlowLivePayload.Live(true, null, null, null, ""));
        directory.sample(manager.getLevel(), there).values().forEach((channel, value) ->
                values.put(key(there.ref()) + ">" + channel, FlowLivePayload.Live.of(value)));
    }

    private static void node(FlowRuntime runtime, String place, FlowGraph graph, FlowNode node, Map<String, FlowLivePayload.Live> values,
                             List<String> fired, List<Integer> ran) {
        int id = node.id();
        String path = place + id;
        if (runtime.ranWithin(path, LIVE_TICKS)) ran.add(id);
        boolean plainDevice = node.type().equals(FlowNodes.DEVICE)
                && graph.pins(node).stream().noneMatch(pin -> pin.kind() == FlowPin.Kind.QUESTION);
        for (FlowPin pin : graph.pins(node)) {
            if (pin.type() == FlowType.FLOW) {
                if (pin.output() && runtime.firedWithin(path, pin.id(), LIVE_TICKS)) fired.add(id + ">" + pin.id());
            } else if (pin.output()) {
                DeviceValue value = plainDevice ? null : runtime.look(path, pin.id());
                if (value != null) values.put(id + ">" + pin.id(), FlowLivePayload.Live.of(value));
            } else if (pin.kind() == FlowPin.Kind.COMMAND || node.type().equals(FlowNodes.PULSE)) {
                CommandResult result = runtime.result(path, pin.id());
                if (result != null) values.put(id + "<" + pin.id(), FlowLivePayload.Live.of(result));
            }
        }
        if (runtime.waiting(path) > 0) {
            values.put("wait:" + id, new FlowLivePayload.Live((double) runtime.waiting(path), null, null, null, ""));
        }
    }

}
