// Mechanical export of the saved Vertical Speed Indicator 2x2 sources (no regeneration).
// Writes models/block/vertical_speed_indicator_2x2_desk.json, _wall.json and
// textures/block/vertical_speed_indicator_2x2_module.png (owned by the desk source).
//   node blockbench/vertical-speed-indicator-module-2x2/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const desk = exportBlockModel({
  projectUrl: new URL('vertical_speed_indicator_2x2_desk.bbmodel', root), assetsUrl,
  model: 'vertical_speed_indicator_2x2_desk', rotatable: { housing_slope: -22.5 },
});
const wall = exportBlockModel({
  projectUrl: new URL('vertical_speed_indicator_2x2_wall.bbmodel', root), assetsUrl,
  model: 'vertical_speed_indicator_2x2_wall', textures: 'verify',
});
console.log(`Exported vertical_speed_indicator_2x2_desk: ${desk.cubes} cubes; _wall: ${wall.cubes} cubes.`);
