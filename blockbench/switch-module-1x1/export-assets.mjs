// Mechanical export of switch_module_1x1.bbmodel (no regeneration).
// Writes switch_module_1x1_{off,on,lever,item}.json and switch_module{,_on}.png.
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import assert from 'node:assert/strict';
import { NS, SIDES } from '../_tools/bbtools.mjs';

const AXES = { north: [0, 1], south: [0, 1], east: [2, 1], west: [2, 1], up: [0, 2], down: [0, 2] };
const root = new URL('./', import.meta.url);
const assets = new URL(`../../src/main/resources/assets/${NS}/`, root);
const project = JSON.parse(readFileSync(new URL('switch_module_1x1.bbmodel', root), 'utf8'));
assert.equal(project.meta.model_format, 'java_block');

const base = t => t.name.replace(/\.png$/, '');
const ids = project.textures.map(t => `${t.namespace || NS}:${t.folder || 'block'}/${base(t)}`);
const indexOf = name => {
  const idx = project.textures.findIndex(t => base(t) === name);
  assert.ok(idx >= 0, `Missing texture ${name}`);
  return idx;
};

for (const t of project.textures) {
  if ((t.namespace || NS) !== NS) continue;
  assert.ok(t.source?.startsWith('data:image/png;base64,'), `${t.name} must be embedded`);
  const target = new URL(`textures/block/${base(t)}.png`, assets);
  mkdirSync(new URL('./', target), { recursive: true });
  writeFileSync(target, Buffer.from(t.source.split(',')[1], 'base64'));
}

const byUuid = new Map(project.elements.map(e => [e.uuid, e]));
const groupElements = name => {
  const g = project.groups.find(x => x.name === name);
  assert.ok(g, `Missing group ${name}`);
  const node = project.outliner.find(o => o.uuid === g.uuid);
  assert.ok(node, `Missing outliner node ${name}`);
  return node.children.map(uuid => byUuid.get(uuid));
};

function toElement(c, used) {
  assert.equal(c.type, 'cube');
  assert.ok(SIDES.every(s => s in c.faces), `${c.name}: all 6 faces required`);
  assert.ok(!(c.rotation ?? []).some(v => v !== 0), `${c.name}: unrotated only`);
  for (const v of [...c.from, ...c.to]) assert.ok(Number.isInteger(v), `${c.name}: integer coords`);
  const size = [0, 1, 2].map(i => c.to[i] - c.from[i]);
  const faces = {};
  for (const side of SIDES) {
    const f = c.faces[side];
    if (f.texture === null || f.texture === undefined || f.texture === false) continue;
    const t = project.textures[f.texture];
    assert.ok(t, `${c.name}.${side}: texture`);
    const [gu, gv] = AXES[side].map(a => size[a]);
    assert.equal(Math.abs(f.uv[2] - f.uv[0]) * t.width / t.uv_width, gu, `${c.name}.${side}: 1:1 u`);
    assert.equal(Math.abs(f.uv[3] - f.uv[1]) * t.height / t.uv_height, gv, `${c.name}.${side}: 1:1 v`);
    faces[side] = { uv: f.uv.map((v, i) => v * 16 / (i % 2 ? t.uv_height : t.uv_width)), texture: `#${f.texture}` };
    used.add(f.texture);
  }
  return { name: c.name, from: c.from, to: c.to, faces };
}

function writeModel(name, cubes, swap = {}) {
  const used = new Set();
  const elements = cubes.map(c => toElement(c, used));
  const particle = project.textures.findIndex(t => t.particle);
  const mapIdx = i => ids[swap[i] ?? i];
  const textures = { particle: mapIdx(particle >= 0 ? particle : [...used][0]) };
  for (const i of [...used].sort((a, b) => a - b)) textures[String(i)] = mapIdx(i);
  const json = {
    credit: 'Made with Blockbench for Aeronautics: Fly by Instruments',
    parent: 'minecraft:block/block',
    ambientocclusion: true,
    textures,
    elements,
  };
  mkdirSync(new URL('models/block/', assets), { recursive: true });
  writeFileSync(new URL(`models/block/${name}.json`, assets), `${JSON.stringify(json, null, 2)}\n`);
}

const housing = groupElements('housing');
const lever = groupElements('lever');
const indicator = groupElements('indicator');
const OFF_TEX = indexOf('switch_module');
const ON_TEX = indexOf('switch_module_on');

writeModel('switch_module_1x1_off', housing);
writeModel('switch_module_1x1_on', housing, { [OFF_TEX]: ON_TEX });
writeModel('switch_module_1x1_lever', lever);
writeModel('switch_module_1x1_indicator', indicator);
writeModel('switch_module_1x1_item', [...housing, ...lever]);

console.log('Exported switch_module_1x1: off, on, lever, indicator, item.');
