// Review renders of the Aural Warning Module: each model alone, idle and speaking, and on floor, wall and ceiling
// tables between the Buzzer and an amber lamp (flat-lit, no AO). Mounts follow PanelCoordinates.fromPanel.
//   node blockbench/aural-warning-module-1x1/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const SURFACE = 4 / 16; // PanelCoordinates.SURFACE
const MOUNTS = {
  floor: { from: p => p, view: { yaw: 205, pitch: 32 }, model: 'aural_warning_module_1x1' },
  wall: { from: ([x, y, z]) => [x, z, 1 - y], view: { yaw: 20, pitch: 15 }, model: 'aural_warning_module_1x1_flat' },
  ceiling: { from: ([x, y, z]) => [x, 1 - y, 1 - z], view: { yaw: 200, pitch: -38 }, model: 'aural_warning_module_1x1_flat' },
};
const at = (column, row) => [(column + 0.5) / 3 - 0.5, SURFACE, (row + 0.5) / 3 - 0.5];
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 205, pitch: 32, scale: 128, ...view })));
  console.log(`Wrote blockbench/aural-warning-module-1x1/${name}.`);
};
save('preview.png', [
  ...modelQuads({ model: 'aural_warning_module_1x1', offset: [-0.2, 0, 0] }),
  ...modelQuads({ model: 'aural_warning_module_1x1_speaking', offset: [0.2, 0, 0] }),
], { scale: 768 });
save('preview-flat.png', [
  ...modelQuads({ model: 'aural_warning_module_1x1_flat', offset: [-0.2, 0, 0] }),
  ...modelQuads({ model: 'aural_warning_module_1x1_flat_speaking', offset: [0.2, 0, 0] }),
], { scale: 768 });
for (const [mount, { from, view, model }] of Object.entries(MOUNTS)) {
  const place = quads => quads.map(q => ({ ...q, corners: q.corners.map(from) }));
  save(`preview-${mount}.png`, place([
    ...modelQuads({ model: 'modular_table_base' }),
    ...modelQuads({ model: 'buzzer_module_1x1', offset: at(0, 1) }),
    ...modelQuads({ model: `${model}_speaking`, offset: at(1, 1) }),
    ...modelQuads({ model: 'lamp_module_1x1_amber_on', offset: at(2, 1) }),
  ]), { ...view, scale: 384 });
}
