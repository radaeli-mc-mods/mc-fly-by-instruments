// EICAS Screen Tile housing (docs/eicas-plan.md §11, guide §9.2-§9.4): one 32x32 atlas, eicas_frame, serves both
// the lone 1x1 tile (a block model, one 4x4x2 cube) and the fused screen of 2+ cells, which the renderer assembles
// at run time as a 9-slice carcass (EicasFrameMesh in Java mirrors fusedFaces below, face for face).
//
// Why code-built: a screen of N cells measures 16N/3 units, which is not an integer, and the guide asks for a 1 unit
// gap between modules. Tiles side by side would leave 1.33-unit slits between the lenses, so the screen is one carcass
// of integer size centred on the cell rectangle: carcass = largest even number <= 16N/3 - 0.5 per axis
// (1 -> 4, 2 -> 10, 3 -> 14, 4 -> 20, 5 -> 26, 6 -> 30), 2 high, a 1-unit rim round the lens (lens = carcass - 2).
// The lone tile is the exception: lens 4x4 over the whole top, rim only on the sides (the altimeter 1x1 family).
//
// Atlas layout (u, v, w, h), 1 texel = 1 unit everywhere:
//   top    (0, 0, 10, 10)  ring of the fused top: corners 1x1, edges 8 long (tiled), and the first 8x8 lens tile
//                          (with the glint) inside at (1, 1)
//   lens   (10, 8, 8, 8)   plain lens tile, repeated over the rest of the lens
//   bottom (10, 0, 8, 8)   dark metal, repeated
//   sideLit   (0, 10, 8, 2) north and west sides: rim band on the top row, dark-metal base below, repeated
//   sideShade (0, 12, 8, 2) south and east sides
// Pixel maps use the PALETTE keys of ../_tools/bbtools.mjs (guide §5); light from the north-west.
import { canvas, blit, checkMap } from '../_tools/bbtools.mjs';

export const TILE = 8;
export const UV = {
  top: [0, 0, 10, 10], lens: [10, 8, 8, 8], bottom: [10, 0, 8, 8], sideLit: [0, 10, 8, 2], sideShade: [0, 12, 8, 2],
};

/** Carcass size in units for n cells on one axis (§11 of the plan; 1 = the lone tile). */
export const carcass = n => [0, 4, 10, 14, 20, 26, 30][n];
/** Offset of the carcass inside the n-cell span (cell = 16/3 units): centred. */
export const inset = n => (16 * n / 3 - carcass(n)) / 2;

// --- The three directions of the study (proposals/). A was chosen; B and C stay in proposals/ only. ---------------
// ring: [N edge, W edge, S edge, E edge, NW, NE, SW, SE corner]; side: [rim row, base row] for lit and shade.
const LENS_GLINT = ['VQOONNNN', 'QYONNNNN', 'OONNNNNN', 'ONNNNNNN', 'NNNNNNNN', 'NNNNNNNN', 'NNNNNNNN', 'NNNNNNNN'];
const LENS_PLAIN = Array(8).fill('NNNNNNNN');
export const DIRECTIONS = {
  // A: continuous brass rim (the altimeter 1x1 family grown): 1 px brass ring with brighter rivet corners, brass band
  // on the sides over the dark-metal base.
  a_brass_rim: {
    title: 'A · Aro de latão contínuo',
    ring: { n: '6', w: '6', s: '4', e: '4', nw: '8', ne: '7', sw: '7', se: '3' },
    lit: ['66666666', 'yyyyyyyy'], shade: ['44444444', 'xxxxxxxx'],
    bottom: 'x',
  },
  // B: riveted iron frame (FMS language): industrial-iron ring with a brass rivet every 8 units and at the corners.
  b_riveted_iron: {
    title: 'B · Moldura de ferro rebitada',
    ring: { n: 'W', w: 'W', s: 'q', e: 'q', nw: '7', ne: '6', sw: '6', se: '5' },
    rivetEvery: 8,
    lit: ['vvvvvvvv', 'pppppppp'], shade: ['qqqqqqqq', 'oooooooo'],
    bottom: 'o',
  },
  // C: thin dark bezel (glass cockpit): the ring is the lens edge itself, a brass corner pip only.
  c_dark_bezel: {
    title: 'C · Bezel escuro fino',
    ring: { n: 'O', w: 'O', s: 'L', e: 'L', nw: '5', ne: '4', sw: '4', se: '3' },
    lit: ['OOOOOOOO', 'yyyyyyyy'], shade: ['LLLLLLLL', 'xxxxxxxx'],
    bottom: 'x',
  },
};
export const CHOSEN = 'a_brass_rim';

