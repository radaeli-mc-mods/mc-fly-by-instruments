// Beta-6 visual QA sheets (flat-lit documentation renders, not the game): docs/gallery/beta6-qa/.
// One sheet per table module, one column per variant (default, the finishes, then the shape), three rows:
//   1. close-up (about 0.5-1 block): the module alone in its states (off/on, lever, knob travel, cap pressed);
//   2. floor table (about 2 blocks): the module in its states on a modular table, with the finish's Create
//      casing behind it (default: industrial iron block), seen from the pilot's side (south-west);
//   3. wall table (about 2 blocks): the same table facing north on a wall, seen by a pilot standing north of it.
// Holder and copycat sheets compose the fresh renders of their own render-preview.mjs.
//   node blockbench/_tools/qa-beta6.mjs
import { existsSync, readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { modelQuads, cubeQuads, render, texture } from './render-scene.mjs';
import { resolveModel, FINISHES } from './finish-tools.mjs';
import { NS, png, pixels } from './bbtools.mjs';

const ROOT = new URL('../../', import.meta.url);
const ASSETS = new URL(`src/main/resources/assets/${NS}/`, ROOT);
const OUT = new URL('docs/gallery/beta6-qa/', ROOT);
mkdirSync(OUT, { recursive: true });

// --- module parts ----------------------------------------------------------------------------------------------------
/** Model json of a part for a variant, falling back to the default like ModuleVariantModels does. */
function part(variant, name) {
  const path = variant === 'default' ? `block/${name}` : `block/variants/${variant}/${name}`;
  return resolveModel(existsSync(new URL(`models/${path}.json`, ASSETS)) ? path : `block/${name}`);
}
const rotY = (p, deg, o = [8, 0, 8]) => {
  const r = deg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), x = p[0] - o[0], z = p[2] - o[2];
  return [x * c + z * s + o[0], p[1], -x * s + z * c + o[2]];
};
const rotX = (p, deg, o) => {
  const r = deg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r), y = p[1] - o[1], z = p[2] - o[2];
  return [p[0], y * c - z * s + o[1], y * s + z * c + o[2]];
};
// Sprite-aware lookup: glowing faces are the ones whose sprite file name says so (as LampModuleRenderer classifies).
const lookup = id => { const t = texture(id); return t ? { ...t, id } : null; };

/**
 * Quads of one module part in model units of the table (module origin (8,0,8) at `centre`), with an optional
 * pose: { tiltX: degrees about (8,2,8), turnY: degrees about (8,·,8), lift: units, turn: module quarter turn }.
 */
function partQuads(variant, name, { tiltX = 0, turnY = 0, lift = 0, glowSprites = null, glow = 0 } = {}) {
  const quads = modelQuads({ json: part(variant, name), lookup });
  for (const q of quads) {
    q.corners = q.corners.map(p => {
      let u = p.map(v => v * 16);
      if (tiltX) u = rotX(u, tiltX, [8, 2, 8]);
      if (turnY) u = rotY(u, turnY);
      u[1] += lift;
      return u;
    });
    if (glow || (glowSprites && q.texture && glowSprites.test(q.texture.id))) q.glow = 1;
  }
  return quads;
}
const solid = hex => ({ width: 1, height: 1, data: new Uint8ClampedArray([...[1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16)), 255]) });
/** A flat full-bright quad in model units (renderer-drawn needle or bar). */
const flat = (pts, colour) => ({ corners: pts, uvs: [[0, 0], [1, 0], [1, 1], [0, 1]], texture: solid(colour), glow: 1, twoSided: true });
function needle(ratio, colour) {
  // GaugeModuleRenderer NEEDLE_*: pivot (8, 9.4), radius 2.4, -65..+65 degrees, 0 = north, 0.5 wide, Y 2.02.
  const a = (-65 + 130 * ratio) * Math.PI / 180, dx = Math.sin(a), dz = -Math.cos(a), w = 0.25;
  const [px, pz] = [8, 9.4], [tx, tz] = [px + 2.4 * dx, pz + 2.4 * dz], [nx, nz] = [-dz * w, dx * w];
  return flat([[px - nx, 2.02, pz - nz], [tx - nx, 2.02, tz - nz], [tx + nx, 2.02, tz + nz], [px + nx, 2.02, pz + nz]], colour);
}
const bar = (ratio, colour) => flat([[4, 2.02, 7], [4 + 8 * ratio, 2.02, 7], [4 + 8 * ratio, 2.02, 9], [4, 2.02, 9]], colour);

