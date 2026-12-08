// Review renders of the annunciator lamp (flat-lit, no AO; lit states drawn full-bright as a stand-in for the
// emissive pass).   node blockbench/lamp-module-2x1/variants/annunciator/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../../../_tools/render-scene.mjs';
import { slot } from '../../../_tools/shape-variants.mjs';

const V = 'variants/annunciator/';
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/lamp-module-2x1/variants/annunciator/${name}.`);
};
const states = ['_off', '_on', '_amber_off', '_amber_on'];
save('preview.png', states.flatMap((state, i) => modelQuads({
  model: `${V}lamp_module_2x1${state}`, offset: [i * 0.5, 0, i * 0.5], glow: state.endsWith('_on') ? 1 : 0,
})), { scale: 512 });
// On a table: the default 2x1 (north row) above the annunciator, off and lit, red and amber.
const table = [
  ...modelQuads({ model: 'modular_table_base' }),
  ...modelQuads({ model: 'lamp_module_2x1_off', offset: slot(0, 0, 2) }),
  ...modelQuads({ model: `${V}lamp_module_2x1_off`, offset: slot(0, 1, 2) }),
  ...modelQuads({ model: `${V}lamp_module_2x1_on`, offset: slot(0, 2, 2), glow: 1 }),
  // Turned for a 1x2 footprint (column 2, rows 0-1), as the renderer does.
  ...modelQuads({ model: `${V}lamp_module_2x1_amber_on`, offset: [2.5 / 3 - 0.5, 4 / 16, 1 / 3 - 0.5], yaw: 90, glow: 1 }),
];
save('preview-on-table.png', table, { scale: 384 });
save('preview-far-side.png', table, { yaw: 160, pitch: 45, scale: 384 });
