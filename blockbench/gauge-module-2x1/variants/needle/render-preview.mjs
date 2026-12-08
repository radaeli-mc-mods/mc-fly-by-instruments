// Review renders of the needle gauge (flat-lit, no AO). The pointer is not part of the model: it is drawn here as
// GaugeModuleRenderer draws it (a flat full-bright quad at Y 2.02 from the pivot), with the README's numbers.
//   node blockbench/gauge-module-2x1/variants/needle/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../../../_tools/render-scene.mjs';
import { slot } from '../../../_tools/shape-variants.mjs';

// Pointer contract (README): pivot (8, 9.4), face Y 2 (drawn at 2.02), radius 2.4, -65..+65 degrees, 0.5 wide.
export const NEEDLE = { pivotX: 8, pivotZ: 9.4, surface: 2.02, radius: 2.4, min: -65, max: 65, width: 0.5 };
const solid = hex => ({ width: 1, height: 1, data: new Uint8ClampedArray([...[0, 2, 4].map(i => parseInt(hex.slice(i, i + 2), 16)), 255]) });
// One quad from the pivot to the tip, in model units, moved like a module (offset in blocks).
function needle(ratio, colour, [ox, oy, oz] = [0, 0, 0]) {
  const { pivotX, pivotZ, surface, radius, min, max, width } = NEEDLE;
  const a = (min + (max - min) * ratio) * Math.PI / 180, dx = Math.sin(a), dz = -Math.cos(a);
  const tipX = pivotX + dx * radius, tipZ = pivotZ + dz * radius, px = -dz * width / 2, pz = dx * width / 2;
  const corners = [[pivotX - px, pivotZ - pz], [tipX - px, tipZ - pz], [tipX + px, tipZ + pz], [pivotX + px, pivotZ + pz]]
    .map(([x, z]) => [x / 16 + ox, surface / 16 + oy, z / 16 + oz]);
  return { corners, uvs: [[0, 0], [1, 0], [1, 1], [0, 1]], texture: solid(colour), glow: 1, twoSided: true };
}
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, { yaw: 225, pitch: 30, scale: 128, ...view })));
  console.log(`Wrote blockbench/gauge-module-2x1/variants/needle/${name}.`);
};
const MODEL = 'variants/needle/gauge_module_2x1';
// Min, middle and max, in the renderer's colours today (brass) and in the dark needle the README recommends.
const gauges = [[0, 'E4B763'], [0.5, 'E4B763'], [1, 'E4B763'], [0, '2B2B2B'], [0.5, '2B2B2B'], [1, 'FD0000']];
save('preview.png', gauges.flatMap(([ratio, colour], i) => {
  // Columns: min, middle, max; rows: brass (top), dark (bottom).
  const offset = [(i % 3) * 0.8 + Math.floor(i / 3) * 0.45, 0, (i % 3) * 0.8 - Math.floor(i / 3) * 0.45];
  return [...modelQuads({ model: MODEL, offset }), needle(ratio, colour, offset)];
}), { scale: 512 });
const table = [
  ...modelQuads({ model: 'modular_table_base' }),
  ...modelQuads({ model: 'gauge_module_2x1', offset: slot(0, 0, 2) }),
  ...modelQuads({ model: MODEL, offset: slot(0, 1, 2) }), needle(0.3, '2B2B2B', slot(0, 1, 2)),
  ...modelQuads({ model: MODEL, offset: slot(0, 2, 2) }), needle(0.8, 'E4B763', slot(0, 2, 2)),
  ...modelQuads({ model: 'lamp_module_1x1_off', offset: slot(2, 1) }),
];
save('preview-on-table.png', table, { scale: 384 });
save('preview-top.png', table, { yaw: 180, pitch: 89, scale: 384 });
