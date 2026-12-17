// Writes the aeronautics_fly_by_instruments:variant overrides of the module item models (contract:
// docs/module-variants.md). For variant number N and custom_model_data c the target is
// block/variants/<id>/<the model the default uses for c>; for c = 0 (the inventory icon) it is
// item/variants/<id>/<item>, a wrapper whose parent is that block model and which repeats the item's display
// transforms (an override replaces the whole model, so pointing it at the bare block model loses the GUI scale). Order: the existing custom_model_data overrides
// (N = 0), then N ascending and, inside each N, c ascending (the last matching override wins).
// Shape variants are listed too: their models come from the shape-variant sources.
//   node blockbench/_tools/variant-item-overrides.mjs
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { NS } from './bbtools.mjs';

const ASSETS = new URL(`../../src/main/resources/assets/${NS}/`, import.meta.url);
export const PREDICATE = `${NS}:variant`;
export const NUMBERS = { brass: 1, andesite: 2, industrial: 3, jewel: 10, annunciator: 11, horn: 12, guarded: 13,
  mushroom: 14, chicken_head: 15, needle: 16 };
const FINISHES = ['brass', 'andesite', 'industrial'];
/** Item model file -> variants of its module type (catalog order; the default is implied). */
export const ITEMS = {
  lamp_module: [...FINISHES, 'jewel'],
  lamp_module_2x1: [...FINISHES, 'annunciator'],
  buzzer_module: [...FINISHES, 'horn'],
  switch_module: [...FINISHES, 'guarded'],
  button_module: [...FINISHES, 'mushroom'],
  dial_module: [...FINISHES, 'chicken_head'],
  gauge_module: [...FINISHES, 'needle'],
  fms_module: ['brass', 'andesite'],
  attitude_indicator_module: ['brass', 'andesite'],
  attitude_indicator_3x3_module: ['brass', 'andesite'],
  navigation_display_module: ['brass', 'andesite'],
  navigation_display_3x3_module: ['brass', 'andesite'],
  altimeter_2x2_module: ['brass', 'andesite'],
  vertical_speed_indicator_2x2_module: ['brass', 'andesite'],
  turn_coordinator_2x2_module: ['brass', 'andesite'],
};

const strip = id => id.slice(`${NS}:block/`.length);
const inline = value => {
  if (Array.isArray(value)) return `[${value.map(inline).join(', ')}]`;
  if (value && typeof value === 'object') {
    return `{ ${Object.entries(value).map(([k, v]) => `${JSON.stringify(k)}: ${inline(v)}`).join(', ')} }`;
  }
  return JSON.stringify(value);
};

function format(model) {
  const lines = ['{'];
  const keys = Object.keys(model);
  keys.forEach((key, k) => {
    const last = k === keys.length - 1 ? '' : ',';
    const value = model[key];
    if (key === 'display') {
      lines.push('  "display": {');
      const views = Object.entries(value);
      views.forEach(([view, v], i) => lines.push(`    "${view}": ${inline(v)}${i === views.length - 1 ? '' : ','}`));
      lines.push(`  }${last}`);
    } else if (key === 'overrides') {
      lines.push('  "overrides": [');
      value.forEach((o, i) => lines.push(`    ${inline(o)}${i === value.length - 1 ? '' : ','}`));
      lines.push(`  ]${last}`);
    } else lines.push(`  ${JSON.stringify(key)}: ${JSON.stringify(value)}${last}`);
  });
  lines.push('}');
  return `${lines.join('\n')}\n`;
}

for (const [item, variants] of Object.entries(ITEMS)) {
  const url = new URL(`models/item/${item}.json`, ASSETS);
  const model = JSON.parse(readFileSync(url, 'utf8'));
  // Default models by custom_model_data: 0 is the parent, the others come from the plain cmd overrides.
  const base = (model.overrides ?? []).filter(o => !(PREDICATE in o.predicate));
  const byData = new Map([[0, strip(model.parent)]]);
  for (const o of base) byData.set(o.predicate.custom_model_data, strip(o.model));
  const datas = [...byData.keys()].sort((a, b) => a - b);
  const overrides = base.map(o => ({ predicate: { custom_model_data: o.predicate.custom_model_data }, model: o.model }))
    .sort((a, b) => a.predicate.custom_model_data - b.predicate.custom_model_data);
  for (const id of [...variants].sort((a, b) => NUMBERS[a] - NUMBERS[b])) {
    for (const c of datas) {
      const predicate = c === 0 ? { [PREDICATE]: NUMBERS[id] } : { custom_model_data: c, [PREDICATE]: NUMBERS[id] };
      const block = `${NS}:block/variants/${id}/${byData.get(c)}`;
      if (c === 0) {
        const dir = new URL(`models/item/variants/${id}/`, ASSETS);
        mkdirSync(dir, { recursive: true });
        writeFileSync(new URL(`${item}.json`, dir), format({ parent: block, display: model.display }));
      }
      overrides.push({ predicate, model: c === 0 ? `${NS}:item/variants/${id}/${item}` : block });
    }
  }
  model.overrides = overrides;
  writeFileSync(url, format(model));
  console.log(`${item}: ${overrides.length} overrides`);
}
