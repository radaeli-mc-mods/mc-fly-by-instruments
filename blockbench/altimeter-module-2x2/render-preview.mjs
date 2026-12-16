// Review renders of the Altimeter Module 2x2 and the Vertical Speed Indicator 2x2 from the exported JSON (flat-lit,
// no AO, painted lens only: the screen is drawn in game, see ../altimeter-module-1x1/display-preview.png): the wedge
// and the plate alone, and both instruments on floor, wall and ceiling tables (mounts as PanelCoordinates.fromPanel).
// Run both export-assets.mjs first.
//   node blockbench/altimeter-module-2x2/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 205, pitch: 25, scale: 256, ...view })));
  console.log(`Wrote blockbench/altimeter-module-2x2/${name}.`);
};
save('preview.png', [
  ...modelQuads({ model: 'altimeter_2x2_desk_alert', offset: [-0.4, 0, 0] }),
  ...modelQuads({ model: 'vertical_speed_indicator_2x2_desk', offset: [0.4, 0, 0] }),
]);
save('preview-side.png', modelQuads({ model: 'altimeter_2x2_desk' }), { yaw: 270, pitch: 0 });
save('preview-plate.png', [
  ...modelQuads({ model: 'altimeter_2x2_wall_alert', offset: [-0.4, 0, 0] }),
  ...modelQuads({ model: 'vertical_speed_indicator_2x2_wall', offset: [0.4, 0, 0] }),
], { pitch: 35 });

const SURFACE = 4 / 16; // PanelCoordinates.SURFACE
const MOUNTS = {
  floor: { from: p => p, view: { yaw: 205, pitch: 32 } },
  wall: { from: ([x, y, z]) => [x, z, 1 - y], view: { yaw: 20, pitch: 15 } },
  ceiling: { from: ([x, y, z]) => [x, 1 - y, 1 - z], view: { yaw: 200, pitch: -38 } },
};
// A 2x2 at cells (0..1, 0..1) and a 1x1 at (2, 2): table frame, model origin at the footprint centre.
const at = (column, row, size) => [(column + size / 2) / 3 - 0.5, SURFACE, (row + size / 2) / 3 - 0.5];
for (const [mount, { from, view }] of Object.entries(MOUNTS)) {
  const floor = mount === 'floor';
  const place = quads => quads.map(q => ({ ...q, corners: q.corners.map(from) }));
  save(`preview-${mount}.png`, place([
    ...modelQuads({ model: 'modular_table_base' }),
    ...modelQuads({ model: floor ? 'altimeter_2x2_desk_alert' : 'altimeter_2x2_wall_alert', offset: at(0, 0, 2) }),
    ...modelQuads({ model: floor ? 'vertical_speed_indicator_module_1x1_desk' : 'vertical_speed_indicator_module_1x1',
      offset: at(2, 2, 1) }),
  ]), { ...view, scale: 384 });
}
