// Material FINISH variants of the table modules (guide §9.6, contract docs/module-variants.md).
// A finish keeps the geometry and the functional piece (redstone, amber, parchment, dark lens, glass,
// filament, lever paddle, knob) and repaints only the housing and its rim. The textures are derived
// from the module's exported default PNG by a fixed rule (no noise): dark-metal or painted-iron housing
// pixels are mapped tone for tone onto the finish ramp, rims are repainted by position (light top-left,
// darkest bottom-right corner), and large flat faces get a casing core of wood planks.
// Every colour comes from PALETTE (guide §5) or the two andesite and iron tones the .gpl lists beside it.
import { readFileSync, writeFileSync, mkdirSync, existsSync } from 'node:fs';
import assert from 'node:assert/strict';
import { NS, PALETTE, png, pixels } from './bbtools.mjs';
import { modelQuads, cubeQuads, render } from './render-scene.mjs';

const ROOT = new URL('../../', import.meta.url);
export const ASSETS = new URL(`src/main/resources/assets/${NS}/`, ROOT);
const col = key => (key.startsWith('#') ? key : PALETTE[key]).toUpperCase();

// --- Finishes -------------------------------------------------------------------------------
// body:   dark-metal carcass of the small modules (z light -> w dark) onto the finish ramp.
// rim:    the 1 px rim by position: hi (top row, left column), mid (the two transition corners),
//         lo (bottom row, right column), dark (bottom-right corner).
// iron:   painted-iron carcass of the FMS / Attitude Indicator onto the finish ramp.
// accent: the brass accents of the painted-iron modules (lens lip, rivets, visor).
// inner:  the bright inner line of a casing frame (brass casing / andesite casing motif), hi and lo.
export const FINISHES = {
  brass: {
    number: 1,
    body: { z: '6', y: '5', x: '3', w: '2' },
    // QA beta 6: dark-brass outline (guide §9.6), the inverse of the default's bright brass rim on dark metal; a
    // #CEA05A rim on a brass body merged with brass functional parts (FMS bezel) and read as the default rim.
    rim: { hi: '3', mid: '2', lo: '2', dark: '1' },
    // QA beta 6: one step darker than the first cut (was n 2, o 3 .. W 7; n stays 2: #592424 at the base read as
    // redstone), and the 6-tone rivets go to 8, so the polished accents (lens lip, rivets,
    // visor: 7-8) stay brighter than the carcass; at W 7 the rivets vanished and the lip merged with the body.
    iron: { n: '2', o: '2', '#444444': '3', '#494848': '3', p: '3', q: '4', v: '5', W: '6' },
    accent: { 8: '8', 7: '8', 6: '8', 5: '7', 4: '3', 3: '2', 2: '2', 1: '1' },
    inner: { hi: '7', lo: '5' },
    wood: 'dark',
    casing: 'create:block/brass_casing',
  },
  andesite: {
    number: 2,
    body: { z: 'E', y: '#8F9691', x: 'D', w: 'C' },
    rim: { hi: 'F', mid: 'E', lo: 'B', dark: 'A' },
    iron: { n: 'A', o: 'B', '#444444': 'B', '#494848': '#686C68', p: 'C', q: 'D', v: '#8F9691', W: 'E' },
    accent: { 8: 'F', 7: 'F', 6: 'F', 5: 'E', 4: '#8F9691', 3: 'B', 2: 'A', 1: 'A' },
    inner: { hi: 'F', lo: 'D' },
    wood: 'medium',
    casing: 'create:block/andesite_casing',
  },
  industrial: {
    number: 3,
    body: { z: 'W', y: 'v', x: 'q', w: 'p' },
    rim: { hi: 'W', mid: 'q', lo: 'o', dark: 'n' },
    rivet: 'W',
    casing: 'create:block/industrial_iron_block',
  },
};

const DARK_METAL = ['w', 'x', 'y', 'z'];
const IRON = ['n', 'o', '#444444', '#494848', 'p', 'q', 'v', 'W'];
const BRASS = ['1', '2', '3', '4', '5', '6', '7', '8'];
const mapOf = (sources, table) => new Map(sources.filter(k => k in table).map(k => [col(k), col(table[k])]));

// --- Images ('#RRGGBB' or '#RRGGBBAA' grids, as bbtools.png() takes) -------------------------
export function readTexture(name) {
  const bytes = readFileSync(new URL(`textures/block/${name}.png`, ASSETS));
  const width = bytes.readUInt32BE(16), height = bytes.readUInt32BE(20), flat = pixels(bytes);
  const hex = v => v.toString(16).padStart(2, '0').toUpperCase();
  return Array.from({ length: height }, (_, y) => Array.from({ length: width }, (_, x) => {
    const [r, g, b, a] = flat[y * width + x].split(',').map(Number);
    return `#${hex(r)}${hex(g)}${hex(b)}${a === 255 ? '' : hex(a)}`;
  }));
}
export function writeTexture(finish, name, img) {
  const url = new URL(`textures/block/variants/${finish}/${name}.png`, ASSETS);
  mkdirSync(new URL('./', url), { recursive: true });
  writeFileSync(url, png(img));
  return `${NS}:block/variants/${finish}/${name}`;
}
const inside = (img, x, y) => y >= 0 && y < img.length && x >= 0 && x < img[0].length;
const each = (rect, fn) => { const [x0, y0, w, h] = rect; for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) fn(x, y); };

