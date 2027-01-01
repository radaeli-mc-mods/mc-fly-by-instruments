package com.radaeli.aeronauticsflybyinstruments.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ModConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue MAX_AVIONICS_NETWORK_BLOCKS = BUILDER
            .comment("Maximum cable and endpoint blocks visited while discovering one avionics network.")
            .defineInRange("maxAvionicsNetworkBlocks", 4096, 1, 1_000_000);
    public static final ModConfigSpec.IntValue SENSOR_SCAN_INTERVAL_TICKS = BUILDER
            .comment("Ticks between server-side acquisition sensor scans.")
            .defineInRange("sensorScanIntervalTicks", 5, 1, 1200);
    public static final ModConfigSpec.IntValue RADAR_ALTIMETER_MAX_RANGE = BUILDER
            .comment("Maximum Radar Altimeter range in blocks.")
            .defineInRange("radarAltimeterMaxRange", 128, 1, 4096);
    public static final ModConfigSpec.IntValue TERRAIN_SCANNER_MAX_RANGE = BUILDER
            .comment("Maximum Terrain Scanner range in blocks.")
            .defineInRange("terrainScannerMaxRange", 128, 1, 4096);
    public static final ModConfigSpec.IntValue TERRAIN_SCANNER_MEMORY_TICKS = BUILDER
            .comment("How long a Terrain Scanner remembers a contact its rotating rays saw, in ticks; 0 keeps only the",
                    "latest scan.")
            .defineInRange("terrainScannerMemoryTicks", 20, 0, 100);
    public static final ModConfigSpec.IntValue TERRAIN_LOOKAHEAD_MAX_DISTANCE = BUILDER
            .comment("Farthest the Avionics Computer looks along the flight path in the terrain heightmap, in blocks,",
                    "when a front Terrain Scanner is on the network; 0 turns the look-ahead off.")
            .defineInRange("terrainLookaheadMaxDistance", 256, 0, 1024);
    public static final ModConfigSpec.IntValue LAMP_LIGHT_LEVEL = BUILDER
            .comment("Block light emitted by a modular table with a fully lit lamp; 0 disables it.")
            .defineInRange("lampLightLevel", 5, 0, 15);
    public static final ModConfigSpec.IntValue WIRE_MAX_SPAN = BUILDER
            .comment("Longest Avionics Wire span between two consecutive connectors/supports, in blocks.")
            .defineInRange("wireMaxSpan", 24, 2, 64);
    public static final ModConfigSpec.IntValue WIRE_MAX_POINTS = BUILDER
            .comment("Most connectors and supports a single Avionics Wire may pass through, ends included.")
            .defineInRange("wireMaxPoints", 32, 2, 128);
    public static final ModConfigSpec.IntValue WIRE_BLOCKS_PER_ITEM = BUILDER
            .comment("Blocks of wire made from one Avionics Wire item (costs round up).")
            .defineInRange("wireBlocksPerItem", 8, 1, 64);
    public static final ModConfigSpec.BooleanValue CALLOUT_SILENCE_MUTES_PULL_UP = BUILDER
            .comment("Whether silencing a panel also mutes the spoken PULL UP of the Aural Warning Module.",
                    "Real aircraft keep calling PULL UP while it holds, so the default is false.")
            .define("calloutSilenceMutesPullUp", false);
    public static final ModConfigSpec.IntValue TABLE_TILT_MAX_DEGREES = BUILDER
            .comment("Steepest tilt a Table Holder ball joint may give a panel, in degrees (floored to 5-degree steps).")
            .defineInRange("tableTiltMaxDegrees", 45, 0, 75);
    public static final ModConfigSpec.IntValue EICAS_MAX_SCREEN_CELLS = BUILDER
            .comment("Most cells along each side of one fused EICAS screen; larger runs of tiles split into several screens.")
            .defineInRange("eicasMaxScreenCells", 6, 1, 6);
    public static final ModConfigSpec.IntValue EICAS_MAX_PAGES = BUILDER
            .comment("Most pages one EICAS screen may hold.")
            .defineInRange("eicasMaxPages", 6, 1, 6);
    public static final ModConfigSpec.IntValue EICAS_MAX_WIDGETS_PER_PAGE = BUILDER
            .comment("Most widgets one EICAS page may hold.")
            .defineInRange("eicasMaxWidgetsPerPage", 32, 1, 64);
    public static final ModConfigSpec.IntValue FLOW_MAX_NODES = BUILDER
            .comment("Most nodes the flows of one I/O Manager may run, counting the inside of each subflow where it is used.")
            .defineInRange("flowMaxNodes", 128, 1, 512);
    public static final ModConfigSpec.IntValue FLOW_MAX_STEPS_PER_TICK = BUILDER
            .comment("Most steps the flows of one I/O Manager run in a tick; a run that goes over it stops there.")
            .defineInRange("flowMaxStepsPerTick", 512, 16, 8192);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private ModConfig() {}
}
