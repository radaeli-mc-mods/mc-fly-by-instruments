// Bootstrap of the ITEM models of the Altimeter Module, the Vertical Speed Indicator and the Turn Coordinator (1x1 and
// 2x2): what the
// player carries in the inventory, the hand and on the ground. The table models (flat housing, plate, desk wedge in
// ../altimeter-module-1x1, ../altimeter-module-2x2 and the VSI folders) stay what the Modular Table renders; their
// lens is blank because the screen is drawn in game, so as items they read as two identical dark squares.
// These are pocket gauges in the language of the Attitude Indicator item (../attitude-indicator-item): industrial
// iron case, brass bezel, dark lens, but with the dial PAINTED, so each instrument reads at 16 px:
//   - altimeter: one diagonal brass hand toward 1-2 o'clock over the centred counter drum;
//   - VSI: the climb / descent arrows centred, no needle;
//   - Turn Coordinator: level miniature aircraft from behind over the inclinometer tube with its dark ball.
// Size reads by silhouette: the 1x1 is ROUND (octagonal iron case and bezel), the 2x2 SQUARE with rivets.
// Lies flat: rests on Y 0, centred on X/Z 8, face up (north = low Z = top of the inventory icon).
// Writes altimeter_item, altimeter_2x2_item, vertical_speed_indicator_item, vertical_speed_indicator_2x2_item,
// turn_coordinator_item, turn_coordinator_2x2_item (.bbmodel). Refine in Blockbench afterwards; do NOT rerun over a refined source.
//   node blockbench/altitude-instrument-items/create-base-model.mjs [model ...]   (names given: only those)
import { texture, face, cube, group, writeProject, canvas, blit, checkMap, PALETTE } from '../_tools/bbtools.mjs';

const ONLY = process.argv.slice(2);

// --- Dials (10 x 10 lens). '.' = lens corner: bezel ring on the round gauge, rivet on the square one. ----------
// Lens ramp L..Q with the light from the north-west and one blue glint (guide §8.3); marks in parchment (I J K)
// and grey (X), hands in brass (3 hub, 5 short hand, 7 / 8 long hand), counter digits in grey P.
export const DIALS = {
  // Altimeter (2026-12-17, option A): one brass hand from the hub (centre) toward 1-2 o'clock, diagonal so it never
  // reads as the Turn Coordinator's level wings, and the parchment counter drum centred below (columns 2..7). No rim
  // ticks. Same dial on both sizes.
  altimeter: [
    '.QONNNNNN.',
    'OYNNNNNNNN',
    'NNMMMMM8MN',
    'NMMMMM7MMM',
    'NMMM57MMMM',
    'NMMMMMMMMM',
    'NMKPKPKPML',
    'NMHPHPHPML',
    'NMMMMMMMML',
    '.NMMNNMLL.',
  ],
  // VSI (2026-12-17, revised): no needle; the climb / descent arrows in parchment, one over the other. Even widths
  // (2 px tip, 4 px base) so they sit exactly on the centre of the 10 x 10 dial: columns 3..6, rows 2..7.
  vertical_speed_indicator: [
    '.QONNNNNN.',
    'OYNNNNNNNN',
    'NNMMJJMMMN',
    'NMMJJJJMMM',
    'NMMMMMMMMM',
    'NMMMMMMMMM',
    'NMMJJJJMMM',
    'NMMMJJMMML',
    'NMMMMMMMML',
    '.NMMNNMLL.',
  ],
  // Turn Coordinator (2026-12-17): the miniature aircraft seen from behind, level and centred (parchment wings,
  // brass hub and fin) between grey level marks at 9 and 3. Nothing under it: the inclinometer read as noise.
  turn_coordinator: [
    '.QONNNNNN.',
    'OYNNNNNNNN',
    'NNMMMMMMMN',
    'NMMMMMMMMM',
    'NMMM87MMMM',
    'XMKK65KKMX',
    'NMMMMMMMMM',
    'NMMMMMMMML',
    'NMMMMMMMML',
    '.NMMNNMLL.',
  ],
  // Attitude Indicator 3x3 (2026-12-17, square gauge): the horizon of the Attitude Indicator item, sky over a wooden
  // ground with the parchment horizon line and the brass aircraft symbol straddling it.
  attitude_indicator_3x3: [
    '.YQQQQQQQ.',
    'QVVVVVVVVV',
    'VVVVVVVVVV',
    'VVVVVVVVVV',
    'VVVVVVVVVV',
    'JJJJ77JJJJ',
    'jj667766jj',
    'eeeeeeeeee',
    'dddddddddd',
    '.dddddddd.',
  ],
  // Navigation Display (2026-12-17, round gauge like the other small instruments with a big version): the brass
  // heading index at the top, grey ticks at the cardinal points and the cream aircraft seen from above in the centre.
  navigation_display: [
    '.QON66NNN.',
    'OYNNNNNNNN',
    'NNMMMMMMMN',
    'NMMMJJMMMM',
    'XMJJJJJJMX',
    'NMMMJJMMMM',
    'NMMJJJJMMM',
    'NMMMMMMMML',
    'NMMMMMMMML',
    '.NMMXXMLL.',
  ],
};

