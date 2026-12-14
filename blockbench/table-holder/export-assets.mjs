// Mechanical export of the saved table_holder.bbmodel (no regeneration): block model, atlas PNG, the part models of the
// ball joint, the blockstate (six facings, end-rod rotations of the UP model, like the wire nodes; tilted=true keeps
// only the foot) and the item model.
//   node blockbench/table-holder/export-assets.mjs
import { readFileSync, writeFileSync } from 'node:fs';
import assert from 'node:assert/strict';
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';
import { writeNodeBlockstate } from '../_tools/wire-nodes.mjs';

const root = new URL('./', import.meta.url);
const assets = new URL(`../../src/main/resources/assets/${NS}/`, root);
const result = exportBlockModel({ projectUrl: new URL('table_holder.bbmodel', root), assetsUrl: assets,
  model: 'table_holder' });

// The full model carries every part but the telescopic rod (hidden inside the foot, sleeve and ball at rest); each
// part model is the same JSON cut to its elements, so the textures and UVs stay one export.
const modelUrl = name => new URL(`models/block/${name}.json`, assets);
const full = JSON.parse(readFileSync(modelUrl('table_holder'), 'utf8'));
const write = (name, parts) => {
  const elements = full.elements.filter(element => parts.includes(element.name));
  assert.equal(elements.length, parts.length, `${name}: ${parts.join(', ')}`);
  writeFileSync(modelUrl(name), `${JSON.stringify({ ...full, elements }, null, 2)}\n`);
};
write('table_holder', ['foot', 'sleeve', 'ball', 'collar', 'flange']);
const PART_MODELS = { // keep in step with create-base-model.mjs and TableHolderModels
  table_holder_foot: ['foot'],
  table_holder_sleeve: ['sleeve'],
  table_holder_rod: ['rod'],
  table_holder_ball: ['ball'],
  table_holder_head: ['collar', 'flange'],
};
for (const [name, parts] of Object.entries(PART_MODELS)) write(name, parts);

// facing points to the table: up = floor table above, down = ceiling table below, north..east = wall tables.
writeNodeBlockstate(assets, 'table_holder', { tilted: 'table_holder_foot' });
// A full-size block: the item keeps the vanilla block display of minecraft:block/block.
writeFileSync(new URL('models/item/table_holder.json', assets),
  `${JSON.stringify({ parent: `${NS}:block/table_holder` }, null, 2)}\n`);
console.log(`Exported table_holder: ${result.cubes} cubes, ${Object.keys(PART_MODELS).length} part models; `
  + `${result.textures.join(', ')}.`);
