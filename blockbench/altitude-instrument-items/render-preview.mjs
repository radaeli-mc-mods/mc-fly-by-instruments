// Review renders of the altitude instrument items from the exported JSON (flat-lit, no AO), with the Attitude
// Indicator item for comparison. Run export-assets.mjs first.
//   node blockbench/altitude-instrument-items/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

const save = (name, model, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(modelQuads({ model }), view)));
  console.log(`Wrote blockbench/altitude-instrument-items/${name}.`);
};
const MODELS = ['altimeter_item', 'vertical_speed_indicator_item', 'altimeter_2x2_item', 'vertical_speed_indicator_2x2_item',
  'turn_coordinator_item', 'turn_coordinator_2x2_item', 'attitude_indicator_3x3_item', 'navigation_display_item',
  'navigation_display_3x3_item'];
for (const model of MODELS) {
  save(`${model}-top.png`, model, { yaw: 180, pitch: 90, scale: 256 });
  save(`${model}-3q.png`, model, { yaw: 180, pitch: 55, scale: 256 });
  save(`${model}-small.png`, model, { yaw: 180, pitch: 90, scale: 16 });
}
