// Bootstrap of the v2.1 rotary dial module 1x1. Writes dial_module_1x1.bbmodel.
// Dark-metal housing with brass corner lugs framing a parchment dial scale (G/H/I/J + P/X marks)
// and a rotating 2x2x2 brass knob with a dark-metal pointer notch on the north edge (guide §9.2–9.4).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

const MAPS = {
  housingSide: checkMap('housing side', ['zzyx', 'xxxw'], 4, 2),
  // Parchment dial plate with grey tick marks and brass corner lugs; dark center under the knob.
  housingTop: checkMap('housing top', ['5PP4', 'PwwX', 'IwwJ', '4GG3'], 4, 4),
  housingBottom: checkMap('housing bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // Brass knob: dark-metal pointer notch (w) on the north face and north-left top corner for crisp reading.
  knobNorth: checkMap('knob north', ['w6', 'w4'], 2, 2),
  knobSide: checkMap('knob side', ['65', '43'], 2, 2),
  knobTop: checkMap('knob top', ['w8', '65'], 2, 2),
};

const UV = {
  housingSide: [0, 0, 4, 2],
  housingTop: [4, 0, 8, 4],
  housingBottom: [8, 0, 12, 4],
  knobNorth: [0, 4, 2, 6],
  knobSide: [2, 4, 4, 6],
  knobTop: [4, 4, 6, 6],
};

const atlas = canvas(16, 16, 'w');
for (const [key, map] of Object.entries(MAPS)) blit(atlas, map, UV[key][0], UV[key][1]);

const textures = [texture('dial_module', 16, { source: atlas, particle: true })];
const uv = region => px(16, UV[region]);
const sides = region => Object.fromEntries(['north', 'south', 'east', 'west'].map(s => [s, face(uv(region), 0)]));

const housing = [
  cube('housing', [6, 0, 6], [10, 2, 10], {
    ...sides('housingSide'),
    up: face(uv('housingTop'), 0),
    down: face(uv('housingBottom'), 0),
  }, 1),
];

const knob = [
  // No down face: sits flush on the dial plate.
  cube('dial_knob', [7, 2, 7], [9, 4, 9], {
    north: face(uv('knobNorth'), 0),
    south: face(uv('knobSide'), 0),
    east: face(uv('knobSide'), 0),
    west: face(uv('knobSide'), 0),
    up: face(uv('knobTop'), 0),
  }, 3),
];

const groups = [
  group('housing', [8, 0, 8], housing, 1),
  group('knob', [8, 2, 8], knob, 3),
];

writeProject(new URL('dial_module_1x1.bbmodel', import.meta.url), {
  name: 'dial_module_1x1',
  elements: [...housing, ...knob],
  groups,
  textures,
});
console.log(`Wrote dial_module_1x1.bbmodel: ${housing.length + knob.length} cubes, ${textures.length} texture.`);
