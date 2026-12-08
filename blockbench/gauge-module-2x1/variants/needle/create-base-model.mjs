// Bootstrap of the gauge 2x1 shape variant `needle` (guide §9.6): a parchment arc dial; the needle is drawn by
// GaugeModuleRenderer, not modelled. The 10x4x2 dark-metal housing keeps the default brass rim around an 8x2 window,
// now parchment with a painted scale arc (min, mid and max ticks), and a 2x1x1 brass hub on the south rim covers
// the needle's pivot. Pointer contract (model units, see README): pivot (8, 9.4), dial face at Y 2, radius 2.4,
// -65° (min) to +65° (max) from straight north.
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 10 x 4 footprint, 3 high (guide §9.2).
// Writes gauge_module_2x1_needle.bbmodel. Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../../_tools/bbtools.mjs';
import { ownTexture } from '../../../_tools/shape-variants.mjs';

// --- One 16 x 16 atlas, 1 texel = 1 unit; light from the north-west -------------------------------------------
// Dial (rows z 7 and 8, x 4..11): pixels about 2-2.7 from the pivot (8, 9.4) carry the scale: light-grey mid tick
// (X) at ±15° (x 7 and 8, row 7), dark end ticks (P) at min (-70°, x 5) and max (+70°, x 10), row 8. Parchment
// lit NW -> SE.
const MAPS = {
  housingTop: checkMap('housing top', [
    '6666666665',
    '6KJIXXIIH4',
    '5JPIIHHPG4',
    '5444444443'], 10, 4),
  housingBottom: checkMap('housing bottom', ['wxxxxxxxxw', 'xyyyyyyyyx', 'xyyyyyyyyx', 'wxxxxxxxxw'], 10, 4),
  sideLong: checkMap('long side', ['zzzzzzzzzy', 'xxxxxxxxxw'], 10, 2),
  sideShort: checkMap('short side', ['zzzy', 'xxxw'], 4, 2),
  // Pivot hub: polished brass boss, lit on top and on the north face that faces the dial.
  hubTop: checkMap('hub top', ['76'], 2, 1),
  hubNorth: checkMap('hub north', ['65'], 2, 1),
  hubSouth: checkMap('hub south', ['43'], 2, 1),
  hubSide: checkMap('hub side', ['4'], 1, 1),
};
const UV = {
  housingTop: [0, 0, 10, 4], housingBottom: [0, 4, 10, 8], sideLong: [0, 8, 10, 10], sideShort: [10, 0, 14, 2],
  hubTop: [10, 2, 12, 3], hubNorth: [10, 3, 12, 4], hubSouth: [12, 3, 14, 4], hubSide: [12, 2, 13, 3],
};
const atlas = canvas(16, 16, 'w');
for (const [key, map] of Object.entries(MAPS)) blit(atlas, map, UV[key][0], UV[key][1]);

const textures = [ownTexture('needle', 'gauge_module', atlas, { particle: true })];
const uv = region => px(16, UV[region]);
const elements = [
  cube('housing', [3, 0, 6], [13, 2, 10], {
    north: face(uv('sideLong'), 0), south: face(uv('sideLong'), 0),
    east: face(uv('sideShort'), 0), west: face(uv('sideShort'), 0),
    up: face(uv('housingTop'), 0), down: face(uv('housingBottom'), 0),
  }, 1),
  // No down face: it sits on the rim. The needle's root (drawn at Y 2.02) is hidden under it.
  cube('needle_hub', [7, 2, 9], [9, 3, 10], {
    north: face(uv('hubNorth'), 0), south: face(uv('hubSouth'), 0),
    east: face(uv('hubSide'), 0), west: face(uv('hubSide'), 0), up: face(uv('hubTop'), 0),
  }, 2),
];
const groups = [group('gauge', [8, 0, 8], elements)];
writeProject(new URL('gauge_module_2x1_needle.bbmodel', import.meta.url),
  { name: 'gauge_module_2x1_needle', elements, groups, textures });
console.log(`Wrote gauge_module_2x1_needle.bbmodel: ${elements.length} cubes, ${textures.length} texture.`);
