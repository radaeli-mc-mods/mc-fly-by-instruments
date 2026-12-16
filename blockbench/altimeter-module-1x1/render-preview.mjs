// Review renders of the Altimeter Module and the Vertical Speed Indicator (flat-lit, no AO, painted lens only: the
// screen is drawn in game by AltitudeDisplayRenderer, see proposals/studio.html for it): the models alone, the
// altimeter with its LED lit, and on floor, wall and ceiling tables beside the Attitude Indicator and an amber lamp.
// Mounts follow PanelCoordinates.fromPanel.
//   node blockbench/altimeter-module-1x1/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const SURFACE = 4 / 16; // PanelCoordinates.SURFACE
const MOUNTS = {
  floor: { from: p => p, view: { yaw: 205, pitch: 32 } },
  wall: { from: ([x, y, z]) => [x, z, 1 - y], view: { yaw: 20, pitch: 15 } },
  ceiling: { from: ([x, y, z]) => [x, 1 - y, 1 - z], view: { yaw: 200, pitch: -38 } },
};
const at = (column, row) => [(column + 0.5) / 3 - 0.5, SURFACE, (row + 0.5) / 3 - 0.5];
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 205, pitch: 32, scale: 128, ...view })));
  console.log(`Wrote blockbench/altimeter-module-1x1/${name}.`);
};
save('preview.png', [
  ...modelQuads({ model: 'altimeter_module_1x1', offset: [-0.25, 0, 0] }),
  ...modelQuads({ model: 'altimeter_module_1x1_alert', offset: [0, 0, 0] }),
  ...modelQuads({ model: 'vertical_speed_indicator_module_1x1', offset: [0.25, 0, 0] }),
], { scale: 768 });
save('preview-desk.png', [
  ...modelQuads({ model: 'altimeter_module_1x1_desk', offset: [-0.25, 0, 0] }),
  ...modelQuads({ model: 'altimeter_module_1x1_desk_alert', offset: [0, 0, 0] }),
  ...modelQuads({ model: 'vertical_speed_indicator_module_1x1_desk', offset: [0.25, 0, 0] }),
], { scale: 768 });
save('preview-desk-side.png', modelQuads({ model: 'altimeter_module_1x1_desk' }), { yaw: 270, pitch: 0, scale: 768 });
// Floor tables draw the desk wedge; wall and ceiling tables the flat model.
for (const [mount, { from, view }] of Object.entries(MOUNTS)) {
  const desk = mount === 'floor' ? '_desk' : '';
  const place = quads => quads.map(q => ({ ...q, corners: q.corners.map(from) }));
  save(`preview-${mount}.png`, place([
    ...modelQuads({ model: 'modular_table_base' }),
    ...modelQuads({ model: 'lamp_module_1x1_amber_on', offset: at(0, 1) }),
    ...modelQuads({ model: `altimeter_module_1x1${desk}_alert`, offset: at(1, 1) }),
    ...modelQuads({ model: `vertical_speed_indicator_module_1x1${desk}`, offset: at(2, 1) }),
  ]), { ...view, scale: 384 });
}
