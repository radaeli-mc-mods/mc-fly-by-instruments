// Mechanical export of the saved Vertical Speed Indicator source (no regeneration).
// Writes models/block/vertical_speed_indicator_module_1x1.json and textures/block/vertical_speed_indicator_module.png.
//   node blockbench/vertical-speed-indicator-module-1x1/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const result = exportBlockModel({
  projectUrl: new URL('vertical_speed_indicator_module_1x1.bbmodel', root), assetsUrl,
  model: 'vertical_speed_indicator_module_1x1',
});
console.log(`Exported vertical_speed_indicator_module_1x1: ${result.cubes} cubes.`);
