// Bootstrap of the dial 1x1 shape variant `chicken_head` (guide §9.6): a radio "chicken-head" knob.
// Same housing and parchment scale as the default dial (own texture copy). The knob is a dark-metal head: a 2x2x2
// crown on the axis, a 2x1x1 beak stepping down to the north and two 1x1x1 wings behind the axis (an arrow from
// above), with a parchment pointer line along the top of the
// crown and the beak to the tip. The stepped side profile and the beak show the angle by silhouette (guide §9.4,
// knob rule); the dark body with a light line tells it apart from the default brass blade at a glance.
// The knob turns about the vertical axis through X/Z 8 like the default; every corner is within 2.24 of it.
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint, 4 high.
// Writes dial_module_1x1_chicken_head.bbmodel. Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../../_tools/bbtools.mjs';
import { ownTexture } from '../../../_tools/shape-variants.mjs';

// Light from the north-west, like the default dial: the lit edge takes the light end of each ramp.
const MAPS = {
  // Housing: the default dial's housing (brass lip framing the parchment scale: marks at min SW, mid N, max SE).
  housingSide: checkMap('housing side', ['5443', 'yxxw'], 4, 2),
  housingTop: checkMap('housing top', ['KXPI', 'JwwH', 'IxwG', 'PyxP'], 4, 4),
  housingBottom: checkMap('housing bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // Crown (2x2x2): parchment pointer line on its north half, dark metal elsewhere.
  crownTop: checkMap('crown top', ['JI', 'zy'], 2, 2),
  crownNorth: checkMap('crown north', ['IH', 'yx'], 2, 2),
  crownSide: checkMap('crown side', ['zz', 'yx'], 2, 2),
  crownSouth: checkMap('crown south', ['yx', 'xw'], 2, 2),
  // Beak (2x1x1): the pointer line runs over its top and down its tip.
  beakTop: checkMap('beak top', ['KJ'], 2, 1),
  beakNorth: checkMap('beak north', ['JH'], 2, 1),
  beakSide: checkMap('beak side', ['y'], 1, 1),
  // Wings (1x1x1, either side of the crown, behind the axis): the wide tail of the head, dark metal.
  wingTop: checkMap('wing top', ['z'], 1, 1),
  wingSide: checkMap('wing side', ['x'], 1, 1),
};
const UV = {
  housingSide: [0, 0, 4, 2], housingTop: [4, 0, 8, 4], housingBottom: [8, 0, 12, 4],
  crownTop: [0, 4, 2, 6], crownNorth: [2, 4, 4, 6], crownSide: [4, 4, 6, 6], crownSouth: [6, 4, 8, 6],
  beakTop: [0, 6, 2, 7], beakNorth: [2, 6, 4, 7], beakSide: [4, 6, 5, 7],
  wingTop: [5, 6, 6, 7], wingSide: [6, 6, 7, 7],
};
const atlas = canvas(16, 16, 'w');
for (const [key, map] of Object.entries(MAPS)) blit(atlas, map, UV[key][0], UV[key][1]);

const textures = [ownTexture('chicken_head', 'dial_module', atlas, { particle: true })];
const uv = region => px(16, UV[region]);
const sides = region => Object.fromEntries(['north', 'south', 'east', 'west'].map(s => [s, face(uv(region), 0)]));

const housing = [
  cube('housing', [6, 0, 6], [10, 2, 10], { ...sides('housingSide'), up: face(uv('housingTop'), 0), down: face(uv('housingBottom'), 0) }, 1),
];
const knob = [
  // No down faces: the knob turns on the dial plate. The beak hides the lower half of the crown's north face.
  cube('knob_crown', [7, 2, 7], [9, 4, 9], {
    north: face(uv('crownNorth'), 0), south: face(uv('crownSouth'), 0),
    east: face(uv('crownSide'), 0), west: face(uv('crownSide'), 0), up: face(uv('crownTop'), 0),
  }, 3),
  // Asymmetric pointer: the beak reaches 2 units ahead of the axis (north), the crown 1 behind.
  cube('knob_pointer', [7, 2, 6], [9, 3, 7], {
    north: face(uv('beakNorth'), 0), east: face(uv('beakSide'), 0), west: face(uv('beakSide'), 0), up: face(uv('beakTop'), 0),
  }, 3),
  // Wings: the tail widens behind the axis, so the head reads as an arrow from above. They touch the crown's
  // sides (those faces are hidden, so they are left out); corners stay 2.24 from the axis.
  cube('knob_wing_west', [6, 2, 8], [7, 3, 9], {
    north: face(uv('wingSide'), 0), south: face(uv('wingSide'), 0), west: face(uv('wingSide'), 0), up: face(uv('wingTop'), 0),
  }, 3),
  cube('knob_wing_east', [9, 2, 8], [10, 3, 9], {
    north: face(uv('wingSide'), 0), south: face(uv('wingSide'), 0), east: face(uv('wingSide'), 0), up: face(uv('wingTop'), 0),
  }, 3),
];
const groups = [group('housing', [8, 0, 8], housing, 1), group('knob', [8, 2, 8], knob, 3)];
writeProject(new URL('dial_module_1x1_chicken_head.bbmodel', import.meta.url),
  { name: 'dial_module_1x1_chicken_head', elements: [...housing, ...knob], groups, textures });
console.log(`Wrote dial_module_1x1_chicken_head.bbmodel: ${housing.length + knob.length} cubes, ${textures.length} texture.`);
