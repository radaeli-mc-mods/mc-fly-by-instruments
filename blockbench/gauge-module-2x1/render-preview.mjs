// Review renders of the gauge module, alone and on a table between 1x1 lamps (flat-lit, no AO, no fill bar: the bar
// is drawn by the table renderer in game).
//   node blockbench/gauge-module-2x1/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const SURFACE = 4 / 16; // PanelCoordinates.SURFACE
const module = (model, column, row, width = 1) => modelQuads({
  model, offset: [(column + width / 2) / 3 - 0.5, SURFACE, (row + 0.5) / 3 - 0.5],
});
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/gauge-module-2x1/${name}.`);
};
save('preview.png', modelQuads({ model: 'gauge_module_2x1' }), { scale: 768 });
save('preview-on-table.png', [
  ...modelQuads({ model: 'modular_table_base' }),
  ...module('gauge_module_2x1', 0, 1, 2),
  ...module('lamp_module_1x1_off', 2, 1),
], { scale: 384 });