// --- Shapes (rows of [x0, x1) per z, in model units) ----------------------------------------------------------
const rows = spec => spec.flatMap(([n, x0, x1]) => Array.from({ length: n }, () => [x0, x1]));
const SHAPES = {
  round: {
    caseZ: 1, case: rows([[1, 3, 13], [1, 2, 14], [10, 1, 15], [1, 2, 14], [1, 3, 13]]),
    bezelZ: 2, bezel: rows([[1, 4, 12], [1, 3, 13], [8, 2, 14], [1, 3, 13], [1, 4, 12]]),
  },
  square: {
    caseZ: 1, case: rows([[1, 2, 14], [12, 1, 15], [1, 2, 14]]),
    bezelZ: 2, bezel: rows([[12, 2, 14]]),
  },
};

// --- Atlas (32 x 32, pixels = model units): per shape a 14 x 14 case top and a 12 x 12 bezel top. ------------
export const UV = {
  roundCase: [0, 0, 14, 14], roundBezel: [14, 0, 26, 12],
  squareCase: [0, 14, 14, 28], squareBezel: [14, 14, 26, 26],
  bezelLit: [14, 26, 26, 27], bezelShade: [14, 27, 26, 28],
};
/** Lens rect (x, y, w, h) of each bezel top in the atlas: the finishes keep it. */
export const LENS = { round: [15, 1, 10, 10], square: [15, 15, 10, 10] };

const inShape = (shape, x, z) => z >= 0 && z < shape.length && x >= shape[z][0] && x < shape[z][1];
// Outline by position, light from the north-west: lit, mid (the two transition corners), shade.
function outline(shape, x0, [lit, mid, shade]) {
  const w = 16, map = [];
  for (let z = 0; z < shape.length; z++) {
    let row = '';
    for (let x = x0; x < w - x0; x++) {
      if (!inShape(shape, x, z)) { row += 'n'; continue; }
      const n = !inShape(shape, x, z - 1), wst = !inShape(shape, x - 1, z);
      const s = !inShape(shape, x, z + 1), e = !inShape(shape, x + 1, z);
      if ((n || wst) && (s || e)) row += mid;
      else if (n || wst) row += lit;
      else if (s || e) row += shade;
      else row += '.';
    }
    map.push(row);
  }
  return map;
}

/** A dial entry is one 10 x 10 map for both shapes, or { round, square } when the two sizes paint different dials. */
const dialFor = (entry, shape) => Array.isArray(entry) ? entry : entry[shape];

function atlas(entry) {
  const img = canvas(32, 32, 'n');
  for (const name of ['round', 'square']) {
    const { case: caseRows, bezel } = SHAPES[name];
    // Case: only the 1 px outside the bezel shows; under the bezel plain iron.
    const caseTop = outline(caseRows, 1, ['v', 'q', 'o']).map(r => r.replaceAll('.', 'p'));
    const [cu, cv] = UV[`${name}Case`];
    blit(img, checkMap(`${name} case`, caseTop, 14, 14), cu, cv);
    // Bezel: brass ring, the dial inside; the lens corners are ring (round) or rivets (square).
    const ring = outline(bezel, 2, ['7', '6', '4']);
    const top = ring.map((r, z) => [...r].map((k, x) => {
      if (k !== '.') return k;
      const d = dialFor(entry, name)[z - 1]?.[x - 1];
      if (d !== '.') return d;
      if (name === 'square') return x < 6 && z < 6 ? '8' : '3';      // rivet: lit top-left, dark elsewhere
      return x < 6 ? '6' : '5';
    }).join(''));
    const [bu, bv] = UV[`${name}Bezel`];
    blit(img, checkMap(`${name} bezel`, top, 12, 12), bu, bv);
  }
  blit(img, checkMap('bezel lit', ['7' + '6'.repeat(10) + '5'], 12, 1), UV.bezelLit[0], UV.bezelLit[1]);
  blit(img, checkMap('bezel shade', ['4' + '3'.repeat(10) + '2'], 12, 1), UV.bezelShade[0], UV.bezelShade[1]);
  return img;
}

