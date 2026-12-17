// Visual study of the EICAS Screen Tile (docs/eicas-plan.md §11): three directions for the fused carcass, seen as
// the lone 1x1 tile, a 3x2 screen and a 6x4 screen across four joined floor tables, beside the Navigation Display and
// the Attitude Indicator. The lens carries a rough mock of the display (panels, arcs, bars, CAS lines without text:
// the widget style itself is studied on the real EicasDisplayLayout, see ../README.md). Nothing here is exported.
//   node blockbench/eicas-screen-tile/proposals/build-proposals.mjs
import { writeFileSync, mkdirSync } from 'node:fs';
import { png } from '../../_tools/bbtools.mjs';
import { modelQuads, FACE, render, toPng } from '../../_tools/render-scene.mjs';
import { DIRECTIONS, frameAtlas, fusedFaces, tileFaces, carcass, inset, lensRect } from '../frame.mjs';

const HERE = new URL('./', import.meta.url);
const OUT = new URL('renders/', HERE);
mkdirSync(OUT, { recursive: true });
const SURFACE = 4 / 16, CELL = 16 / 3;

const toTex = img => {
  const h = img.length, w = img[0].length, data = new Uint8ClampedArray(w * h * 4);
  img.forEach((row, y) => row.forEach((hex, x) => {
    data.set([1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16)).concat(hex.length === 9 ? parseInt(hex.slice(7, 9), 16) : 255), (y * w + x) * 4);
  }));
  return { width: w, height: h, data };
};

// --- Mock display (12 DP per unit, the altimeter 1x1 density) -----------------------------------------------------
const DP = 12;
const C = { day: [159, 176, 232], night: [70, 76, 95], panel: [32, 35, 42], bezel: [19, 22, 29], cream: [246, 237, 216],
  brass: [228, 183, 99], amber: [255, 191, 64], red: [220, 40, 30], rule: [40, 44, 55] };