/** Maps the dark-metal pixels of the rects onto the finish body ramp; any other colour is kept. */
export function body(img, finish, rects) {
  const map = mapOf(DARK_METAL, FINISHES[finish].body);
  for (const rect of rects) each(rect, (x, y) => { if (map.has(img[y][x])) img[y][x] = map.get(img[y][x]); });
}
/** Maps painted-iron and brass-accent pixels onto the finish, except inside the keep rects. */
export function iron(img, finish, keep = []) {
  const map = new Map([...mapOf(IRON, FINISHES[finish].iron), ...mapOf(BRASS, FINISHES[finish].accent)]);
  const kept = (x, y) => keep.some(([x0, y0, w, h]) => x >= x0 && x < x0 + w && y >= y0 && y < y0 + h);
  img.forEach((row, y) => row.forEach((c, x) => { if (!kept(x, y) && map.has(c)) row[x] = map.get(c); }));
}
/** Role of a rim pixel by its position on a w x h ring. */
function rimRole(i, j, w, h) {
  const right = i === w - 1, bottom = j === h - 1;
  if (right && bottom) return 'dark';
  if ((right && j === 0) || (bottom && i === 0)) return 'mid';
  if (right || bottom) return 'lo';
  return 'hi';
}
/** Repaints the 1 px brass ring of a rect (only pixels that are brass in the default: redstone stays). */
export function ring(img, finish, rect) {
  const brass = new Set(BRASS.map(col)), tones = FINISHES[finish].rim;
  const [x0, y0, w, h] = rect;
  each(rect, (x, y) => {
    const i = x - x0, j = y - y0;
    if (i > 0 && j > 0 && i < w - 1 && j < h - 1) return;
    if (brass.has(img[y][x])) img[y][x] = col(tones[rimRole(i, j, w, h)]);
  });
}
/**
 * Repaints a 1 px rim row (the dial carries its rim on the top row of each side). The light part uses the
 * finish's bright inner line when it has one, so it stays above the carcass row below it.
 */
export function rimRow(img, finish, x0, y0, w) {
  const brass = new Set(BRASS.map(col)), f = FINISHES[finish];
  const tones = { ...f.rim, hi: f.inner?.hi ?? f.rim.hi };
  for (let i = 0; i < w; i++) {
    if (!brass.has(img[y0][x0 + i])) continue;
    img[y0][x0 + i] = col(tones[i === w - 1 ? 'mid' : 'hi']);
  }
}
/** 1 px rivets (industrial finish only) at the given points. */
export function rivets(img, finish, points) {
  const tone = FINISHES[finish].rivet;
  if (!tone) return;
  for (const [x, y] of points) if (inside(img, x, y)) img[y][x] = col(tone);
}
/** Paints a whole rect: outer rim, bright inner line, wood core (the Create casing motif). */
export function casingPanel(img, finish, rect) {
  const f = FINISHES[finish];
  const [x0, y0, w, h] = rect;
  each(rect, (x, y) => { img[y][x] = col(f.rim[rimRole(x - x0, y - y0, w, h)]); });
  if (w < 5 || h < 5) return;
  each([x0 + 1, y0 + 1, w - 2, h - 2], (x, y) => {
    const i = x - x0 - 1, j = y - y0 - 1, lo = i === w - 3 || j === h - 3;
    img[y][x] = col(lo ? f.inner.lo : f.inner.hi);
  });
  wood(img, finish, [x0 + 2, y0 + 2, w - 4, h - 4]);
}
/**
 * Wood core: horizontal planks of dark wood (brass casing) or vertical planks of medium wood (andesite
 * casing), 2 px boards and a 1 px seam, grain by a fixed rule; the row under the frame is in shadow.
 */
export function wood(img, finish, rect) {
  const kind = FINISHES[finish].wood;
  if (!kind) return;
  const [x0, y0] = rect;
  each(rect, (x, y) => {
    const i = x - x0, j = y - y0;
    let key;
    if (kind === 'dark') {
      const k = j % 3;
      key = j === 0 ? 'b' : k === 2 ? 'a' : k === 0 ? ((i + j) % 4 === 1 ? 'f' : 'e') : ((2 * i + j) % 5 === 0 ? 'c' : 'd');
    } else {
      const k = i % 3;
      key = j === 0 ? 'h' : k === 2 ? 'g' : k === 0 ? ((i + j) % 4 === 1 ? 'm' : 'l') : ((2 * j + i) % 5 === 0 ? 'j' : 'k');
    }
    img[y][x] = col(key);
  });
}
/** Solid fill (unused atlas space). */
export function fill(img, key) { img.forEach(row => row.fill(col(key))); }
export const blank = (w, h, key) => Array.from({ length: h }, () => Array(w).fill(col(key)));