const OFF = face([0, 0, 0, 0], null);
const iron = ([u0, v0, u1, v1]) => face([u0 * 2, v0 * 2, u1 * 2, v1 * 2], 1); // 16 px texture in the 32 UV space

// Group consecutive equal rows into slabs; a slab face that lies against a slab at least as wide is disabled.
function slabs(rowsOf, z0) {
  const out = [];
  rowsOf.forEach(([x0, x1], i) => {
    const last = out[out.length - 1];
    if (last && last.x0 === x0 && last.x1 === x1) last.z1++;
    else out.push({ x0, x1, z0: z0 + i, z1: z0 + i + 1 });
  });
  return out.map((s, i) => ({ ...s,
    northInner: i > 0 && out[i - 1].x0 <= s.x0 && out[i - 1].x1 >= s.x1,
    southInner: i < out.length - 1 && out[i + 1].x0 <= s.x0 && out[i + 1].x1 >= s.x1 }));
}

function model(name, shapeName, dialKey) {
  if (ONLY.length && !ONLY.includes(name)) return;
  const { case: caseRows, caseZ, bezel, bezelZ } = SHAPES[shapeName];
  const [cu, cv] = UV[`${shapeName}Case`], [bu, bv] = UV[`${shapeName}Bezel`];
  const caseCubes = slabs(caseRows, caseZ).map((s, i) => cube(`case_${i}`, [s.x0, 0, s.z0], [s.x1, 2, s.z1], {
    up: face([cu + s.x0 - 1, cv + s.z0 - caseZ, cu + s.x1 - 1, cv + s.z1 - caseZ], 0),
    down: iron([s.x0, s.z0, s.x1, s.z1]),
    north: s.northInner ? OFF : iron([s.x0, 14, s.x1, 16]), south: s.southInner ? OFF : iron([s.x0, 14, s.x1, 16]),
    east: iron([s.z0, 14, s.z1, 16]), west: iron([s.z0, 14, s.z1, 16]),
  }));
  const strip = (key, a, b) => face([UV[key][0] + a - 2, UV[key][1], UV[key][0] + b - 2, UV[key][1] + 1], 0);
  const bezelCubes = slabs(bezel, bezelZ).map((s, i) => cube(`bezel_${i}`, [s.x0, 2, s.z0], [s.x1, 3, s.z1], {
    up: face([bu + s.x0 - 2, bv + s.z0 - bezelZ, bu + s.x1 - 2, bv + s.z1 - bezelZ], 0),
    north: s.northInner ? OFF : strip('bezelLit', s.x0, s.x1), south: s.southInner ? OFF : strip('bezelShade', s.x0, s.x1),
    west: strip('bezelLit', s.z0, s.z1), east: strip('bezelShade', s.z0, s.z1),
  }, 3));
  const textures = [
    texture(`${dialKey}_item`, 32, { source: atlas(DIALS[dialKey]) }),                    // 0
    texture('industrial_iron_block', 16, { namespace: 'create', particle: true,
      relativePath: '../../reference/create-textures/industrial_iron_block.png' }),         // 1
  ];
  const elements = [...caseCubes, ...bezelCubes];
  const groups = [group('case', [8, 0, 8], caseCubes), group('dial', [8, 2, 8], bezelCubes, 3)];
  writeProject(new URL(`${name}.bbmodel`, import.meta.url), { name, elements, groups, textures });
  console.log(`Wrote ${name}.bbmodel: ${elements.length} cubes.`);
}

if (process.argv[1]?.replaceAll('\\', '/').endsWith('altitude-instrument-items/create-base-model.mjs')) {
  const maps = Object.values(DIALS).flatMap(e => Array.isArray(e) ? [e] : [e.round, e.square]);
  for (const dial of maps) for (const row of dial) for (const k of row) if (k !== '.') {
    if (!(k in PALETTE)) throw new Error(`Unknown key ${k}`);
  }
  model('altimeter_item', 'round', 'altimeter');
  model('altimeter_2x2_item', 'square', 'altimeter');
  model('vertical_speed_indicator_item', 'round', 'vertical_speed_indicator');
  model('vertical_speed_indicator_2x2_item', 'square', 'vertical_speed_indicator');
  model('turn_coordinator_item', 'round', 'turn_coordinator');
  model('turn_coordinator_2x2_item', 'square', 'turn_coordinator');
  model('attitude_indicator_3x3_item', 'square', 'attitude_indicator_3x3');
  model('navigation_display_item', 'round', 'navigation_display');
  model('navigation_display_3x3_item', 'square', 'navigation_display');
}
