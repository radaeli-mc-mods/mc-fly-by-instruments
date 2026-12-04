// Bootstrap of the v2.1 toggle switch module 1x1. Writes switch_module_1x1.bbmodel.
// Dark-metal housing with brass rim, north and south redstone status strips (off/on + emissive overlay),
// industrial-iron pivot stem and a polished brass T-bar toggle paddle (guide §9.2–9.4).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

// --- Two 16 x 16 atlases, 1 texel = 1 unit (only the 2px north status strip swaps) ---------
const BASE_MAPS = {
  housingSide: checkMap('housing side', ['zzyx', 'xxxw'], 4, 2),
  housingNorthOff: checkMap('housing north off', ['zrrx', 'xxxw'], 4, 2),
  housingNorthOn: checkMap('housing north on', ['zTUx', 'xxxw'], 4, 2),
  // Brass rim; 2px redstone indicator on the north edge (row 0) and its 180° copy on the south edge
  // (row 3, mirrored), so the state reads from either side; 2x2 dark pivot slot in center.
  housingTopOff: checkMap('housing top off', ['6rr4', '5ww3', '5ww3', '4rr2'], 4, 4),
  housingTopOn: checkMap('housing top on', ['6TU4', '5ww3', '5ww3', '4UT2'], 4, 4),
  housingBottom: checkMap('housing bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // Industrial-iron pivot stem (extends into housing down to Y=1 so tilting leaves no gap).
  stemSide: checkMap('stem side', ['qp', 'po'], 2, 2),
  // Brass T-bar paddle (4x1x2) on top of the stem.
  paddleTop: checkMap('paddle top', ['8876', '6554'], 4, 2),
  paddleBottom: checkMap('paddle bottom', ['4332', '3221'], 4, 2),
  paddleFront: checkMap('paddle front', ['7654'], 4, 1),
  paddleEnd: checkMap('paddle end', ['64'], 2, 1),
  // Emissive 2x1 strip used by switch_module_1x1_indicator.
  indicatorStrip: checkMap('indicator strip', ['TU'], 2, 1),
};

const UV = {
  housingSide: [0, 0, 4, 2],
  housingTop: [4, 0, 8, 4],
  housingBottom: [8, 0, 12, 4],
  stemSide: [0, 4, 2, 6],
  paddleTop: [4, 4, 8, 6],
  paddleBottom: [8, 4, 12, 6],
  paddleFront: [0, 6, 4, 7],
  paddleEnd: [4, 6, 6, 7],
  housingNorth: [0, 8, 4, 10],
  indicatorStrip: [4, 8, 6, 9],
};

function buildAtlas(on) {
  const img = canvas(16, 16, 'w');
  for (const [region, coords] of Object.entries(UV)) {
    const mapKey = region === 'housingTop' ? (on ? 'housingTopOn' : 'housingTopOff')
      : region === 'housingNorth' ? (on ? 'housingNorthOn' : 'housingNorthOff')
        : region;
    blit(img, BASE_MAPS[mapKey], coords[0], coords[1]);
  }
  return img;
}

const textures = [
  texture('switch_module', 16, { source: buildAtlas(false), particle: true }),
  texture('switch_module_on', 16, { source: buildAtlas(true) }),
];

const uv = region => px(16, UV[region]);

const housing = [
  cube('housing', [6, 0, 6], [10, 2, 10], {
    north: face(uv('housingNorth'), 0),
    // Same strip as north: seen from the south it is the north side turned 180°.
    south: face(uv('housingNorth'), 0),
    east: face(uv('housingSide'), 0),
    west: face(uv('housingSide'), 0),
    up: face(uv('housingTop'), 0),
    down: face(uv('housingBottom'), 0),
  }, 1),
];

const lever = [
  // Stem reaches Y=1 inside the housing; top is hidden under the paddle.
  cube('lever_stem', [7, 1, 7], [9, 3, 9], {
    north: face(uv('stemSide'), 0),
    south: face(uv('stemSide'), 0),
    east: face(uv('stemSide'), 0),
    west: face(uv('stemSide'), 0),
  }, 2),
  cube('lever_paddle', [6, 3, 7], [10, 4, 9], {
    north: face(uv('paddleFront'), 0),
    south: face(uv('paddleFront'), 0),
    east: face(uv('paddleEnd'), 0),
    west: face(uv('paddleEnd'), 0),
    up: face(uv('paddleTop'), 0),
    down: face(uv('paddleBottom'), 0),
  }, 3),
];

const indicator = [
  cube('indicator_glow', [7, 1, 6], [9, 2, 7], {
    up: face(uv('indicatorStrip'), 1),
    north: face(uv('indicatorStrip'), 1),
  }, 4),
  // South copy of the glow, turned 180° (top strip mirrored to match the housing top).
  cube('indicator_glow_south', [7, 1, 9], [9, 2, 10], {
    up: face(px(16, [6, 8, 4, 9]), 1),
    south: face(uv('indicatorStrip'), 1),
  }, 4),
];

const groups = [
  group('housing', [8, 0, 8], housing, 1),
  group('lever', [8, 2, 8], lever, 3),
  group('indicator', [8, 1, 8], indicator, 4),
];

writeProject(new URL('switch_module_1x1.bbmodel', import.meta.url), {
  name: 'switch_module_1x1',
  elements: [...housing, ...lever, ...indicator],
  groups,
  textures,
});
console.log(`Wrote switch_module_1x1.bbmodel: ${housing.length + lever.length + indicator.length} cubes, ${textures.length} textures.`);