function mockDisplay(lw, lh, slotsW, slotsH, widgets, night) {
  const W = Math.round(lw * DP), H = Math.round(lh * DP), data = new Uint8ClampedArray(W * H * 4);
  const set = (x, y, c) => { if (x >= 0 && y >= 0 && x < W && y < H) data.set([...c, 255], (y * W + x) * 4); };
  const rect = (x0, y0, x1, y1, c) => { for (let y = Math.round(y0); y < Math.round(y1); y++) for (let x = Math.round(x0); x < Math.round(x1); x++) set(x, y, c); };
  rect(0, 0, W, H, C.bezel);
  rect(DP / 12, DP / 12, W - DP / 12, H - DP / 12, night ? C.night : C.day);
  const sw = W / slotsW, sh = H / slotsH, g = Math.max(1, Math.round(DP / 12));
  for (const wd of widgets) {
    const x0 = wd.x * sw + g, y0 = wd.y * sh + g, x1 = (wd.x + wd.w) * sw - g, y1 = (wd.y + wd.h) * sh - g;
    rect(x0, y0, x1, y1, C.bezel); rect(x0 + g, y0 + g, x1 - g, y1 - g, C.panel);
    const iw = x1 - x0 - 4 * g, ih = y1 - y0 - 4 * g, ix = x0 + 2 * g, iy = y0 + 2 * g;
    if (wd.t === 'arc') {
      const cx = ix + iw / 2, cy = iy + ih * 0.58, r = Math.min(iw, ih) * 0.42, t = Math.max(2, r * 0.16);
      for (let y = Math.floor(cy - r); y < cy + r; y++) for (let x = Math.floor(cx - r); x < cx + r; x++) {
        const d = Math.hypot(x - cx, y - cy), a = Math.atan2(y - cy, x - cx) * 180 / Math.PI; // -180..180, 0 = east
        const sweep = (a + 360 + 180 - 30) % 360; // 0 at 7:30-ish start
        if (d < r && d > r - t && sweep <= 240) set(x, y, sweep < 240 * wd.v ? (wd.c ?? C.cream) : C.rule);
      }
      const ang = (180 + 30 + 240 * wd.v) * Math.PI / 180;
      for (let s = 0; s < r - t / 2; s += 0.5) for (let k = -1; k <= 1; k++) set(Math.round(cx + Math.cos(ang) * s + k * 0.5), Math.round(cy + Math.sin(ang) * s), C.brass);
      rect(cx - iw * 0.3, y1 - 2 * g - ih * 0.22, cx + iw * 0.3, y1 - 2 * g, C.bezel); // readout box
      rect(cx - iw * 0.22, y1 - 2 * g - ih * 0.17, cx + iw * 0.18, y1 - 3 * g, C.cream);
    } else if (wd.t === 'bars') {
      const n = wd.vals.length, bw = iw / n;
      wd.vals.forEach((v, i) => {
        const bx0 = ix + i * bw + bw * 0.25, bx1 = ix + (i + 1) * bw - bw * 0.25, top = iy + ih * 0.12, bot = iy + ih * 0.82;
        rect(bx0, top, bx1, bot, C.rule);
        const col = v < 0.15 ? C.red : v < 0.3 ? C.amber : C.cream;
        if (wd.segmented) for (let s = 0; s < 10; s++) { const sy1 = bot - s * (bot - top) / 10, sy0 = sy1 - (bot - top) / 10 + g; if (s / 10 < v) rect(bx0, sy0, bx1, sy1, col); }
        else rect(bx0, bot - (bot - top) * v, bx1, bot, col);
        rect(bx0, bot + g * 2, bx1, iy + ih, C.cream); // label stub
      });
    } else if (wd.t === 'cas') {
      const lines = wd.lines, lh = Math.min(ih / lines.length, DP * 0.9);
      lines.forEach((c, i) => {
        const ly = iy + i * lh + lh * 0.2, len = iw * (0.45 + 0.1 * (i % 3));
        if (i === 0) { rect(ix, ly - lh * 0.1, ix + len + 2 * g, ly + lh * 0.7, c); rect(ix + g, ly + lh * 0.1, ix + len, ly + lh * 0.45, C.panel); }
        else rect(ix + g, ly + lh * 0.1, ix + len, ly + lh * 0.45, c);
      });
    } else if (wd.t === 'readout') {
      rect(ix, iy + ih * 0.1, ix + iw * 0.5, iy + ih * 0.35, C.cream);
      rect(ix + iw * 0.2, iy + ih * 0.5, ix + iw, iy + ih * 0.9, wd.c ?? C.cream);
    } else if (wd.t === 'tabs') {
      wd.n.forEach((active, i) => rect(ix + i * iw / wd.n.length + g, iy, ix + (i + 1) * iw / wd.n.length - g, iy + ih, active ? C.brass : C.rule));
    }
  }
  return { width: W, height: H, data };
}

const LAYOUTS = {
  1: { slots: [2, 2], widgets: [{ t: 'readout', x: 0, y: 0, w: 1, h: 1 }, { t: 'readout', x: 1, y: 0, w: 1, h: 1 },
    { t: 'readout', x: 0, y: 1, w: 1, h: 1, c: C.amber }, { t: 'readout', x: 1, y: 1, w: 1, h: 1 }] },
  '3x2': { slots: [6, 4], widgets: [{ t: 'arc', x: 0, y: 0, w: 2, h: 2, v: 0.72 }, { t: 'arc', x: 2, y: 0, w: 2, h: 2, v: 0.68 },
    { t: 'cas', x: 4, y: 0, w: 2, h: 4, lines: [C.amber, C.amber, C.cream] },
    { t: 'bars', x: 0, y: 2, w: 4, h: 2, vals: [0.8, 0.62, 0.22, 0.7] }] },
  '6x4': { slots: [12, 8], widgets: [{ t: 'tabs', x: 0, y: 0, w: 12, h: 1, n: [true, false, false] },
    ...[0, 3, 6, 9].map((x, i) => ({ t: 'arc', x, y: 1, w: 3, h: 3, v: [0.74, 0.71, 0.9, 0.73][i], c: i === 2 ? C.amber : undefined })),
    { t: 'bars', x: 0, y: 4, w: 6, h: 4, vals: [0.85, 0.6, 0.12, 0.66, 0.5], segmented: false },
    { t: 'cas', x: 6, y: 4, w: 6, h: 4, lines: [C.red, C.amber, C.amber, C.cream] }] },
};

