package com.radaeli.aeronauticsflybyinstruments.fms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Module identity, waypoint database, selected destination, bearing reference and the course captured when the
 * destination was selected ("direct-to": the line from where the aircraft was to the waypoint, which the
 * Navigation Display's CDI measures its deviation from).
 */
public final class FmsModuleData {
    private UUID id;
    private final List<FmsWaypoint> waypoints;
    private UUID selectedWaypoint;
    private boolean relativeBearing;
    /** World X/Z the aircraft was at when {@link #selectedWaypoint} was selected; null without a captured course. */
    private CourseOrigin courseOrigin;

    /** Horizontal world position a course starts from. */
    public record CourseOrigin(double x, double z) {
        public CourseOrigin {
            if (!Double.isFinite(x) || !Double.isFinite(z)) throw new IllegalArgumentException("Course origin must be finite");
        }
    }

    public FmsModuleData() {
        this(UUID.randomUUID(), List.of(), null);
    }

    public FmsModuleData(UUID id, List<FmsWaypoint> waypoints, UUID selectedWaypoint) {
        this.id = id == null ? UUID.randomUUID() : id;
        this.waypoints = new ArrayList<>(waypoints);
        this.selectedWaypoint = selectedWaypoint;
        if (selectedWaypoint != null && find(selectedWaypoint).isEmpty()) this.selectedWaypoint = null;
    }

    /**
     * Where the course to the selected waypoint starts, when it was captured at selection. Empty for a save from
     * before courses existed, or when the origin could not be read, until the next select or until a Navigation
     * Display following this FMS captures one ({@link #captureMissingCourse}).
     */
    public Optional<CourseOrigin> courseOrigin() {
        return selectedWaypoint == null ? Optional.empty() : Optional.ofNullable(courseOrigin);
    }

    public UUID id() { return id; }
    /** True when the screen reads bearings from the airship's heading instead of from north. */
    public boolean relativeBearing() { return relativeBearing; }
    public List<FmsWaypoint> waypoints() { return List.copyOf(waypoints); }
    public Optional<UUID> selectedWaypointId() { return Optional.ofNullable(selectedWaypoint); }
    public Optional<FmsWaypoint> selectedWaypoint() {
        return selectedWaypoint == null ? Optional.empty() : find(selectedWaypoint);
    }

    public Optional<FmsWaypoint> find(UUID waypointId) {
        if (waypointId == null) return Optional.empty();
        return waypoints.stream().filter(waypoint -> waypoint.id().equals(waypointId)).findFirst();
    }

    public FmsModuleData copy() {
        var copy = new FmsModuleData(id, waypoints, selectedWaypoint);
        copy.relativeBearing = relativeBearing;
        copy.courseOrigin = courseOrigin;
        return copy;
    }

    /** Returns false when the reference already was the requested one. */
    public boolean setRelativeBearing(boolean relative) {
        if (relativeBearing == relative) return false;
        relativeBearing = relative;
        return true;
    }

    public boolean add(FmsWaypoint waypoint) {
        if (waypoint == null || find(waypoint.id()).isPresent()) return false;
        waypoints.add(waypoint);
        return true;
    }

    public boolean update(FmsWaypoint waypoint) {
        if (waypoint == null) return false;
        for (int i = 0; i < waypoints.size(); i++) {
            if (waypoints.get(i).id().equals(waypoint.id())) {
                waypoints.set(i, waypoint);
                return true;
            }
        }
        return false;
    }

    public boolean delete(UUID waypointId) {
        boolean removed = waypoints.removeIf(waypoint -> waypoint.id().equals(waypointId));
        if (removed && waypointId.equals(selectedWaypoint)) {
            selectedWaypoint = null;
            courseOrigin = null;
        }
        return removed;
    }

    /** Selects a waypoint (or none) without a course: the origin is unknown, so the CDI stays hidden. */
    public boolean select(UUID waypointId) {
        if (waypointId != null && find(waypointId).isEmpty()) return false;
        selectedWaypoint = waypointId;
        courseOrigin = null;
        return true;
    }

    /**
     * Selects a waypoint and captures the course from the aircraft's world position now ({@code originX},
     * {@code originZ}) to it. A non-finite position selects without a course.
     */
    public boolean select(UUID waypointId, double originX, double originZ) {
        if (!select(waypointId)) return false;
        if (waypointId != null && Double.isFinite(originX) && Double.isFinite(originZ)) {
            courseOrigin = new CourseOrigin(originX, originZ);
        }
        return true;
    }

    /**
     * Captures the course from {@code originX}, {@code originZ} when a waypoint is selected without one (a save from
     * before courses, or a select whose origin could not be read), as if it had just been selected there. Keeps a
     * course that exists. True when it captured one.
     */
    public boolean captureMissingCourse(double originX, double originZ) {
        if (selectedWaypoint == null || courseOrigin != null || find(selectedWaypoint).isEmpty()) return false;
        if (!Double.isFinite(originX) || !Double.isFinite(originZ)) return false;
        courseOrigin = new CourseOrigin(originX, originZ);
        return true;
    }

    public void replaceIdentity(UUID replacement) {
        if (replacement == null) throw new IllegalArgumentException("Module identity is required");
        id = replacement;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", id);
        if (selectedWaypoint != null) tag.putUUID("SelectedWaypoint", selectedWaypoint);
        ListTag list = new ListTag();
        waypoints.forEach(waypoint -> list.add(waypoint.save()));
        tag.put("Waypoints", list);
        if (relativeBearing) tag.putBoolean("RelativeBearing", true);
        if (selectedWaypoint != null && courseOrigin != null) {
            tag.putDouble("CourseOriginX", courseOrigin.x());
            tag.putDouble("CourseOriginZ", courseOrigin.z());
        }
        return tag;
    }

    public static FmsModuleData load(CompoundTag tag) {
        UUID id = tag.hasUUID("Id") ? tag.getUUID("Id") : UUID.randomUUID();
        List<FmsWaypoint> waypoints = new ArrayList<>();
        ListTag list = tag.getList("Waypoints", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            FmsWaypoint waypoint = FmsWaypoint.load(list.getCompound(i));
            if (waypoint != null) waypoints.add(waypoint);
        }
        UUID selected = tag.hasUUID("SelectedWaypoint") ? tag.getUUID("SelectedWaypoint") : null;
        var data = new FmsModuleData(id, waypoints, selected);
        data.relativeBearing = tag.getBoolean("RelativeBearing");
        // A save from before courses existed has no origin: no course until the next select.
        if (data.selectedWaypoint != null && tag.contains("CourseOriginX", Tag.TAG_DOUBLE)
                && tag.contains("CourseOriginZ", Tag.TAG_DOUBLE)) {
            double x = tag.getDouble("CourseOriginX"), z = tag.getDouble("CourseOriginZ");
            if (Double.isFinite(x) && Double.isFinite(z)) data.courseOrigin = new CourseOrigin(x, z);
        }
        return data;
    }
}
