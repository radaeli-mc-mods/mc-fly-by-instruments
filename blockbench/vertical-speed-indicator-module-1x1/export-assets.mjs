// Mechanical export of the saved Vertical Speed Indicator sources (no regeneration).
// Writes models/block/vertical_speed_indicator_module_1x1.json and _desk.json, and
// textures/block/vertical_speed_indicator_module.png (owned by the flat source; the desk must match it).
//   node blockbench/vertical-speed-indicator-module-1x1/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const flat = exportBlockModel({
  projectUrl: new URL('vertical_speed_indicator_module_1x1.bbmodel', root), assetsUrl,
  model: 'vertical_speed_indicator_module_1x1',
});
const desk = exportBlockModel({
  projectUrl: new URL('vertical_speed_indicator_module_1x1_desk.bbmodel', root), assetsUrl,
  model: 'vertical_speed_indicator_module_1x1_desk', textures: 'verify',
});
console.log(`Exported vertical_speed_indicator_module_1x1: ${flat.cubes} cubes; _desk: ${desk.cubes} cubes.`);
