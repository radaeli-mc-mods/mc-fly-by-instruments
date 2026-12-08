// Mechanical export of the saved table_holder.bbmodel (no regeneration): block model, atlas PNG, the blockstate
// (six facings, end-rod rotations of the UP model, like the wire nodes) and the item model.
//   node blockbench/table-holder/export-assets.mjs
import { writeFileSync } from 'node:fs';
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';
import { writeNodeBlockstate } from '../_tools/wire-nodes.mjs';

const root = new URL('./', import.meta.url);
const assets = new URL(`../../src/main/resources/assets/${NS}/`, root);
const result = exportBlockModel({ projectUrl: new URL('table_holder.bbmodel', root), assetsUrl: assets,
  model: 'table_holder' });
// facing points to the table: up = floor table above, down = ceiling table below, north..east = wall tables.
writeNodeBlockstate(assets, 'table_holder');
// A full-size block: the item keeps the vanilla block display of minecraft:block/block.
writeFileSync(new URL('models/item/table_holder.json', assets),
  `${JSON.stringify({ parent: `${NS}:block/table_holder` }, null, 2)}\n`);
console.log(`Exported table_holder: ${result.cubes} cubes; ${result.textures.join(', ')}.`);