// --- Scene ------------------------------------------------------------------------------------------------------
// A screen of w x h cells whose top-left cell is (col, row) of a panel of joined tables (panel units: blocks).
function screenQuads(dir, col, row, w, h, layout, night) {
  const atlas = toTex(frameAtlas(dir));
  const cx = carcass(w), cz = carcass(h);
  const ox = col * CELL + inset(w), oz = row * CELL + inset(h); // carcass origin in model units of the panel
  const quads = [];
  const put = (side, from, to, uv) => {
    const corners = FACE[side](from, to).map(([x, y, z]) => [(ox + x) / 16, SURFACE + y / 16, (oz + z) / 16]);
    const [u0, v0, u1, v1] = uv.map(v => v / 32);
    quads.push({ corners, uvs: [[u0, v0], [u1, v0], [u1, v1], [u0, v1]], texture: atlas });
  };
  if (w === 1 && h === 1) {
    const f = tileFaces();
    for (const [side, uv] of Object.entries(f)) put(side, [0, 0, 0], [4, 2, 4], uv);
  } else for (const f of fusedFaces(w, h)) put(f.side, f.from, f.to, f.uv);
  const [lx0, lz0, lx1, lz1] = lensRect(w, h);
  const tex = mockDisplay(lx1 - lx0, lz1 - lz0, layout.slots[0], layout.slots[1], layout.widgets, night);
  const y = SURFACE + 2.02 / 16;
  quads.push({ corners: [[lx0, lz0], [lx1, lz0], [lx1, lz1], [lx0, lz1]].map(([x, z]) => [(ox + x) / 16, y, (oz + z) / 16]),
    uvs: [[0, 0], [1, 0], [1, 1], [0, 1]], texture: tex, glow: 1 });
  return quads;
}
const module = (model, col, row, span) => modelQuads({ model, offset: [(col + span / 2) * CELL / 16 - 0.5, SURFACE, (row + span / 2) * CELL / 16 - 0.5] });
const tables = (bw, bh) => Array.from({ length: bw * bh }, (_, i) => modelQuads({ model: 'modular_table_base', at: [i % bw, 0, Math.floor(i / bw)] })).flat();

const save = (name, quads, view) => {
  writeFileSync(new URL(name, OUT), toPng(render(quads, { yaw: 180, pitch: 55, ...view })));
  console.log(`Wrote proposals/renders/${name}`);
};
for (const dir of Object.keys(DIRECTIONS)) {
  writeFileSync(new URL(`${dir}_atlas.png`, OUT), png(frameAtlas(dir)));
  for (const night of [false, true]) {
    const tag = night ? '_night' : '';
    // One table: a 3x2 screen over two 1x1 tiles and an amber lamp.
    save(`${dir}_3x2${tag}.png`, [
      ...tables(1, 1),
      ...screenQuads(dir, 0, 0, 3, 2, LAYOUTS['3x2'], night),
      ...screenQuads(dir, 0, 2, 1, 1, LAYOUTS[1], night),
      ...screenQuads(dir, 1, 2, 1, 1, LAYOUTS[1], night),
      ...module('lamp_module_1x1_amber_on', 2, 2, 1),
    ], { scale: 640 });
    // Four tables: a 6x4 screen with the Navigation Display and Attitude Indicator 2x2 below it.
    save(`${dir}_6x4${tag}.png`, [
      ...tables(2, 2),
      ...screenQuads(dir, 0, 0, 6, 4, LAYOUTS['6x4'], night),
      ...module('navigation_display_wall', 0, 4, 2),
      ...module('attitude_indicator_wall', 2, 4, 2),
      ...screenQuads(dir, 4, 4, 1, 1, LAYOUTS[1], night),
      ...screenQuads(dir, 5, 4, 1, 1, LAYOUTS[1], night),
      ...module('lamp_module_1x1_off', 4, 5, 1),
      ...module('lamp_module_1x1_on', 5, 5, 1),
    ], { scale: 320 });
  }
  // Close-up of a corner: the rim and the side band at 1 texel = 1 unit.
  save(`${dir}_corner.png`, screenQuads(dir, 0, 0, 2, 2, { slots: [4, 4], widgets: [] }, false), { yaw: 200, pitch: 30, scale: 2400 });
}
