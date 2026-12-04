package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;

/**
 * Owns Create Redstone Link endpoints (both RX for lamps and TX for input modules) on one
 * {@link ModularTableBlockEntity}, keyed by local table cell key ({@code 0..8}).
 */
public final class PanelLinkBridge {
    public record LinkSpec(boolean receiving, SensorOutputConfig.FrequencyPair pair, IntSupplier txPower) {}

    private record LinkKey(Frequency first, Frequency second) {}

    private final ModularTableBlockEntity owner;
    private final BiConsumer<Integer, Integer> onReceive;
    private final Map<Integer, Endpoint> endpoints = new HashMap<>();

    public PanelLinkBridge(ModularTableBlockEntity owner, BiConsumer<Integer, Integer> onReceive) {
        this.owner = owner;
        this.onReceive = onReceive;
    }

    /** Reconciles registered Redstone Link endpoints against {@code desired}. Safe when {@code level} is null/client. */
    public void sync(Level level, Map<Integer, LinkSpec> desired) {
        if (level == null || level.isClientSide) return;
        Map<LinkKey, Endpoint> changedKeys = new HashMap<>();

        // Remove endpoints that are gone, switched RX/TX direction, or changed frequencies.
        var iterator = endpoints.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            int cellKey = entry.getKey();
            Endpoint existing = entry.getValue();
            LinkSpec next = desired.get(cellKey);
            if (next != null && next.pair() != null && next.pair().enabled()
                    && existing.receiving == next.receiving()
                    && existing.pair.sameIdentity(next.pair())) {
                existing.txPower = next.txPower();
                continue;
            }
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, existing.linkable);
            changedKeys.putIfAbsent(existing.key, existing);
            iterator.remove();
        }

        // Add new endpoints.
        for (var entry : desired.entrySet()) {
            int cellKey = entry.getKey();
            LinkSpec spec = entry.getValue();
            if (spec == null || spec.pair() == null || !spec.pair().enabled() || endpoints.containsKey(cellKey)) continue;
            Endpoint created = new Endpoint(cellKey, spec.receiving(), spec.pair(), spec.txPower());
            endpoints.put(cellKey, created);
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, created.linkable);
            changedKeys.put(created.key, created);
        }

        for (Endpoint representative : changedKeys.values()) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, representative.linkable);
        }
    }

    /** Notifies Create's Redstone Link network that a TX endpoint's transmitted power changed. */
    public void notifyPowerChanged(Level level, int cellKey) {
        if (level == null || level.isClientSide) return;
        Endpoint endpoint = endpoints.get(cellKey);
        if (endpoint != null && !endpoint.receiving) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, endpoint.linkable);
        }
    }

    /** Removes every endpoint from Create's network when the table unloads or is removed. */
    public void unregisterAll(Level level) {
        if (level != null && !level.isClientSide) {
            Set<LinkKey> keys = new HashSet<>();
            for (Endpoint endpoint : endpoints.values()) {
                keys.add(endpoint.key);
                Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, endpoint.linkable);
            }
            for (LinkKey key : keys) updateNetworkForKey(level, key);
        }
        endpoints.clear();
    }

    private void updateNetworkForKey(Level level, LinkKey key) {
        Endpoint representative = endpoints.values().stream()
                .filter(endpoint -> endpoint.key.equals(key)).findFirst().orElse(null);
        if (representative != null) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, representative.linkable);
        }
    }

    private final class Endpoint {
        private final int cellKey;
        private final boolean receiving;
        private final SensorOutputConfig.FrequencyPair pair;
        private final LinkKey key;
        private final Object networkKey;
        private final IRedstoneLinkable linkable;
        private IntSupplier txPower;

        private Endpoint(int cellKey, boolean receiving, SensorOutputConfig.FrequencyPair pair, IntSupplier txPower) {
            this.cellKey = cellKey;
            this.receiving = receiving;
            this.pair = new SensorOutputConfig.FrequencyPair(pair.first(), pair.second());
            this.txPower = txPower == null ? () -> 0 : txPower;
            this.key = new LinkKey(Frequency.of(this.pair.first()), Frequency.of(this.pair.second()));
            this.networkKey = createCouple(key.first, key.second);
            this.linkable = (IRedstoneLinkable) Proxy.newProxyInstance(IRedstoneLinkable.class.getClassLoader(),
                    new Class<?>[]{IRedstoneLinkable.class}, this::invoke);
        }

        private Object invoke(Object proxy, Method method, Object[] args) {
            return switch (method.getName()) {
                case "getTransmittedStrength" -> receiving ? 0 : Math.clamp(txPower.getAsInt(), 0, 15);
                case "setReceivedStrength" -> {
                    if (receiving && args != null && args.length == 1 && args[0] instanceof Integer power) {
                        onReceive.accept(cellKey, Math.clamp(power, 0, 15));
                    }
                    yield null;
                }
                case "isListening" -> receiving;
                case "isAlive" -> owner.getLevel() != null && !owner.isRemoved();
                case "getNetworkKey" -> networkKey;
                case "getLocation" -> owner.getBlockPos();
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == (args == null ? null : args[0]);
                case "toString" -> "AeronauticsPanelLink[" + owner.getBlockPos() + "," + cellKey
                        + (receiving ? ",RX" : ",TX") + "]";
                default -> throw new UnsupportedOperationException(method.getName());
            };
        }

        private static Object createCouple(Frequency first, Frequency second) {
            try {
                Class<?> couple = Class.forName("net.createmod.catnip.data.Couple");
                for (Method method : couple.getMethods()) {
                    if (method.getName().equals("create") && Modifier.isStatic(method.getModifiers())
                            && method.getParameterCount() == 2) {
                        return method.invoke(null, first, second);
                    }
                }
                throw new NoSuchMethodException("Couple.create");
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Create Catnip Couple API is unavailable", exception);
            }
        }
    }
}
