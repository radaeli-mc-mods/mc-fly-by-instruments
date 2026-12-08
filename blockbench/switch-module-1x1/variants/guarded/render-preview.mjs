// Review renders of the guarded switch (flat-lit, no AO). The lever is tilted ±28° about X through (8, 2, 8), as
// ModularTableRenderer.tiltLever does; the indicator overlay is drawn full-bright when on.
//   node blockbench/switch-module-1x1/variants/guarded/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../../../_tools/render-scene.mjs';
import { readModel, slot, turned } from '../../../_tools/shape-variants.mjs';

const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/switch-module-1x1/variants/guarded/${name}.`);
};
const switchQuads = (folder, on, offset = [0, 0, 0]) => [
  ...modelQuads({ model: `${folder}switch_module_1x1_${on ? 'on' : 'off'}`, offset }),
  ...(on ? modelQuads({ model: `${folder}switch_module_1x1_indicator`, offset, glow: 1 }) : []),
  ...modelQuads({ json: turned(readModel(`${folder}switch_module_1x1_lever`), 'x', on ? -28 : 28, [8, 2, 8]), offset }),
];
const V = 'variants/guarded/';
// Off and on, side by side; then the item model (lever upright).
save('preview.png', [
  ...switchQuads(V, false),
  ...switchQuads(V, true, [0.4, 0, 0.4]),
  ...modelQuads({ model: `${V}switch_module_1x1_item`, offset: [0.8, 0, 0.8] }),
], { scale: 768 });
const table = [
  ...modelQuads({ model: 'modular_table_base' }),
  ...switchQuads('', false, slot(0, 1)), ...switchQuads('', true, slot(0, 2)),
  ...switchQuads(V, false, slot(1, 1)), ...switchQuads(V, true, slot(1, 2)),
  ...switchQuads(V, true, slot(2, 1)), ...modelQuads({ model: 'lamp_module_1x1_off', offset: slot(2, 2) }),
];
save('preview-on-table.png', table, { scale: 384 });
save('preview-far-side.png', table, { yaw: 30, pitch: 40, scale: 384 });
