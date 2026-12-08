// Review renders of the jewel lamp (flat-lit, no AO; lit states drawn full-bright as a stand-in for the emissive pass).
//   node blockbench/lamp-module-1x1/variants/jewel/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../../../_tools/render-scene.mjs';
import { slot } from '../../../_tools/shape-variants.mjs';

const V = 'variants/jewel/';
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/lamp-module-1x1/variants/jewel/${name}.`);
};
const states = ['_off', '_on', '_amber_off', '_amber_on'];
// The four states in a row, west to east: red off, red on, amber off, amber on.
save('preview.png', states.flatMap((state, i) => modelQuads({
  model: `${V}lamp_module_1x1${state}`, offset: [i * 0.4, 0, i * 0.4], glow: state.endsWith('_on') ? 1 : 0,
})), { scale: 768 });
// On a table: default lamp (north row) beside the jewel, off and lit, red and amber.
const table = [
  ...modelQuads({ model: 'modular_table_base' }),
  ...modelQuads({ model: 'lamp_module_1x1_off', offset: slot(0, 0) }),
  ...modelQuads({ model: 'lamp_module_1x1_on', offset: slot(1, 0), glow: 1 }),
  ...modelQuads({ model: `${V}lamp_module_1x1_off`, offset: slot(0, 1) }),
  ...modelQuads({ model: `${V}lamp_module_1x1_on`, offset: slot(1, 1), glow: 1 }),
  ...modelQuads({ model: `${V}lamp_module_1x1_amber_on`, offset: slot(2, 1), glow: 1 }),
  ...modelQuads({ model: `${V}lamp_module_1x1_amber_off`, offset: slot(2, 2) }),
];
save('preview-on-table.png', table, { scale: 384 });
save('preview-far-side.png', table, { yaw: 30, pitch: 40, scale: 384 });