const LAMP_GLOW = /lamp_filament_on/;
const knob = f => 135 - 270 * f; // ModularTableRenderer.turnKnob: YP(-angle), angle = -135 + 270 f
/** Each module: footprint span, variants in picker order, and its states (each a list of part quads). */
const MODULES = {
  lamp: { span: [1, 1], variants: ['default', 'brass', 'andesite', 'industrial', 'jewel'], states: v => [
    partQuads(v, 'lamp_module_1x1_off'),
    partQuads(v, 'lamp_module_1x1_on', { glowSprites: LAMP_GLOW }),
    partQuads(v, 'lamp_module_1x1_amber_on', { glowSprites: LAMP_GLOW }),
  ] },
  lamp_2x1: { span: [2, 1], variants: ['default', 'brass', 'andesite', 'industrial', 'annunciator'], states: v => [
    partQuads(v, 'lamp_module_2x1_off'),
    partQuads(v, 'lamp_module_2x1_on', { glowSprites: LAMP_GLOW }),
  ] },
  buzzer: { span: [1, 1], variants: ['default', 'brass', 'andesite', 'industrial', 'horn'], states: v => [
    partQuads(v, 'buzzer_module_1x1'),
  ] },
  switch: { span: [1, 1], variants: ['default', 'brass', 'andesite', 'industrial', 'guarded'], states: v => [
    [...partQuads(v, 'switch_module_1x1_off'), ...partQuads(v, 'switch_module_1x1_lever', { tiltX: 28 })],
    [...partQuads(v, 'switch_module_1x1_on'), ...partQuads(v, 'switch_module_1x1_indicator', { glow: 1 }),
      ...partQuads(v, 'switch_module_1x1_lever', { tiltX: -28 })],
  ] },
  button: { span: [1, 1], variants: ['default', 'brass', 'andesite', 'industrial', 'mushroom'], states: v => [
    [...partQuads(v, 'button_module_1x1_housing'), ...partQuads(v, 'button_module_1x1_cap_off')],
    [...partQuads(v, 'button_module_1x1_housing'), ...partQuads(v, 'button_module_1x1_cap_on', { lift: -1 })],
  ] },
  dial: { span: [1, 1], variants: ['default', 'brass', 'andesite', 'industrial', 'chicken_head'], states: v => [0, 0.5, 1]
    .map(f => [...partQuads(v, 'dial_module_1x1_housing'), ...partQuads(v, 'dial_module_1x1_knob', { turnY: knob(f) })]) },
  gauge: { span: [2, 1], variants: ['default', 'brass', 'andesite', 'industrial', 'needle'], states: v => [0.3, 0.8]
    .map(r => [...partQuads(v, 'gauge_module_2x1'), v === 'needle' ? needle(r, '#2B2B2B') : bar(r, '#E4B763')]) },
  fms: { span: [2, 3], variants: ['default', 'brass', 'andesite'], states: v => [partQuads(v, 'fms_module_2x3')] },
  attitude_indicator: { span: [2, 2], variants: ['default', 'brass', 'andesite'], wall: 'attitude_indicator_wall',
    states: v => [partQuads(v, 'attitude_indicator_desk')] },
  attitude_indicator_3x3: { span: [3, 3], variants: ['default', 'brass', 'andesite'], wall: 'attitude_indicator_3x3_wall',
    states: v => [partQuads(v, 'attitude_indicator_3x3_desk')] },
};

// --- placement --------------------------------------------------------------------------------------------------------
/** Moves model-unit quads (module frame) onto a table: cell offset, module turn, table orientation, block position. */
function place(quads, { cell = [0, 0], span = [1, 1], turn = 0, wall = false, at = [0, 0, 0], shift = [0, 0, 0] }) {
  const dx = ((cell[0] + span[0] / 2) / 3 - 0.5) * 16, dz = ((cell[1] + span[1] / 2) / 3 - 0.5) * 16;
  return quads.map(q => ({ ...q, corners: q.corners.map(p => {
    let u = turn ? rotY(p, turn) : p;
    u = [u[0] + dx + shift[0] * 16, u[1] + 4 + shift[1] * 16, u[2] + dz + shift[2] * 16];
    if (wall) u = rotX(u, -90, [8, 8, 8]); // ModularTableRenderer.orient(NORTH): XP(-90)
    return [u[0] / 16 + at[0], u[1] / 16 + at[1], u[2] / 16 + at[2]];
  }) }));
}
const table = (at, wall) => modelQuads({ model: 'modular_table_base', at, ...(wall ? { x: 90 } : {}) });
const casingOf = v => (FINISHES[v]?.casing ?? 'create:block/industrial_iron_block');

/** Cells for n states of a module of `span` on a 3 x 3 table (row-major, skipping overlaps). */
function cells(span, n) {
  const out = [];
  for (let z = 0; z + span[1] <= 3 && out.length < n; z += span[1])
    for (let x = 0; x + span[0] <= 3 && out.length < n; x += span[0]) out.push([x, z]);
  return out;
}

