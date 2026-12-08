// Review renders of the chicken-head dial (flat-lit, no AO). The knob is turned about Y through (8, ·, 8) as
// ModularTableRenderer.turnKnob does: value 0 at -135° (SW), the middle at 0° (N), the maximum at +135° (SE).
//   node blockbench/dial-module-1x1/variants/chicken_head/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../../../_tools/render-scene.mjs';
import { readModel, slot, turned } from '../../../_tools/shape-variants.mjs';

const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/dial-module-1x1/variants/chicken_head/${name}.`);
};
// The table turns the knob by Axis.YP.rotationDegrees(-angle); the rasterizer's Y turn has the same handedness.
const dial = (folder, angle, offset = [0, 0, 0]) => [
  ...modelQuads({ model: `${folder}dial_module_1x1_housing`, offset }),
  ...modelQuads({ json: turned(readModel(`${folder}dial_module_1x1_knob`), 'y', -angle, [8, 0, 8]), offset }),
];
const V = 'variants/chicken_head/';
save('preview.png', [-135, 0, 135].flatMap((angle, i) => dial(V, angle, [i * 0.4, 0, i * 0.4])), { scale: 768 });
const table = [
  ...modelQuads({ model: 'modular_table_base' }),
  ...dial('', -135, slot(0, 1)), ...dial('', 45, slot(0, 2)),
  ...dial(V, -135, slot(1, 1)), ...dial(V, 45, slot(1, 2)),
  ...dial(V, 0, slot(2, 1)), ...dial(V, 135, slot(2, 2)),
];
save('preview-on-table.png', table, { scale: 384 });
save('preview-top.png', table, { yaw: 180, pitch: 89, scale: 384 });
