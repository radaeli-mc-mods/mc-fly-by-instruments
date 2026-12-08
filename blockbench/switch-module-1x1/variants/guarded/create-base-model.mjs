// Bootstrap of the switch 1x1 shape variant `guarded` (guide §9.6): the toggle between two fixed guard cheeks.
// The guard is part of the housing models (_off/_on): two dark-metal cheeks (dark caps), 1 wide and 2 high,
// along the lever's throw (X sides), which with the housing make the U seen from the pilot. The lever keeps the
// default pivot (8, 2, 8) and travel (±28° about X), but its brass tip is 2 wide instead of the default 4-wide
// paddle: a 4-wide paddle sweeps the whole 4x4 footprint above Y 2.4, so no integer guard could stand inside the
// footprint without crossing its arc (see README). The emissive indicator overlay is the default one, unchanged.
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint, 4 high.
// Writes switch_module_1x1_guarded.bbmodel. Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../../_tools/bbtools.mjs';
import { ownTexture } from '../../../_tools/shape-variants.mjs';

const VARIANT = 'guarded';
// --- Two 16 x 16 atlases, 1 texel = 1 unit; regions shared with the default switch keep the default UVs --------
const MAPS = {
  housingSide: checkMap('housing side', ['zzyx', 'xxxw'], 4, 2),
  housingNorthOff: checkMap('housing north off', ['zrrx', 'xxxw'], 4, 2),
  housingNorthOn: checkMap('housing north on', ['zTUx', 'xxxw'], 4, 2),
  // Redstone strips on the north and south edges between the cheeks; brass rim under the cheeks.
  housingTopOff: checkMap('housing top off', ['6rr4', '5ww3', '5ww3', '4rr2'], 4, 4),
  housingTopOn: checkMap('housing top on', ['6TU4', '5ww3', '5ww3', '4UT2'], 4, 4),
  housingBottom: checkMap('housing bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // Lever: industrial-iron stem (as the default) and a 2x1x2 polished brass tip.
  stemSide: checkMap('stem side', ['qp', 'po'], 2, 2),
  tipTop: checkMap('tip top', ['87', '65'], 2, 2),
  tipSide: checkMap('tip side', ['75'], 2, 1),
  indicatorStrip: checkMap('indicator strip', ['TU'], 2, 1),
  // Guard cheeks (z 6..10, y 2..4): outer face lit at the top, inner face in shadow, dark-metal cap lit at the north
  // end. QA beta 6: brass caps made three brass marks per switch and hid the lever tip on the table; the polished
  // tip is now the only brass above the housing, so the lever reads first and the guard as a frame around it.
  cheekOuter: checkMap('cheek outer', ['zzzy', 'yxxw'], 4, 2),
  cheekInner: checkMap('cheek inner', ['yxxx', 'xwww'], 4, 2),
  cheekEnd: checkMap('cheek end', ['z', 'x'], 1, 2),
  cheekTop: checkMap('cheek top', ['z', 'y', 'y', 'x'], 1, 4),
};
const UV = {
  housingSide: [0, 0, 4, 2], housingTop: [4, 0, 8, 4], housingBottom: [8, 0, 12, 4],
  stemSide: [0, 4, 2, 6], tipTop: [4, 4, 6, 6], tipSide: [6, 4, 8, 5],
  housingNorth: [0, 8, 4, 10], indicatorStrip: [4, 8, 6, 9],
  cheekOuter: [0, 10, 4, 12], cheekInner: [4, 10, 8, 12], cheekEnd: [8, 10, 9, 12], cheekTop: [9, 10, 10, 14],
};
function atlas(on) {
  const img = canvas(16, 16, 'w');
  for (const [region, [x, y]] of Object.entries(UV)) {
    const key = region === 'housingTop' ? (on ? 'housingTopOn' : 'housingTopOff')
      : region === 'housingNorth' ? (on ? 'housingNorthOn' : 'housingNorthOff') : region;
    blit(img, MAPS[key], x, y);
  }
  return img;
}
const textures = [
  ownTexture(VARIANT, 'switch_module', atlas(false), { particle: true }),
  ownTexture(VARIANT, 'switch_module_on', atlas(true)),
];
const uv = region => px(16, UV[region]);
const mirrored = region => { const [u0, v0, u1, v1] = uv(region); return [u1, v0, u0, v1]; };

const housing = [
  cube('housing', [6, 0, 6], [10, 2, 10], {
    north: face(uv('housingNorth'), 0), south: face(uv('housingNorth'), 0),
    east: face(uv('housingSide'), 0), west: face(uv('housingSide'), 0),
    up: face(uv('housingTop'), 0), down: face(uv('housingBottom'), 0),
  }, 1),
  // Cheeks stand on the housing (no down face), clear of the lever (x 7..9) at every angle.
  cube('guard_west', [6, 2, 6], [7, 4, 10], {
    west: face(uv('cheekOuter'), 0), east: face(mirrored('cheekInner'), 0),
    north: face(uv('cheekEnd'), 0), south: face(uv('cheekEnd'), 0), up: face(uv('cheekTop'), 0),
  }, 1),
  cube('guard_east', [9, 2, 6], [10, 4, 10], {
    east: face(uv('cheekOuter'), 0), west: face(mirrored('cheekInner'), 0),
    north: face(uv('cheekEnd'), 0), south: face(uv('cheekEnd'), 0), up: face(uv('cheekTop'), 0),
  }, 1),
];
const lever = [
  // Same stem as the default: reaches Y 1 inside the housing so tilting leaves no gap; top hidden by the tip.
  cube('lever_stem', [7, 1, 7], [9, 3, 9], {
    north: face(uv('stemSide'), 0), south: face(uv('stemSide'), 0), east: face(uv('stemSide'), 0), west: face(uv('stemSide'), 0),
  }, 2),
  cube('lever_tip', [7, 3, 7], [9, 4, 9], {
    north: face(uv('tipSide'), 0), south: face(uv('tipSide'), 0), east: face(uv('tipSide'), 0), west: face(uv('tipSide'), 0),
    up: face(uv('tipTop'), 0),
  }, 3),
];
const indicator = [
  cube('indicator_glow', [7, 1, 6], [9, 2, 7], { up: face(uv('indicatorStrip'), 1), north: face(uv('indicatorStrip'), 1) }, 4),
  cube('indicator_glow_south', [7, 1, 9], [9, 2, 10], { up: face(px(16, [6, 8, 4, 9]), 1), south: face(uv('indicatorStrip'), 1) }, 4),
];
const groups = [
  group('housing', [8, 0, 8], housing, 1),
  group('lever', [8, 2, 8], lever, 3),
  group('indicator', [8, 1, 8], indicator, 4),
];
writeProject(new URL('switch_module_1x1_guarded.bbmodel', import.meta.url),
  { name: 'switch_module_1x1_guarded', elements: [...housing, ...lever, ...indicator], groups, textures });
console.log(`Wrote switch_module_1x1_guarded.bbmodel: ${housing.length + lever.length + indicator.length} cubes, ${textures.length} textures.`);