/** The 32x32 eicas_frame atlas of a direction ('#RRGGBB' grid). */
export function frameAtlas(id = CHOSEN) {
  const d = DIRECTIONS[id], r = d.ring;
  const img = canvas(32, 32, 'w');
  const rivet = i => d.rivetEvery && (i % d.rivetEvery) === 3;
  const top = [];
  for (let y = 0; y < 10; y++) {
    let row = '';
    for (let x = 0; x < 10; x++) {
      if (y === 0 && x === 0) row += r.nw;
      else if (y === 0 && x === 9) row += r.ne;
      else if (y === 9 && x === 0) row += r.sw;
      else if (y === 9 && x === 9) row += r.se;
      else if (y === 0) row += rivet(x - 1) ? r.nw : r.n;
      else if (y === 9) row += rivet(x - 1) ? r.sw : r.s;
      else if (x === 0) row += rivet(y - 1) ? r.nw : r.w;
      else if (x === 9) row += rivet(y - 1) ? r.ne : r.e;
      else row += LENS_GLINT[y - 1][x - 1];
    }
    top.push(row);
  }
  blit(img, checkMap('top', top, 10, 10), 0, 0);
  blit(img, checkMap('lens', LENS_PLAIN, 8, 8), 10, 8);
  blit(img, checkMap('bottom', Array(8).fill(d.bottom.repeat(8)), 8, 8), 10, 0);
  blit(img, checkMap('side lit', d.lit, 8, 2), 0, 10);
  blit(img, checkMap('side shade', d.shade, 8, 2), 0, 12);
  return img;
}

// --- Geometry ---------------------------------------------------------------------------------------------------
// A face: { side, from: [x,y,z], to: [x,y,z], uv: [u0, v0, u1, v1] } in carcass-local units (0..cx, 0..2, 0..cz),
// atlas pixels for uv. Flat faces of a box, axis-aligned; uv runs like Minecraft's element faces (north / south:
// u along x, v down y; up: u along x, v along z).

/** Splits [a, b) into chunks of at most TILE. */
const chunks = (a, b) => { const out = []; for (let s = a; s < b; s += TILE) out.push([s, Math.min(b, s + TILE)]); return out; };

/** The lone 1x1 tile: one cube 4x4x2 at [6,0,6] -> [10,2,10]; the top is the lens (glint tile cropped to 4x4). */
export function tileFaces() {
  const [lu, lv] = UV.top, [su, sv] = UV.sideLit, [tu, tv] = UV.sideShade, [bu, bv] = UV.bottom;
  return {
    up: [lu + 1, lv + 1, lu + 5, lv + 5],
    north: [su + 4, sv, su, sv + 2], west: [su, sv, su + 4, sv + 2], // north mirrored: lit end stays north-west
    south: [tu, tv, tu + 4, tv + 2], east: [tu + 4, tv, tu, tv + 2],
    down: [bu, bv, bu + 4, bv + 4],
  };
}

/** The fused carcass of a w x h cell screen (w, h >= 1, not both 1). */
export function fusedFaces(w, h) {
  const cx = carcass(w), cz = carcass(h), out = [];
  const [ru, rv] = UV.top;
  const add = (side, from, to, uv) => out.push({ side, from, to, uv });
  // Top (y 2): corners, edges, lens.
  add('up', [0, 2, 0], [1, 2, 1], [ru, rv, ru + 1, rv + 1]);
  add('up', [cx - 1, 2, 0], [cx, 2, 1], [ru + 9, rv, ru + 10, rv + 1]);
  add('up', [0, 2, cz - 1], [1, 2, cz], [ru, rv + 9, ru + 1, rv + 10]);
  add('up', [cx - 1, 2, cz - 1], [cx, 2, cz], [ru + 9, rv + 9, ru + 10, rv + 10]);
  for (const [a, b] of chunks(1, cx - 1)) {
    add('up', [a, 2, 0], [b, 2, 1], [ru + 1, rv, ru + 1 + b - a, rv + 1]);
    add('up', [a, 2, cz - 1], [b, 2, cz], [ru + 1, rv + 9, ru + 1 + b - a, rv + 10]);
  }
  for (const [a, b] of chunks(1, cz - 1)) {
    add('up', [0, 2, a], [1, 2, b], [ru, rv + 1, ru + 1, rv + 1 + b - a]);
    add('up', [cx - 1, 2, a], [cx, 2, b], [ru + 9, rv + 1, ru + 10, rv + 1 + b - a]);
  }
  const [pu, pv] = UV.lens;
  for (const [x0, x1] of chunks(1, cx - 1)) for (const [z0, z1] of chunks(1, cz - 1)) {
    const first = x0 === 1 && z0 === 1;
    const [u, v] = first ? [ru + 1, rv + 1] : [pu, pv];
    add('up', [x0, 2, z0], [x1, 2, z1], [u, v, u + x1 - x0, v + z1 - z0]);
  }
  // Sides (2 high) and bottom.
  const [su, sv] = UV.sideLit, [tu, tv] = UV.sideShade, [bu, bv] = UV.bottom;
  for (const [a, b] of chunks(0, cx)) {
    add('north', [a, 0, 0], [b, 2, 0], [su + b - a, sv, su, sv + 2]);
    add('south', [a, 0, cz], [b, 2, cz], [tu, tv, tu + b - a, tv + 2]);
  }
  for (const [a, b] of chunks(0, cz)) {
    add('west', [0, 0, a], [0, 2, b], [su, sv, su + b - a, sv + 2]);
    add('east', [cx, 0, a], [cx, 2, b], [tu + b - a, tv, tu, tv + 2]);
  }
  for (const [x0, x1] of chunks(0, cx)) for (const [z0, z1] of chunks(0, cz)) {
    add('down', [x0, 0, z0], [x1, 0, z1], [bu, bv, bu + x1 - x0, bv + z1 - z0]);
  }
  return out;
}

/** Lens rectangle (x0, z0, x1, z1) in carcass-local units: where the renderer draws the display. */
export const lensRect = (w, h) => (w === 1 && h === 1 ? [0, 0, 4, 4] : [1, 1, carcass(w) - 1, carcass(h) - 1]);
