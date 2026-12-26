// Mechanical export of the saved io_port.bbmodel (no regeneration).
//   node blockbench/io-port/export-assets.mjs
// Writes the textures, models/block/io_port{,_powered}.json, the seated copies models/block/io_port/*.json (the same
// cuboids moved toward the block behind the port, for the blockstate's depth and shift) and blockstates/io_port.json.
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assets = new URL(`../../src/main/resources/assets/${NS}/`, root);
const result = exportBlockModel({
  projectUrl: new URL('io_port.bbmodel', root),
  assetsUrl: assets,
  model: 'io_port',
  variants: { _powered: { io_port: 'io_port_powered' } },
});

// Same ranges as IoMounts.MAX_DEPTH and IoShift: the shift is 4 px along the model's own axes.
const DEPTHS = [0, 1, 2, 3, 4, 5];
const SHIFTS = { none: [0, 0], north: [0, -4], south: [0, 4], west: [-4, 0], east: [4, 0] };
const FACINGS = { up: {}, down: { x: 180 }, north: { x: 90 }, south: { x: 90, y: 180 }, west: { x: 90, y: 270 },
  east: { x: 90, y: 90 } };

const read = name => JSON.parse(readFileSync(new URL(`models/block/${name}.json`, assets), 'utf8'));
const write = (url, json) => writeFileSync(new URL(url, assets), `${JSON.stringify(json, null, 2)}\n`);
const flat = read('io_port'), lit = read('io_port_powered');
rmSync(new URL('models/block/io_port/', assets), { recursive: true, force: true });
mkdirSync(new URL('models/block/io_port/', assets), { recursive: true });

const name = (depth, shift, powered) => (depth === 0 && shift === 'none'
  ? `io_port${powered ? '_powered' : ''}`
  : `io_port/d${depth}_${shift}${powered ? '_powered' : ''}`);
for (const depth of DEPTHS) {
  for (const [shift, [dx, dz]] of Object.entries(SHIFTS)) {
    if (depth === 0 && shift === 'none') continue;
    const move = point => [point[0] + dx, point[1] - depth, point[2] + dz];
    write(`models/block/${name(depth, shift, false)}.json`, { ...flat,
      elements: flat.elements.map(e => ({ ...e, from: move(e.from), to: move(e.to) })) });
    // The lit copy only swaps textures.
    write(`models/block/${name(depth, shift, true)}.json`,
      { parent: `${NS}:block/${name(depth, shift, false)}`, textures: lit.textures });
  }
}

const variants = {};
for (const depth of DEPTHS) {
  for (const [facing, turn] of Object.entries(FACINGS)) {
    for (const powered of [false, true]) {
      for (const shift of Object.keys(SHIFTS)) {
        variants[`depth=${depth},facing=${facing},powered=${powered},shift=${shift}`] =
          { model: `${NS}:block/${name(depth, shift, powered)}`, ...turn };
      }
    }
  }
}
write('blockstates/io_port.json', { variants });
console.log(`Exported io_port: ${result.cubes} cubes, ${DEPTHS.length * Object.keys(SHIFTS).length * 2} models, `
  + `${Object.keys(variants).length} blockstate variants; ${result.textures.join(', ')}.`);
