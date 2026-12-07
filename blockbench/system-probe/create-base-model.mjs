// Bootstrap of the System Probe (minimal v1, Beta 4). Writes system_probe.bbmodel.
// A brass mounting flange on the tank face, an industrial-iron body with a brass band and a dark sight-glass strip,
// and a small brass cap with a lens on top: reads as an instrument fitted to a tank, in the family of the sensors.
// Authored mounted on a floor (facing up); the blockstate turns it to the other five faces.
// Cuboids must match SystemProbeBlock.BOXES. Refine in Blockbench; do NOT rerun over a refined source.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

const fill = (width, height, edge, inner, light = edge, dark = edge) => Array.from({ length: height }, (_, y) =>
  Array.from({ length: width }, (_, x) => {
    if (y === 0 || x === 0) return light;
    if (y === height - 1 || x === width - 1) return dark;
    return inner;
  }).join(''));

// Body top: iron, with a brass ring under the cap (cap covers x/z 2..5 of this 8 x 8 face).
const bodyTop = fill(8, 8, 'q', 'q', 'v', 'p').map((row, y) => [...row].map((c, x) =>
  (x >= 1 && x <= 6 && y >= 1 && y <= 6) && !(x >= 2 && x <= 5 && y >= 2 && y <= 5)
    ? (x === 1 || y === 1 ? '6' : '4') : c).join(''));

// --- One 32 x 32 atlas, 1 texel = 1 unit ----------------------------------------------------
// v1.1 (2026-12-06): 20% smaller than v1 (flange 10, body 8 x 4, cap 4 x 1 = 6 high); the cap is also the wire
// connector, so Avionics Wires end on its grey core.
const MAPS = {
  flangeTop: checkMap('flange top', fill(10, 10, '5', 'x', '6', '4'), 10, 10),
  flangeBottom: checkMap('flange bottom', fill(10, 10, 'w', 'x'), 10, 10),
  flangeSide: checkMap('flange side', ['5444444443'], 10, 1),
  bodyTop: checkMap('body top', bodyTop, 8, 8),
  bodySide: checkMap('body side', ['vvvvvvvq', 'pLMMMMLo', 'q344443p', 'ooooooon'], 8, 4),
  capSide: checkMap('cap side', ['5443'], 4, 1),
  capTop: checkMap('cap top', ['6554', '5VQ3', '5QN3', '4332'], 4, 4),
};
const UV = {
  flangeTop: [0, 0, 10, 10], flangeBottom: [10, 0, 20, 10], bodyTop: [0, 10, 8, 18], bodySide: [8, 10, 16, 14],
  flangeSide: [8, 14, 18, 15], capSide: [20, 0, 24, 1], capTop: [20, 1, 24, 5],
};
const atlas = canvas(32, 32, 'w');
for (const [key, map] of Object.entries(MAPS)) blit(atlas, map, UV[key][0], UV[key][1]);

const textures = [texture('system_probe', 32, { source: atlas, particle: true })];
const uv = region => px(32, UV[region]);
const sides = region => Object.fromEntries(['north', 'south', 'east', 'west'].map(s => [s, face(uv(region), 0)]));
const elements = [
  cube('flange', [3, 0, 3], [13, 1, 13],
    { ...sides('flangeSide'), up: face(uv('flangeTop'), 0), down: face(uv('flangeBottom'), 0) }, 1),
  // No down face: it sits on the flange.
  cube('body', [4, 1, 4], [12, 5, 12], { ...sides('bodySide'), up: face(uv('bodyTop'), 0) }, 2),
  cube('cap', [6, 5, 6], [10, 6, 10], { ...sides('capSide'), up: face(uv('capTop'), 0) }, 3),
];
const groups = [group('system_probe', [8, 0, 8], elements)];
writeProject(new URL('system_probe.bbmodel', import.meta.url), { name: 'system_probe', elements, groups, textures });
console.log(`Wrote system_probe.bbmodel: ${elements.length} cubes, ${textures.length} texture.`);
