// Review renders of the horn buzzer, alone and beside the default buzzer on a table (flat-lit, no AO).
//   node blockbench/buzzer-module-1x1/variants/horn/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../../../_tools/render-scene.mjs';
import { slot } from '../../../_tools/shape-variants.mjs';

const MODEL = 'variants/horn/buzzer_module_1x1';
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/buzzer-module-1x1/variants/horn/${name}.`);
};
// Left: the usual preview angle (from the pilot side, the mouth in view); right: the horn turned 180°.
save('preview.png', [
  ...modelQuads({ model: MODEL }),
  ...modelQuads({ model: MODEL, yaw: 180, offset: [0.45, 0, 0.45] }),
], { scale: 1024 });
const table = [
  ...modelQuads({ model: 'modular_table_base' }),
  ...modelQuads({ model: 'buzzer_module_1x1', offset: slot(0, 1) }),
  ...modelQuads({ model: MODEL, offset: slot(1, 1) }),
  ...modelQuads({ model: 'lamp_module_1x1_off', offset: slot(2, 1) }),
  ...modelQuads({ model: MODEL, offset: slot(1, 2) }),
];
save('preview-on-table.png', table, { scale: 384 });
save('preview-far-side.png', table, { yaw: 30, pitch: 40, scale: 384 });
