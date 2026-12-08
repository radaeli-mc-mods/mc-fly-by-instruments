// Bootstrap of the buzzer 1x1 shape variant `horn` (guide §9.6): a small brass horn on the housing, static.
// A low 4x4x1 dark-metal plate with a brass rim, a 2x2x2 brass throat at the back (north, the panel's far side) and
// a 4x3x2 flared bell in front whose mouth faces the pilot (south), painted with a dark throat hole.
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint, 4 high (guide §9.2).
// Writes buzzer_module_1x1_horn.bbmodel. Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../../_tools/bbtools.mjs';
import { ownTexture } from '../../../_tools/shape-variants.mjs';

// --- One 16 x 16 atlas, 1 texel = 1 unit; light from the north-west, outer edges in the dark end of the ramp ---
const MAPS = {
  plateSide: checkMap('plate side', ['zyyx'], 4, 1),
  // Brass rim around the horn (the middle and the south half are under it).
  plateTop: checkMap('plate top', ['6554', '5wx3', '5xw3', '4332'], 4, 4),
  plateBottom: checkMap('plate bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // Throat: darker brass, a polished band on top.
  throatSide: checkMap('throat side', ['54', '32'], 2, 2),
  throatTop: checkMap('throat top', ['65', '54'], 2, 2),
  throatBack: checkMap('throat back', ['43', '32'], 2, 2),
  // Bell mouth (south face): a bright brass lip around a dark 2x2 throat hole.
  mouth: checkMap('bell mouth', ['6776', '7wx5', '5xw3'], 4, 3),
  // Bell sides (z 8..10): the flare is lit at the mouth end; u runs north -> south on the west face.
  bellSide: checkMap('bell side', ['46', '35', '24'], 2, 3),
  bellTop: checkMap('bell top', ['5665', '6776'], 4, 2),
  // Back of the bell around the throat, in shadow.
  bellBack: checkMap('bell back', ['4334', '3223', '2112'], 4, 3),
};
const UV = {
  plateSide: [0, 0, 4, 1], plateTop: [4, 0, 8, 4], plateBottom: [8, 0, 12, 4],
  throatSide: [0, 4, 2, 6], throatTop: [2, 4, 4, 6], throatBack: [4, 4, 6, 6],
  mouth: [0, 6, 4, 9], bellSide: [4, 6, 6, 9], bellTop: [6, 6, 10, 8], bellBack: [10, 6, 14, 9],
};
const atlas = canvas(16, 16, 'w');
for (const [key, map] of Object.entries(MAPS)) blit(atlas, map, UV[key][0], UV[key][1]);

const textures = [ownTexture('horn', 'buzzer_module', atlas, { particle: true })];
const uv = region => px(16, UV[region]);
const mirrored = region => { const [u0, v0, u1, v1] = uv(region); return [u1, v0, u0, v1]; };
const sides = region => Object.fromEntries(['north', 'south', 'east', 'west'].map(s => [s, face(uv(region), 0)]));
const elements = [
  cube('plate', [6, 0, 6], [10, 1, 10], { ...sides('plateSide'), up: face(uv('plateTop'), 0), down: face(uv('plateBottom'), 0) }, 1),
  // No down faces: the horn sits on the plate. The throat's south face is inside the bell.
  cube('throat', [7, 1, 6], [9, 3, 8], {
    north: face(uv('throatBack'), 0), east: face(uv('throatSide'), 0), west: face(uv('throatSide'), 0),
    up: face(uv('throatTop'), 0),
  }, 2),
  cube('bell', [6, 1, 8], [10, 4, 10], {
    south: face(uv('mouth'), 0), north: face(uv('bellBack'), 0),
    // West: u runs north -> south; east: south -> north, so mirror it to keep the lit flare at the mouth.
    west: face(uv('bellSide'), 0), east: face(mirrored('bellSide'), 0),
    up: face(uv('bellTop'), 0),
  }, 2),
];
const groups = [group('buzzer', [8, 0, 8], elements)];
writeProject(new URL('buzzer_module_1x1_horn.bbmodel', import.meta.url),
  { name: 'buzzer_module_1x1_horn', elements, groups, textures });
console.log(`Wrote buzzer_module_1x1_horn.bbmodel: ${elements.length} cubes, ${textures.length} texture.`);
