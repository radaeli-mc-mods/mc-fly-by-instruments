// Review renders of the mushroom button (flat-lit, no AO). Pressed, the cap is drawn 1 unit lower, as
// ModularTableRenderer.renderButton does.   node blockbench/button-module-1x1/variants/mushroom/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../../../_tools/render-scene.mjs';
import { slot } from '../../../_tools/shape-variants.mjs';

const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/button-module-1x1/variants/mushroom/${name}.`);
};
const button = (folder, pressed, [x, y, z] = [0, 0, 0]) => [
  ...modelQuads({ model: `${folder}button_module_1x1_housing`, offset: [x, y, z] }),
  ...modelQuads({ model: `${folder}button_module_1x1_cap_${pressed ? 'on' : 'off'}`, offset: [x, y - (pressed ? 1 / 16 : 0), z] }),
];
const V = 'variants/mushroom/';
save('preview.png', [...button(V, false), ...button(V, true, [0.4, 0, 0.4])], { scale: 1024 });
const table = [
  ...modelQuads({ model: 'modular_table_base' }),
  ...button('', false, slot(0, 1)), ...button('', true, slot(0, 2)),
  ...button(V, false, slot(1, 1)), ...button(V, true, slot(1, 2)),
  ...button(V, false, slot(2, 1)), ...modelQuads({ model: 'lamp_module_1x1_off', offset: slot(2, 2) }),
];
save('preview-on-table.png', table, { scale: 384 });
save('preview-far-side.png', table, { yaw: 30, pitch: 40, scale: 384 });
