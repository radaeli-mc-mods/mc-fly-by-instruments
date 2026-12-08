// Shared pipeline of the module SHAPE variants (guide §9.6, docs/module-variants.md).
// A shape variant lives in blockbench/<module>/variants/<id>/ and exports to
//   models/block/variants/<id>/<the same model names the default module uses>.json
//   textures/block/variants/<id>/<texture>.png   (its own textures)
// Textures that are the default module's own (for instance the lamp glass and filament, whose sprite names are a
// contract with LampModuleRenderer) stay shared: the variant references aeronautics_fly_by_instruments:block/<name>
// and the exporter checks that the copy embedded in the .bbmodel is pixel-identical to the default PNG.
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { NS, RES, SIDES, pixels, texture } from './bbtools.mjs';

export const ASSETS = new URL(`../../src/main/resources/assets/${NS}/`, import.meta.url);
const AXES = { north: [0, 1], south: [0, 1], east: [2, 1], west: [2, 1], up: [0, 2], down: [0, 2] };

/** A texture owned by the variant: embedded, exported to textures/block/variants/<variant>/<name>.png. */
export function ownTexture(variant, name, source, options = {}) {
  const t = texture(name, 16, { source, ...options });
  t.folder = `block/variants/${variant}`;
  return t;
}

/** A default texture of the module, embedded byte for byte from src/main/resources (shared, never re-exported). */
export function sharedTexture(name, options = {}) {
  const t = texture(name, 16, options);
  const bytes = readFileSync(new URL(`textures/block/${name}.png`, ASSETS));
  Object.assign(t, { source: `data:image/png;base64,${bytes.toString('base64')}`, internal: true, saved: true });
  return t;
}

/**
 * Exports a saved shape-variant .bbmodel.
 * models: { modelName: { groups: [group names], swap: { fromTexture: toTexture } } }.
 * Fails on rotated cuboids, fractional coordinates, a cube that does not list its six faces or a face that is
 * not 1 texel per unit. Returns { models: { name: { cubes, textures } } }.
 */
export function exportShapeVariant({ projectUrl, variant, models, renderType = null }) {
  const project = JSON.parse(readFileSync(projectUrl, 'utf8'));
  assert.equal(project.meta.model_format, 'java_block');
  assert.equal(project.resolution.width, RES);
  const base = t => t.name.replace(/\.png$/, '');
  const own = t => (t.namespace || NS) === NS && (t.folder || 'block') === `block/variants/${variant}`;
  const ids = project.textures.map(t => `${t.namespace || NS}:${t.folder || 'block'}/${base(t)}`);
  const indexOf = name => { const i = project.textures.findIndex(t => base(t) === name); assert.ok(i >= 0, name); return i; };

  for (const t of project.textures) {
    if ((t.namespace || NS) !== NS) continue;
    assert.ok(t.source?.startsWith('data:image/png;base64,'), `${t.name} must be embedded`);
    const bytes = Buffer.from(t.source.split(',')[1], 'base64');
    if (own(t)) {
      const target = new URL(`textures/block/variants/${variant}/${base(t)}.png`, ASSETS);
      mkdirSync(new URL('./', target), { recursive: true });
      writeFileSync(target, bytes);
    } else {
      assert.equal(t.folder || 'block', 'block', `${t.name}: a texture is either the variant's own or a default one`);
      const target = new URL(`textures/block/${base(t)}.png`, ASSETS);
      assert.deepEqual(pixels(bytes), pixels(readFileSync(target)), `${t.name} differs from the default texture`);
    }
  }

  const byUuid = new Map(project.elements.map(e => [e.uuid, e]));
  const groupCubes = name => {
    const g = project.groups.find(x => x.name === name); assert.ok(g, `group ${name}`);
    const node = project.outliner.find(o => o.uuid === g.uuid); assert.ok(node, `outliner ${name}`);
    return node.children.map(uuid => byUuid.get(uuid));
  };
  const toElement = (c, used) => {
    assert.equal(c.type, 'cube');
    assert.ok(SIDES.every(side => side in c.faces), `${c.name}: all six faces listed (Blockbench cannot open it otherwise)`);
    assert.ok((c.rotation ?? [0, 0, 0]).every(v => v === 0), `${c.name}: cuboids stay unrotated`);
    for (const v of [...c.from, ...c.to]) assert.ok(Number.isInteger(v), `${c.name}: integer coordinates`);
    const size = [0, 1, 2].map(i => c.to[i] - c.from[i]);
    const faces = {};
    for (const side of SIDES) {
      const f = c.faces[side];
      if (f.texture === null || f.texture === false || f.texture === undefined) continue;
      const t = project.textures[f.texture]; assert.ok(t, `${c.name}.${side}: missing texture`);
      let [gu, gv] = AXES[side].map(a => size[a]);
      if (f.rotation === 90 || f.rotation === 270) [gu, gv] = [gv, gu];
      assert.equal(Math.abs(f.uv[2] - f.uv[0]) * t.width / t.uv_width, gu, `${c.name}.${side}: 1 texel per unit (u)`);
      assert.equal(Math.abs(f.uv[3] - f.uv[1]) * t.height / t.uv_height, gv, `${c.name}.${side}: 1 texel per unit (v)`);
      faces[side] = { uv: f.uv.map((v, i) => v * 16 / (i % 2 ? t.uv_height : t.uv_width)), texture: `#${f.texture}` };
      if (f.rotation) faces[side].rotation = f.rotation;
      used.add(f.texture);
    }
    return { name: c.name, from: c.from, to: c.to, faces };
  };

  const dir = new URL(`models/block/variants/${variant}/`, ASSETS);
  mkdirSync(dir, { recursive: true });
  const particle = project.textures.findIndex(t => t.particle);
  const report = {};
  for (const [name, { groups, swap = {} }] of Object.entries(models)) {
    for (const to of Object.values(swap)) indexOf(to);
    const used = new Set();
    const elements = groups.flatMap(groupCubes).map(c => toElement(c, used));
    const map = i => (swap[base(project.textures[i])] ? ids[indexOf(swap[base(project.textures[i])])] : ids[i]);
    const textures = { particle: map(particle >= 0 ? particle : [...used][0]) };
    for (const i of [...used].sort((a, b) => a - b)) textures[String(i)] = map(i);
    const json = { credit: 'Made with Blockbench for Aeronautics: Fly by Instruments',
      parent: 'minecraft:block/block', ambientocclusion: true, ...(renderType ? { render_type: renderType } : {}),
      textures, elements };
    writeFileSync(new URL(`${name}.json`, dir), `${JSON.stringify(json, null, 2)}\n`);
    report[name] = { cubes: elements.length, textures: Object.values(textures) };
  }
  return report;
}

// --- Previews ----------------------------------------------------------------------------------------------------

/** Reads an exported model (models/block/<path>.json). */
export const readModel = path => JSON.parse(readFileSync(new URL(`models/block/${path}.json`, ASSETS), 'utf8'));

/**
 * The model turned about one axis through `origin` (model units), as the table renderer turns moving parts:
 * the switch lever tilts about X through (8, 2, 8), the dial knob turns about Y through (8, ·, 8).
 * Documentation renders only: the rasterizer accepts any angle on an element rotation.
 */
export function turned(json, axis, angle, origin) {
  return { ...json, elements: json.elements.map(e => ({ ...e, rotation: { axis, angle, origin } })) };
}

/** Table slot offset (blocks) for a module of `width` cells at column/row, on a table facing up. */
export const slot = (column, row, width = 1) => [(column + width / 2) / 3 - 0.5, 4 / 16, (row + 0.5) / 3 - 0.5];

export const uuid = randomUUID;
