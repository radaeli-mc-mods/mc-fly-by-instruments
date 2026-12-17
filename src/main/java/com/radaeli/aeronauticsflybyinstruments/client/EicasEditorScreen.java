package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.EicasScreenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.List;

/** Opens the EICAS editor ({@link EicasEditorView}) from the server's screen payload and routes Apply to the server. */
public final class EicasEditorScreen {
    private EicasEditorScreen() {}

    /** Opens the editor of the screen the payload describes. */
    public static void open(EicasScreenPayload payload) {
        var minecraft = Minecraft.getInstance();
        var sources = payload.sources().stream().map(source -> option(payload.position(), source)).toList();
        var session = new EicasEditorView.Session(payload.position(), payload.column(), payload.row(), payload.token(),
                payload.cellsW(), payload.cellsH(), payload.slotsW(), payload.slotsH(), payload.layout(), sources,
                payload.limits());
        var view = new EicasEditorView(session, (s, layout) ->
                EicasClient.sendEdit(s.table(), s.column(), s.row(), s.token(), layout));
        Runnable[] unsubscribe = new Runnable[1];
        unsubscribe[0] = EicasClient.onEditResult(result -> minecraft.execute(() -> {
            if (minecraft.screen != view) { unsubscribe[0].run(); return; }
            if (view.isFor(result.position(), result.column(), result.row())) {
                view.applied(result.accepted() ? result.layout() : null, result.reason());
            }
        }));
        view.onClosed(unsubscribe[0]);
        minecraft.setScreen(view);
    }

    private static EicasEditorView.SourceOption option(BlockPos table, EicasScreenPayload.Source source) {
        List<BlockPos> blocks = source.positioned()
                ? List.of(table.offset(source.x(), source.y(), source.z())) : List.of();
        String where = source.positioned() ? source.x() + " " + source.y() + " " + source.z() : "";
        if (!source.status().isEmpty() && !source.status().equals("ok")) where = source.status().replace('_', ' ');
        return new EicasEditorView.SourceOption(source.key(), source.label(), source.kind(), where, blocks);
    }
}
