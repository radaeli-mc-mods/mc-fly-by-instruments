package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsLocation;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsMountedPose;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.UnaryOperator;

/**
 * Navigation of the FMS on a Modular Table or its joined panel: {@code DST: Airfield} and
 * {@code 312 m · 045°}. The bearing follows the module's own reference, north or the airship's nose.
 */
public final class FmsDisplaySource extends LineBlockDisplaySource {
    static final String CONTENT = "Content";
    private static final String BEARING_KEY = "gui." + AeronauticsFlyByInstruments.MOD_ID + ".fms.bearing.";

    enum Content {
        FULL, DISTANCE, BEARING;

        static Content of(int index) {
            return index >= 0 && index < values().length ? values()[index] : FULL;
        }
    }

    /**
     * The selected destination as seen from the module. Distance and bearing are empty when they
     * cannot be measured, for instance for a waypoint in another dimension.
     *
     * @param degrees clockwise from north, or the turn from the nose (-179..180) when {@code relative}
     */
    record Navigation(String destination, OptionalDouble distance, OptionalDouble degrees, boolean relative) {}

    /** What the table can report: no FMS at all, an FMS without destination, or a destination. */
    record Fms(boolean installed, Optional<Navigation> navigation) {
        static Fms missing() { return new Fms(false, Optional.empty()); }
        static Fms idle() { return new Fms(true, Optional.empty()); }
        static Fms to(Navigation navigation) { return new Fms(true, Optional.of(navigation)); }
    }

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof ModularTableBlockEntity table)) return EMPTY;
        return format(read(table), Content.of(context.sourceConfig().getInt(CONTENT)), compact(context),
                stats.maxRows());
    }

    /**
     * The FMS the link reports: one with a destination before one without, and one mounted on the
     * linked table before one elsewhere on its panel.
     */
    static Optional<TablePanel.Placed> choose(ModularTableBlockEntity table) {
        List<TablePanel.Placed> modules = TablePanel.of(table).modules().stream()
                .filter(placed -> placed.module().type().equals("fms"))
                .sorted(Comparator.comparing((TablePanel.Placed placed) -> placed.owner() != table)
                        .thenComparingInt(TablePanel.Placed::row).thenComparingInt(TablePanel.Placed::column))
                .toList();
        return modules.stream()
                .filter(placed -> placed.owner().fmsTarget(placed.module().column(), placed.module().row()) != null)
                .findFirst()
                .or(() -> modules.stream().findFirst());
    }

    static Fms read(ModularTableBlockEntity table) {
        var chosen = choose(table).orElse(null);
        if (chosen == null) return Fms.missing();
        var owner = chosen.owner();
        var module = chosen.module();
        var data = owner.fmsAt(module.column(), module.row()).orElseThrow().data();
        FmsWaypoint waypoint = data.selectedWaypoint().orElse(null);
        if (waypoint == null) return Fms.idle();
        var signals = owner.fmsSignals(module.column(), module.row());
        var distance = signals.distanceToWaypoint().status() == ReadingStatus.VALID
                ? OptionalDouble.of(signals.distanceToWaypoint().value().orElseThrow()) : OptionalDouble.empty();
        OptionalDouble degrees = OptionalDouble.empty();
        if (distance.isPresent()) {
            var subLevel = FmsLocation.subLevel(owner);
            UnaryOperator<Vec3> position = UnaryOperator.identity(), normal = UnaryOperator.identity();
            if (subLevel != null) {
                position = point -> subLevel.logicalPose().transformPosition(point);
                normal = direction -> subLevel.logicalPose().transformNormal(direction);
            }
            var pose = FmsMountedPose.of(owner, module, position, normal);
            double bearing = FmsMountedPose.bearing(pose.position().x, pose.position().z, waypoint.x(), waypoint.z());
            degrees = OptionalDouble.of(data.relativeBearing()
                    ? FmsMountedPose.relativeDegrees(bearing, pose.heading())
                    : Math.floorMod(Math.round(Math.toDegrees(bearing)), 360L));
        }
        return Fms.to(new Navigation(waypoint.name(), distance, degrees, data.relativeBearing()));
    }

    static List<MutableComponent> format(Fms fms, Content content, boolean compact, int maxRows) {
        int rows = content == Content.FULL && maxRows > 1 ? 2 : 1;
        Navigation navigation = fms.navigation().orElse(null);
        if (navigation == null) {
            MutableComponent idle = compact ? DisplayText.none()
                    : DisplayText.tr(fms.installed() ? "fms.no_destination" : "fms.no_fms");
            return block(rows, List.of(idle));
        }
        MutableComponent distance = distance(navigation.distance(), compact);
        MutableComponent bearing = bearing(navigation, compact);
        if (content == Content.DISTANCE) return List.of(distance);
        if (content == Content.BEARING) return List.of(bearing);
        if (compact) return block(rows, List.of(joined(distance, bearing)));
        MutableComponent destination = DisplayText.tr("fms.destination", navigation.destination());
        MutableComponent course = DisplayText.literal("").append(distance).append(" · ").append(bearing);
        return rows > 1 ? block(rows, List.of(destination, course)) : List.of(joined(destination, course));
    }

    private static MutableComponent distance(OptionalDouble distance, boolean compact) {
        if (distance.isEmpty() || !Double.isFinite(distance.getAsDouble())) return DisplayText.none();
        double blocks = distance.getAsDouble();
        if (compact) return DisplayText.literal(Long.toString(Math.round(blocks)));
        return DisplayText.literal(blocks < 1000 ? String.format(Locale.ROOT, "%.0f m", blocks)
                : String.format(Locale.ROOT, "%.1f km", blocks / 1000));
    }

    /** Written like the FMS screen: degrees from north, or how far to turn left or right. */
    private static MutableComponent bearing(Navigation navigation, boolean compact) {
        if (navigation.degrees().isEmpty()) return DisplayText.none();
        long degrees = Math.round(navigation.degrees().getAsDouble());
        String digits = String.format(Locale.ROOT, "%03d", Math.abs(degrees));
        if (!navigation.relative() || degrees == 0 || Math.abs(degrees) == 180) {
            return DisplayText.literal(compact ? digits : digits + "°");
        }
        if (compact) return DisplayText.literal((degrees > 0 ? "+" : "-") + digits);
        return Component.translatable(BEARING_KEY + (degrees > 0 ? "right" : "left"), digits);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
                                         boolean isFirstLine) {
        if (isFirstLine) DisplayConfigWidgets.selection(builder, CONTENT, "fms", "full", "distance", "bearing");
        else DisplayConfigWidgets.format(builder);
    }
}