function moduleSheet(type, spec) {
  const columns = spec.variants.map(v => {
    const states = spec.states(v);
    const big = spec.span[0] * spec.span[1] >= 4;
    // 1. close-up: states side by side along X, in module units.
    const close = states.flatMap((s, i) => s.map(q => ({ ...q, corners: q.corners.map(p => [p[0] / 16 + i * (spec.span[0] * 0.38 + 0.08), p[1] / 16, p[2] / 16]) })));
    // 2. floor table + casing; 3. wall table, desk wedges swap to the wall plate, turned 180 like attitudeTurn.
    const slots = cells(spec.span, states.length);
    const floor = [...table([0, 0, 0], false), ...cubeQuads([-1, 0, -1], casingOf(v))];
    const wall = [...table([0, 0, 0], true), ...cubeQuads([0, 0, 1], casingOf(v))];
    states.forEach((s, i) => {
      if (!slots[i]) return;
      floor.push(...place(s, { cell: slots[i], span: spec.span }));
      const wq = spec.wall ? partQuads(v, spec.wall) : s;
      wall.push(...place(wq, { cell: slots[i], span: spec.span, wall: true, turn: spec.wall ? 180 : 0 }));
    });
    return [
      render(close, { yaw: 205, pitch: 35, scale: big ? 300 : 640 }),
      render(floor, { yaw: 205, pitch: 35, scale: 176 }),
      render(wall, { yaw: 340, pitch: 15, scale: 176 }),
    ];
  });
  compose(new URL(`${type}.png`, OUT), columns, spec.variants);
}

// --- sheet composition ------------------------------------------------------------------------------------------------
const BG = '#1E1E22FF', GAP = 10;
const KEY = { default: '#2B2B2B', brass: '#E4B763', andesite: '#A8B3AB', industrial: '#676161' };
/** columns: [[img row0, img row1, ...], ...] ('#rrggbbaa' grids); a 6 px key strip on top of each column. */
function compose(url, columns, keys = []) {
  const rows = Math.max(...columns.map(c => c.length));
  const colW = columns.map(c => Math.max(...c.map(img => img[0].length)));
  const rowH = Array.from({ length: rows }, (_, r) => Math.max(...columns.map(c => (c[r] ? c[r].length : 0))));
  const width = colW.reduce((s, w) => s + w + GAP, GAP), height = rowH.reduce((s, h) => s + h + GAP, GAP + 8);
  const out = Array.from({ length: height }, () => Array(width).fill(BG));
  let ox = GAP;
  columns.forEach((c, ci) => {
    // Key strip: finish colour, or parchment for a shape variant.
    const key = keys[ci] ? (KEY[keys[ci]] ?? '#F6EDD8') : null;
    if (key) for (let y = 2; y < 6; y++) for (let x = ox; x < ox + colW[ci]; x++) out[y][x] = `${key}FF`;
    let oy = GAP + 8;
    c.forEach((img, r) => {
      const x0 = ox + ((colW[ci] - img[0].length) >> 1), y0 = oy + ((rowH[r] - img.length) >> 1);
      img.forEach((row, y) => row.forEach((p, x) => {
        if (p.length === 9 && p.endsWith('00')) return;
        out[y0 + y][x0 + x] = p.length === 9 ? p : `${p}FF`;
      }));
      oy += rowH[r] + GAP;
    });
    ox += colW[ci] + GAP;
  });
  writeFileSync(url, png(out));
  console.log(`Wrote ${url.pathname.split('/').slice(-3).join('/')} (${width} x ${height}).`);
}
/** Reads a PNG as a '#rrggbbaa' grid. */
function readPng(url) {
  const bytes = readFileSync(url), w = bytes.readUInt32BE(16), flat = pixels(bytes);
  const hex = v => (+v).toString(16).padStart(2, '0');
  return Array.from({ length: flat.length / w }, (_, y) => Array.from({ length: w }, (_, x) =>
    `#${flat[y * w + x].split(',').map(hex).join('')}`));
}

const only = process.argv.slice(2);
for (const [type, spec] of Object.entries(MODULES)) if (!only.length || only.includes(type)) moduleSheet(type, spec);

if (!only.length || only.includes('holder') || only.includes('copycat')) {
  const node = script => execFileSync(process.execPath, [new URL(script, ROOT).pathname.replace(/^\/(\w:)/, '$1')], { stdio: 'inherit' });
  if (!only.length || only.includes('holder')) {
    node('blockbench/table-holder/render-preview.mjs');
    const p = n => readPng(new URL(`blockbench/table-holder/${n}`, ROOT));
    compose(new URL('table_holder.png', OUT), [[p('preview.png'), p('preview-wall.png')],
      [p('preview-table.png'), p('preview-table-front.png')], [p('preview-cantilever.png')]]);
  }
  if (!only.length || only.includes('copycat')) {
    node('blockbench/copycat-modular-table/render-preview.mjs');
    const p = n => readPng(new URL(`blockbench/copycat-modular-table/${n}`, ROOT));
    // The empty copycat beside a normal table and a Create andesite casing, for the family read at ~2 blocks.
    const beside = render([...modelQuads({ model: 'copycat_modular_table', at: [0, 0, 0] }),
      ...modelQuads({ model: 'modular_table_base', at: [1.2, 0, 0] }), ...cubeQuads([-1.2, 0, 0], 'create:block/andesite_casing'),
      ...modelQuads({ model: 'copycat_modular_table', at: [2.4, 0, 0], x: 90 })], { yaw: 25, pitch: 30, scale: 176 });
    compose(new URL('copycat_modular_table.png', OUT), [[p('preview.png'), beside], [p('preview-materials.png'), p('preview-top.png')]]);
  }
}
