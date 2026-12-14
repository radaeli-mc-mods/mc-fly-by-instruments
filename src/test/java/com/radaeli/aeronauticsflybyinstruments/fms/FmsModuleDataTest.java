package com.radaeli.aeronauticsflybyinstruments.fms;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FmsModuleDataTest {
    @Test
    void waypointCrudAndSelectionStayConsistent() {
        var data = new FmsModuleData();
        var waypoint = waypoint("Home", 12, 64, -7);
        assertTrue(data.add(waypoint));
        assertFalse(data.add(waypoint));
        assertTrue(data.select(waypoint.id()));
        assertEquals(waypoint, data.selectedWaypoint().orElseThrow());

        var renamed = new FmsWaypoint(waypoint.id(), "Runway", waypoint.dimension(), 20, 72, 4);
        assertTrue(data.update(renamed));
        assertEquals("Runway", data.selectedWaypoint().orElseThrow().name());
        assertTrue(data.delete(waypoint.id()));
        assertTrue(data.selectedWaypoint().isEmpty());
        assertFalse(data.delete(waypoint.id()));
    }

    @Test
    void nbtRoundTripPreservesModuleIdentityWaypointsAndTarget() {
        UUID moduleId = UUID.randomUUID();
        var waypoint = waypoint("Mountain Base", 1.5, 88, -32.25);
        var original = new FmsModuleData(moduleId, List.of(waypoint), waypoint.id());

        var restored = FmsModuleData.load(original.save());

        assertEquals(moduleId, restored.id());
        assertEquals(List.of(waypoint), restored.waypoints());
        assertEquals(waypoint.id(), restored.selectedWaypointId().orElseThrow());
    }

    @Test
    void bearingReferenceStartsAtNorthAndTravelsWithTheModule() {
        var data = new FmsModuleData();
        assertFalse(data.relativeBearing());
        assertFalse(FmsModuleData.load(new CompoundTag()).relativeBearing(), "Older saves read from north");
        assertFalse(data.setRelativeBearing(false), "Nothing to change");
        assertTrue(data.setRelativeBearing(true));
        assertTrue(data.copy().relativeBearing());
        assertTrue(FmsModuleData.load(data.save()).relativeBearing());
    }

    @Test
    void corruptOrMissingTargetDoesNotSurviveLoad() {
        var waypoint = waypoint("Valid", 0, 64, 0);
        var tag = new CompoundTag();
        tag.putUUID("Id", UUID.randomUUID());
        tag.putUUID("SelectedWaypoint", UUID.randomUUID());
        var list = new net.minecraft.nbt.ListTag();
        list.add(waypoint.save());
        tag.put("Waypoints", list);

        assertTrue(FmsModuleData.load(tag).selectedWaypoint().isEmpty());
        assertTrue(FmsModuleData.load(new CompoundTag()).waypoints().isEmpty());
    }

    @Test
    void validatesNamesCoordinatesAndDimension() {
        UUID id = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,
                () -> new FmsWaypoint(id, "  ", "minecraft:overworld", 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new FmsWaypoint(id, "x".repeat(33), "minecraft:overworld", 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new FmsWaypoint(id, "Bad", "minecraft:overworld", Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new FmsWaypoint(id, "Bad", "", 0, 0, 0));
    }

    @Test
    void waypointCoordinatesAreFlooredToContainingBlocksOnCreateAndLegacyLoad() {
        var created = waypoint("Landing", 3.25, -60.0, -10.671499778056285);
        assertEquals(3.0, created.x(), 0.0);
        assertEquals(-60.0, created.y(), 0.0);
        assertEquals(-11.0, created.z(), 0.0);
        assertEquals(-11.0, created.save().getDouble("Z"), 0.0);

        var legacyTag = created.save();
        legacyTag.putDouble("X", -1.3278908072976996);
        legacyTag.putDouble("Y", -60.4);
        legacyTag.putDouble("Z", -10.671499778056285);
        var moduleTag = new FmsModuleData(UUID.randomUUID(), List.of(created), null).save();
        moduleTag.getList("Waypoints", net.minecraft.nbt.Tag.TAG_COMPOUND).set(0, legacyTag);
        var restored = FmsModuleData.load(moduleTag).waypoints().getFirst();

        assertEquals(-2.0, restored.x(), 0.0);
        assertEquals(-61.0, restored.y(), 0.0);
        assertEquals(-11.0, restored.z(), 0.0);
    }

    @Test
    void selectingWithAnOriginCapturesTheCourseAndItSurvivesSaveAndCopy() {
        var data = new FmsModuleData();
        var waypoint = waypoint("Home", 100, 64, -200);
        data.add(waypoint);
        assertTrue(data.courseOrigin().isEmpty());
        assertTrue(data.select(waypoint.id(), 12.5, -3.25));
        assertEquals(new FmsModuleData.CourseOrigin(12.5, -3.25), data.courseOrigin().orElseThrow());
        assertEquals(data.courseOrigin(), data.copy().courseOrigin());
        var restored = FmsModuleData.load(data.save());
        assertEquals(waypoint.id(), restored.selectedWaypointId().orElseThrow());
        assertEquals(new FmsModuleData.CourseOrigin(12.5, -3.25), restored.courseOrigin().orElseThrow());
    }

    @Test
    void aSaveFromBeforeCoursesHasNoCourseUntilTheNextSelect() {
        var waypoint = waypoint("Home", 100, 64, -200);
        var old = new FmsModuleData(UUID.randomUUID(), List.of(waypoint), waypoint.id()).save();
        assertFalse(old.contains("CourseOriginX"), "No origin is written without one");
        var loaded = FmsModuleData.load(old);
        assertEquals(waypoint.id(), loaded.selectedWaypointId().orElseThrow(), "The waypoint stays selected");
        assertTrue(loaded.courseOrigin().isEmpty(), "but without a course");
        assertTrue(loaded.select(waypoint.id(), 1, 2));
        assertTrue(loaded.courseOrigin().isPresent());
    }

    @Test
    void aMissingCourseIsCapturedOnceAndAnExistingOneIsKept() {
        var waypoint = waypoint("Home", 100, 64, -200);
        var loaded = FmsModuleData.load(new FmsModuleData(UUID.randomUUID(), List.of(waypoint), waypoint.id()).save());
        assertFalse(loaded.captureMissingCourse(Double.NaN, 4), "No position, no course");
        assertTrue(loaded.courseOrigin().isEmpty());
        assertTrue(loaded.captureMissingCourse(7, -9), "A save from before courses gets one from here");
        assertEquals(new FmsModuleData.CourseOrigin(7, -9), loaded.courseOrigin().orElseThrow());
        assertFalse(loaded.captureMissingCourse(50, 50), "The captured course is kept");
        assertEquals(new FmsModuleData.CourseOrigin(7, -9), loaded.courseOrigin().orElseThrow());

        var none = new FmsModuleData();
        none.add(waypoint);
        assertFalse(none.captureMissingCourse(1, 2), "Nothing selected, nothing to capture");
        assertTrue(none.courseOrigin().isEmpty());
    }

    @Test
    void thePlainSelectClearsTheCourseAndAClearedOrDeletedTargetDropsIt() {
        var data = new FmsModuleData();
        var waypoint = waypoint("Home", 0, 64, 0);
        data.add(waypoint);
        data.select(waypoint.id(), 5, 5);
        assertTrue(data.select(waypoint.id()), "Selected again without a position");
        assertTrue(data.courseOrigin().isEmpty());
        data.select(waypoint.id(), 5, 5);
        assertTrue(data.select(null, 5, 5));
        assertTrue(data.courseOrigin().isEmpty(), "No waypoint, no course");
        data.select(waypoint.id(), 5, 5);
        data.delete(waypoint.id());
        assertTrue(data.courseOrigin().isEmpty());
        assertFalse(FmsModuleData.load(data.save()).save().contains("CourseOriginX"));
    }

    @Test
    void aNonFiniteOriginSelectsWithoutACourseAndACorruptOneIsIgnoredOnLoad() {
        var data = new FmsModuleData();
        var waypoint = waypoint("Home", 0, 64, 0);
        data.add(waypoint);
        assertTrue(data.select(waypoint.id(), Double.NaN, 4));
        assertTrue(data.courseOrigin().isEmpty());
        data.select(waypoint.id(), 1, 2);
        var tag = data.save();
        tag.putDouble("CourseOriginX", Double.POSITIVE_INFINITY);
        assertTrue(FmsModuleData.load(tag).courseOrigin().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new FmsModuleData.CourseOrigin(Double.NaN, 0));
    }

    private static FmsWaypoint waypoint(String name, double x, double y, double z) {
        return new FmsWaypoint(UUID.randomUUID(), name, "minecraft:overworld", x, y, z);
    }
}
