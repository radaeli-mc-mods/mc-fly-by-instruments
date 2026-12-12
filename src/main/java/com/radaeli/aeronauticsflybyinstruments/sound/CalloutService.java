package com.radaeli.aeronauticsflybyinstruments.sound;

import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkDevice;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkSnapshot;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.network.CalloutNetwork;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Avionics Computer's voice: feeds its evaluations to a {@link CalloutEngine}, elects the Aural Warning Module
 * that speaks ({@link CalloutSpeakers}) and sends what the engine says to the players around that module.
 *
 * <p>Only one computer speaks per network: when several share a cable, the one at the lowest block position
 * ({@code BlockPos.asLong}) does and the others stay quiet. Without any module there is nothing to say and the engine
 * starts over, so a module installed later does not read out stale alerts.</p>
 */
public final class CalloutService {
    /** The module that speaks, with what it was set to when elected. */
    public record Speaker(BlockPos table, int column, int row, int volume, int range) {}

    private final CalloutEngine engine = new CalloutEngine();
    private CalloutEngine.Sample pendingSample;
    private Speaker speaker;
    private CalloutEngine.Conditions conditions = CalloutEngine.Conditions.DEFAULT;
    /** The module the callout playing now comes from, so a stop reaches it even if another module took over. */
    private Speaker voice;
    private int utterance;

    /** The computer's newest evaluation; taken at the next tick, which also elects the speaker again. */
    public void offer(CalloutEngine.Sample sample) {
        pendingSample = sample;
    }

    /** A script's announcement, queued last. False without a speaking module or with a full queue. */
    public boolean requestCustom(Callout callout, long now) {
        return speaker != null && engine.requestCustom(callout, now);
    }

    /** Whether the module at this origin cell of this table is the one that speaks. */
    public boolean speaks(BlockPos table, int column, int row) {
        return speaker != null && speaker.table().equals(table) && speaker.column() == column && speaker.row() == row;
    }

    public java.util.Optional<Speaker> speaker() { return java.util.Optional.ofNullable(speaker); }

    public java.util.Optional<Callout> playing() { return engine.playing(); }

    /** Runs every server tick of the computer; {@code played} hears of each callout that starts (for Lua). */
    public void tick(ServerLevel level, BlockEntity computer, Consumer<Callout> played) {
        long now = level.getGameTime();
        CalloutEngine.Sample sample = pendingSample;
        pendingSample = null;
        if (sample != null) elect(level, computer);
        if (speaker == null) {
            if (voice != null) cut(level);
            engine.reset();
            return;
        }
        for (CalloutEngine.Action action : engine.tick(now, sample, conditions)) {
            switch (action) {
                case CalloutEngine.Stop ignored -> cut(level);
                case CalloutEngine.Play play -> {
                    voice = speaker;
                    utterance++;
                    CalloutNetwork.play(level, voice.table(), voice.column(), voice.row(), play.callout(),
                            voice.volume(), voice.range(), utterance);
                    played.accept(play.callout());
                }
            }
        }
        if (engine.playing().isEmpty()) voice = null;
    }

    private void cut(ServerLevel level) {
        if (voice != null) CalloutNetwork.stop(level, voice.table(), voice.column(), voice.row(), voice.range(), utterance);
        voice = null;
    }

    private void elect(ServerLevel level, BlockEntity computer) {
        BlockPos origin = computer.getBlockPos();
        NetworkSnapshot network = AvionicsNetworkManager.snapshot(level, origin);
        speaker = null;
        if (network.status() != NetworkStatus.CONNECTED) return;
        List<CalloutSpeakers.Candidate<Candidate>> candidates = new ArrayList<>();
        Vec3 computerPosition = PanelSpatial.blockWorldPosition(computer);
        for (NetworkDevice device : AvionicsNetworkManager.withJoinedTables(level, origin, network.devices())) {
            BlockPos position = origin.offset(device.x(), device.y(), device.z());
            if ("avionics_computer".equals(device.type()) && !position.equals(origin)
                    && position.asLong() < origin.asLong()) return;
            if (!"modular_table".equals(device.type()) || !level.hasChunkAt(position)
                    || !(level.getBlockEntity(position) instanceof ModularTableBlockEntity table)) continue;
            for (var aural : table.auralWarnings()) {
                var module = aural.module();
                double distance = PanelSpatial.moduleWorldPosition(table, module).distanceToSqr(computerPosition);
                candidates.add(new CalloutSpeakers.Candidate<>(new Candidate(table, aural), distance,
                        position.asLong(), module.row(), module.column(), aural.data().volume()));
            }
        }
        CalloutSpeakers.elect(candidates).ifPresent(elected -> {
            var table = elected.handle().table();
            var module = elected.handle().aural().module();
            var data = elected.handle().aural().data();
            speaker = new Speaker(table.getBlockPos(), module.column(), module.row(), data.volume(), data.range());
            conditions = new CalloutEngine.Conditions(data.settings(table.effectiveMinimums(data)), table.muted(),
                    silenceMutesPullUp());
        });
    }

    private record Candidate(ModularTableBlockEntity table, ModularTableBlockEntity.AuralWarningAt aural) {}

    private static boolean silenceMutesPullUp() {
        try {
            return ModConfig.CALLOUT_SILENCE_MUTES_PULL_UP.get();
        } catch (IllegalStateException unloaded) {
            return ModConfig.CALLOUT_SILENCE_MUTES_PULL_UP.getDefault();
        }
    }
}