// --- Models ---------------------------------------------------------------------------------
export function readModel(name) {
  return JSON.parse(readFileSync(new URL(`models/block/${name}.json`, ASSETS), 'utf8'));
}
/**
 * Writes models/block/variants/<finish>/<name>.json as a child of the default model that only swaps
 * textures (same geometry). render_type is repeated so the child never depends on inheritance.
 */
export function childModel(finish, name, textures) {
  const parent = readModel(name);
  for (const key of Object.keys(textures)) assert.ok(key in parent.textures, `${name}: texture #${key} exists`);
  const json = { parent: `${NS}:block/${name}` };
  if (parent.render_type) json.render_type = parent.render_type;
  json.textures = textures;
  const url = new URL(`models/block/variants/${finish}/${name}.json`, ASSETS);
  mkdirSync(new URL('./', url), { recursive: true });
  writeFileSync(url, `${JSON.stringify(json, null, 2)}\n`);
}
/** Resolves a (variant) model with its parent chain, for render-scene's modelQuads({ json }). */
export function resolveModel(path) {
  const model = JSON.parse(readFileSync(new URL(`models/${path}.json`, ASSETS), 'utf8'));
  if (!model.parent || !model.parent.startsWith(`${NS}:`)) return model;
  const parent = resolveModel(model.parent.slice(NS.length + 1));
  return { ...parent, ...model, elements: model.elements ?? parent.elements,
    textures: { ...parent.textures, ...model.textures } };
}
export const modelPath = (finish, name) => (finish === 'default' ? `block/${name}` : `block/variants/${finish}/${name}`);

/** Asserts every pixel of the finish textures is opaque and on the .gpl palette (guide §5). */
const GPL = new Set(readFileSync(new URL('blockbench/_palette/create-aeronautics.gpl', ROOT), 'utf8').split('\n')
  .map(l => l.trim().match(/^(\d+)\s+(\d+)\s+(\d+)/)).filter(Boolean)
  .map(m => `#${m.slice(1, 4).map(v => (+v).toString(16).padStart(2, '0')).join('').toUpperCase()}`));
export function checkPalette(name, img, allowAlpha = false) {
  img.forEach((row, y) => row.forEach((c, x) => {
    if (allowAlpha && c.length === 9) return;
    assert.equal(c.length, 7, `${name} (${x},${y}) must be opaque`);
    assert.ok(GPL.has(c) || Object.values(PALETTE).map(v => v.toUpperCase()).includes(c), `${name} (${x},${y}) ${c} off palette`);
  }));
}

// --- Preview sheet --------------------------------------------------------------------------
/**
 * One column per finish: the module parts close up (about 1 block away), and below them the same parts on
 * the table with the finish's Create casing behind it (about 2-3 blocks away). Columns: default, then the
 * finishes. scene(finish) returns [{ model, cell: [x, z], span?, glow? }] in table cells (3 x 3).
 */
export function previewSheet(url, finishes, scene, { close = 640, far = 160 } = {}) {
  const SURFACE = 4 / 16;
  const quadsFor = (finish, withCasing) => {
    const quads = withCasing ? [...modelQuads({ model: 'modular_table_base' })] : [];
    const casing = finish === 'default' ? 'create:block/industrial_iron_block' : FINISHES[finish].casing;
    if (withCasing) quads.push(...cubeQuads([-1, 0, -1], casing));
    for (const part of scene(finish)) {
      const [cx, cz] = part.cell, [sx, sz] = part.span ?? [1, 1];
      quads.push(...modelQuads({ json: resolveModel(modelPath(finish, part.model)), glow: part.glow ?? 0,
        offset: [(cx + sx / 2) / 3 - 0.5, SURFACE, (cz + sz / 2) / 3 - 0.5] }));
    }
    return quads;
  };
  const tiles = finishes.map(f => ({ near: render(quadsFor(f, false), { scale: close }),
    far: render(quadsFor(f, true), { scale: far }) }));
  const gap = 8, bg = '#1E1E22FF';
  const width = tiles.reduce((s, t) => s + Math.max(t.near[0].length, t.far[0].length) + gap, gap);
  const nearH = Math.max(...tiles.map(t => t.near.length));
  const height = gap * 3 + nearH + Math.max(...tiles.map(t => t.far.length));
  const out = Array.from({ length: height }, () => Array(width).fill(bg));
  const paste = (img, ox, oy) => img.forEach((row, y) => row.forEach((c, x) => {
    if (c.length === 9 && c.endsWith('00')) return;
    out[oy + y][ox + x] = c.length === 9 ? c : `${c}FF`;
  }));
  let ox = gap;
  for (const t of tiles) {
    const w = Math.max(t.near[0].length, t.far[0].length);
    paste(t.near, ox, gap);
    paste(t.far, ox + ((w - t.far[0].length) >> 1), gap * 2 + nearH);
    ox += w + gap;
  }
  writeFileSync(url, png(out));
}
export const exists = path => existsSync(new URL(path, ASSETS));
