package com.radaeli.aeronauticsflybyinstruments.systems;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SystemProbeLogicTest {
    private static SystemProbeReading fluid(long amount, long capacity) {
        return new SystemProbeReading(SystemProbeReading.Status.OK, SystemProbeReading.Kind.FLUID, amount, capacity, 0);
    }

    @Test
    void labelsDefaultToFuelAndBatteryUntilThePlayerNamesThem() {
        var config = SystemProbeConfig.DEFAULT;
        assertEquals("Fuel", config.effectiveLabel(SystemProbeReading.Kind.FLUID));
        assertEquals("Battery", config.effectiveLabel(SystemProbeReading.Kind.ENERGY));
        assertEquals("Fuel", config.effectiveLabel(SystemProbeReading.Kind.NONE));
        var named = config.withLabel("  Left   tank ");
        assertEquals("Left tank", named.label());
        assertEquals("Left tank", named.effectiveLabel(SystemProbeReading.Kind.ENERGY));
        assertEquals("", config.withLabel("   ").label(), "blank goes back to the default");
    }

    @Test
    void labelsAreCleanedOfChannelSeparatorsAndCapped() {
        assertEquals("ab", SystemProbeConfig.sanitizeLabel("a;b"));
        assertEquals("ab", SystemProbeConfig.sanitizeLabel("a§b"));
        assertEquals("ab", SystemProbeConfig.sanitizeLabel("a\nb"));
        String longName = "x".repeat(40);
        assertEquals(SystemProbeConfig.MAX_LABEL_LENGTH, SystemProbeConfig.sanitizeLabel(longName).length());
        assertEquals("", SystemProbeConfig.sanitizeLabel(null));
    }

    @Test
    void lowAlertsAtOrBelowTheThresholds() {
        var config = SystemProbeConfig.DEFAULT;
        assertEquals(0, config.severity(0.5));
        assertEquals(0, config.severity(0.21));
        assertEquals(2, config.severity(0.20));
        assertEquals(2, config.severity(0.06));
        assertEquals(3, config.severity(0.05));
        assertEquals(3, config.severity(0.0));
        assertEquals(0, config.severity(Double.NaN), "no reading never alerts");
    }

    @Test
    void invertingMirrorsTheThresholdsAndAlertsAsTheLevelRises() {
        var high = SystemProbeConfig.DEFAULT.withInverted(true);
        assertEquals(80, high.cautionPercent());
        assertEquals(95, high.warningPercent());
        assertTrue(high.valid());
        assertEquals(0, high.severity(0.5));
        assertEquals(2, high.severity(0.80));
        assertEquals(3, high.severity(0.95));
        assertEquals(SystemProbeConfig.DEFAULT, high.withInverted(false));
    }

    @Test
    void thresholdsInTheWrongOrderAreInvalid() {
        assertFalse(SystemProbeConfig.DEFAULT.withThresholds(5, 20).valid());
        assertFalse(SystemProbeConfig.DEFAULT.withThresholds(20, 20).valid());
        assertFalse(SystemProbeConfig.DEFAULT.withThresholds(120, 5).valid());
        assertTrue(SystemProbeConfig.DEFAULT.withThresholds(30, 10).valid());
        assertFalse(SystemProbeConfig.DEFAULT.withInverted(true).withThresholds(95, 80).valid());
    }

    @Test
    void configurationSurvivesSaveAndLoadAndBadSavesFallBack() {
        var config = SystemProbeConfig.DEFAULT.withLabel("Aux battery").withMode(SystemProbeConfig.Mode.ENERGY)
                .withThresholds(40, 10);
        assertEquals(config, SystemProbeConfig.load(config.save()));
        CompoundTag broken = config.save();
        broken.putInt("Caution", 2);
        broken.putInt("Warning", 50);
        var loaded = SystemProbeConfig.load(broken);
        assertTrue(loaded.valid());
        assertEquals("Aux battery", loaded.label());
        assertEquals(SystemProbeConfig.DEFAULT, SystemProbeConfig.load(new CompoundTag()));
    }

    @Test
    void tanksAddUpAndOverfilledTanksCountAsFull() {
        var totals = SystemProbeReading.Totals.of(new long[]{500, 2000, -5}, new long[]{1000, 1000, 1000});
        assertEquals(1500, totals.amount());
        assertEquals(3000, totals.capacity());
        var huge = SystemProbeReading.Totals.of(new long[]{Long.MAX_VALUE, Long.MAX_VALUE},
                new long[]{Long.MAX_VALUE, Long.MAX_VALUE});
        assertEquals(Long.MAX_VALUE, huge.capacity(), "saturates instead of overflowing");
    }

    @Test
    void autoReadsFluidFirstThenEnergy() {
        var fluid = new SystemProbeReading.Totals(250, 1000);
        var energy = new SystemProbeReading.Totals(9000, 10000);
        var none = new SystemProbeReading.Totals(0, 0);
        assertEquals(SystemProbeReading.Kind.FLUID,
                SystemProbeReading.resolve(SystemProbeConfig.Mode.AUTO, fluid, energy, 1).kind());
        assertEquals(SystemProbeReading.Kind.ENERGY,
                SystemProbeReading.resolve(SystemProbeConfig.Mode.AUTO, none, energy, 1).kind());
        assertEquals(SystemProbeReading.Kind.ENERGY,
                SystemProbeReading.resolve(SystemProbeConfig.Mode.ENERGY, fluid, energy, 1).kind());
        var nothing = SystemProbeReading.resolve(SystemProbeConfig.Mode.FLUID, none, energy, 1);
        assertEquals(SystemProbeReading.Status.NO_TARGET, nothing.status());
        assertTrue(Double.isNaN(nothing.ratio()));
        assertEquals(0.25, SystemProbeReading.resolve(SystemProbeConfig.Mode.AUTO, fluid, energy, 1).ratio(), 1e-9);
    }

    @Test
    void redstoneFollowsTheLevelLikeAComparator() {
        assertEquals(0, SystemProbeBlockEntity.power(SystemProbeReading.noTarget(0)));
        assertEquals(0, SystemProbeBlockEntity.power(fluid(0, 1000)));
        assertEquals(1, SystemProbeBlockEntity.power(fluid(1, 1000)));
        assertEquals(8, SystemProbeBlockEntity.power(fluid(500, 1000)));
        assertEquals(15, SystemProbeBlockEntity.power(fluid(1000, 1000)));
    }

    @Test
    void onlyVisibleChangesAreReported() {
        assertFalse(SystemProbeBlockEntity.changed(fluid(500, 1000), fluid(502, 1000)));
        assertTrue(SystemProbeBlockEntity.changed(fluid(500, 1000), fluid(520, 1000)));
        assertTrue(SystemProbeBlockEntity.changed(fluid(500, 1000), SystemProbeReading.noTarget(0)));
        assertTrue(SystemProbeBlockEntity.changed(fluid(500, 1000), fluid(500, 2000)));
    }

    @Test
    void probeSourcesCarryTheEffectiveLabelAndTheProbeSeverity() {
        var config = SystemProbeConfig.DEFAULT;
        var source = SystemSource.probe(1, 2, 3, fluid(100, 1000), config);
        assertEquals("Fuel", source.label());
        assertEquals(SystemSource.FLUID, source.kind());
        assertEquals(2, source.severity());
        assertEquals(SystemAlertChannel.LOW_FLUID, source.channel());
        var missing = SystemSource.probe(1, 2, 3, SystemProbeReading.noTarget(0), config.withLabel("Aux"));
        assertFalse(missing.ok());
        assertEquals("Aux", missing.label());
        assertEquals(SystemSource.NO_TARGET, missing.status());
    }

    @Test
    void itemsFillIsTheShareOfSlotsTheWantedStacksTake() {
        // 4 slots: a full 64-stack, half of a 16-stack item, one empty slot, one skipped by the filter (count 0).
        var totals = SystemProbeReading.Totals.ofItems(4, new long[] {64, 8, 0, 0}, new int[] {64, 16, 1, 1});
        assertEquals(150, totals.amount());
        assertEquals(400, totals.capacity());
        var reading = SystemProbeReading.resolve(SystemProbeConfig.Mode.ITEMS, null, null, totals, 5);
        assertEquals(SystemProbeReading.Kind.ITEMS, reading.kind());
        assertEquals(0.375, reading.ratio(), 1e-9);
        assertEquals(1.5, reading.displayAmount(), 1e-9);
        assertEquals(4.0, reading.displayCapacity(), 1e-9);
    }

    @Test
    void autoModeNeverReadsItemsAndAnInventoryWithoutSlotsIsNoTarget() {
        var totals = SystemProbeReading.Totals.ofItems(4, new long[] {64, 0, 0, 0}, new int[] {64, 1, 1, 1});
        assertFalse(SystemProbeReading.resolve(SystemProbeConfig.Mode.AUTO, null, null, totals, 0).ok());
        var none = SystemProbeReading.Totals.ofItems(0, new long[0], new int[0]);
        assertFalse(SystemProbeReading.resolve(SystemProbeConfig.Mode.ITEMS, null, null, none, 0).ok());
    }

    @Test
    void theFilterKeepsNineDistinctItemsAndSurvivesSaving() {
        var ids = new java.util.ArrayList<net.minecraft.resources.ResourceLocation>();
        for (int index = 0; index < 12; index++) ids.add(net.minecraft.resources.ResourceLocation.parse("minecraft:item_" + (index % 10)));
        var config = SystemProbeConfig.DEFAULT.withMode(SystemProbeConfig.Mode.ITEMS).withFilter(ids);
        assertEquals(9, config.filter().size());
        assertEquals(config, SystemProbeConfig.load(config.save()));
        assertEquals("Cargo", config.effectiveLabel(SystemProbeReading.Kind.NONE));
        assertEquals(config.filter(), config.withLabel("Hold").filter(), "other edits keep the filter");
        assertTrue(SystemProbeConfig.load(SystemProbeConfig.DEFAULT.save()).filter().isEmpty());
    }

    @Test
    void itemProbesFeedTheGaugesInSlotsAndAlertInTheirOwnGroup() {
        var reading = SystemProbeReading.resolve(SystemProbeConfig.Mode.ITEMS, null, null,
                SystemProbeReading.Totals.ofItems(2, new long[] {32, 0}, new int[] {64, 1}), 0);
        var source = SystemSource.probe(0, 0, 0, reading, SystemProbeConfig.DEFAULT.withMode(SystemProbeConfig.Mode.ITEMS));
        assertEquals(SystemSource.ITEMS, source.kind());
        assertEquals("slots", source.unit());
        assertEquals(0.5, source.value(), 1e-9);
        assertEquals(SystemAlertChannel.LOW_ITEMS, source.channel());
    }
}
