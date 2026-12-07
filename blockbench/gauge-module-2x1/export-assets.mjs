// Mechanical export of the saved gauge_module_2x1.bbmodel (no regeneration).
// Writes models/block/gauge_module_2x1.json and gauge_module.png.
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const result = exportBlockModel({
  projectUrl: new URL('gauge_module_2x1.bbmodel', root),
  assetsUrl: new URL(`../../src/main/resources/assets/${NS}/`, root),
  model: 'gauge_module_2x1',
});
console.log(`Exported gauge_module_2x1: ${result.cubes} cubes; ${result.textures.join(', ')}.`);
