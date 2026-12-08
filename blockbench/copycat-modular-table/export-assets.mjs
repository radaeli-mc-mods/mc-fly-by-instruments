// Mechanical export of the saved copycat_modular_table.bbmodel (no regeneration): block model (cutout, on Create's
// copycat base texture, so no PNG of ours),
// the blockstate (same structure as modular_table_base: six facings) and the item model.
//   node blockbench/copycat-modular-table/export-assets.mjs
import { readFileSync, writeFileSync } from 'node:fs';
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assets = new URL(`../../src/main/resources/assets/${NS}/`, root);
const result = exportBlockModel({ projectUrl: new URL('copycat_modular_table.bbmodel', root), assetsUrl: assets,
  model: 'copycat_modular_table', renderType: 'minecraft:cutout' });
// As the base table: the bottom sits on its support and culls against it in every orientation.
const modelUrl = new URL('models/block/copycat_modular_table.json', assets);
const model = JSON.parse(readFileSync(modelUrl, 'utf8'));
model.elements[0].faces.down.cullface = 'down';
writeFileSync(modelUrl, `${JSON.stringify(model, null, 2)}\n`);

// Blockstate: a copy of modular_table_base.json's structure (facing only; LIGHT and the rest do not change the model).
const id = `${NS}:block/copycat_modular_table`;
const ROTATIONS = [['up', {}], ['down', { x: 180 }], ['north', { x: 90 }], ['south', { x: 90, y: 180 }],
  ['west', { x: 90, y: 270 }], ['east', { x: 90, y: 90 }]];
const variant = ([facing, r]) => `    "facing=${facing}": { "model": "${id}"${Object.entries(r).map(([k, v]) => `, "${k}": ${v}`).join('')} }`;
const lines = ROTATIONS.map(variant);
writeFileSync(new URL('blockstates/copycat_modular_table.json', assets), `{\n  "variants": {\n${lines.join(',\n')}\n  }\n}\n`);
writeFileSync(new URL('models/item/copycat_modular_table.json', assets), `${JSON.stringify({ parent: id }, null, 2)}\n`);
console.log(`Exported copycat_modular_table: ${result.cubes} cube; ${result.textures.join(', ')}.`);
