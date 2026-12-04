// Bootstrap of the v2.2 rotary dial module 1x1. Writes dial_module_1x1.bbmodel.
// Dark-metal housing whose top is a parchment scale ring (12 texels around the knob): grey marks at
// min (SW corner), mid (north) and max (SE corner), dark-metal gap at south (pilot side), matching
// the renderer's -135°..+135° sweep. The knob is a cockpit "pointer" selector: a dark-metal 2x2x1
// base and an asymmetric brass blade that overhangs north, tipped in light parchment (guide §9.2–9.4).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

// Light from the north-west, like the switch paddle and the button/buzzer bezels: the lit edge
// takes the light end of each ramp, the shadowed edge the dark end, and outer edges stay dark.
const MAPS = {
  // Brass lip on the top row frames the parchment dial from the side (family brass rim, §9.3).
  housingSide: checkMap('housing side', ['5443', 'yxxw'], 4, 2),
  // Rows north -> south. Parchment ring shaded NW -> SE; grey marks at min (SW), mid (N), max (SE);
  // dark-metal gap at south. Centre 2x2 sits under the knob.
  housingTop: checkMap('housing top', ['KXPI', 'JwwH', 'IxwG', 'PyxP'], 4, 4),
  housingBottom: checkMap('housing bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // Dark-metal collar, lit on the left like the buzzer cap.
  baseSide: checkMap('knob base side', ['zx'], 2, 1),
  // Blade top: parchment tip, brass fading towards the tail so the pointer reads front-heavy.
  bladeTop: checkMap('blade top', ['KJ', '76', '65'], 2, 3),
  bladeDown: checkMap('blade down', ['43', '33', '32'], 2, 3),
  bladeNorth: checkMap('blade north', ['JH'], 2, 1),
  bladeSouth: checkMap('blade south', ['43'], 2, 1),
  // u runs south -> north on east, north -> south on west (checked in render).
  bladeEast: checkMap('blade east', ['34G'], 3, 1),
  bladeWest: checkMap('blade west', ['I54'], 3, 1),
};

const UV = {
  housingSide: [0, 0, 4, 2],
  housingTop: [4, 0, 8, 4],
  housingBottom: [8, 0, 12, 4],
  baseSide: [0, 4, 2, 5],
  bladeNorth: [0, 5, 2, 6],
  bladeSouth: [2, 5, 4, 6],
  bladeTop: [4, 4, 6, 7],
  bladeDown: [6, 4, 8, 7],
  bladeEast: [8, 4, 11, 5],
  bladeWest: [8, 5, 11, 6],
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
  // No up/down faces: sits on the dial plate and is capped by the blade.
  cube('knob_base', [7, 2, 7], [9, 3, 9], sides('baseSide'), 3),
  // Asymmetric pointer: 2 units ahead of the axis (north), 1 behind.
  cube('knob_pointer', [7, 3, 6], [9, 4, 9], {
    north: face(uv('bladeNorth'), 0),
    south: face(uv('bladeSouth'), 0),
    east: face(uv('bladeEast'), 0),
    west: face(uv('bladeWest'), 0),
    up: face(uv('bladeTop'), 0),
    down: face(uv('bladeDown'), 0),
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
