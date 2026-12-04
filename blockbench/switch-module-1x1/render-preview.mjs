// Review renders of the switch module, alone and beside lamps/buzzer on a table (flat-lit, no AO).
//   node blockbench/switch-module-1x1/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const SURFACE = 4 / 16;
const module = (model, column, row) => modelQuads({
  model, offset: [(column + 0.5) / 3 - 0.5, SURFACE, (row + 0.5) / 3 - 0.5],
});
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/switch-module-1x1/${name}.`);
};

save('preview.png', modelQuads({ model: 'switch_module_1x1_item' }), { scale: 1024 });
save('preview-on-table.png', [
  ...modelQuads({ model: 'modular_table_base' }),
  ...module('lamp_module_1x1_off', 0, 1),
  ...module('switch_module_1x1_on', 1, 1),
  ...module('switch_module_1x1_lever', 1, 1),
  ...module('buzzer_module_1x1', 2, 1),
], { scale: 384 });
