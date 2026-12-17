package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.sensor.terrain.TerrainGrid;

/**
 * The terrain map one Navigation Display draws: a world-aligned {@link TerrainGrid} and where the aircraft is over it
 * now. The grid is sampled a few times a second while the aircraft position comes every frame, so the map slides and
 * turns smoothly between samples. Pure data for {@link NavDisplayLayout}.
 *
 * @param grid       the sampled terrain; null until the first sample
 * @param aircraftX  world X of the aircraft (the table) this frame
 * @param aircraftZ  world Z of the aircraft this frame
 * @param referenceY the aircraft's altitude the colours are measured from
 * @param alert      a terrain alert is active: the frame flashes red
 * @param flash      the alert frame's blink phase, on or off this frame
 */
record NavTerrainView(TerrainGrid grid, double aircraftX, double aircraftZ, double referenceY, boolean alert,
                      boolean flash) {}
