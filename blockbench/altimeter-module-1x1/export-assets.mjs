// Mechanical export of the saved Altimeter Module source (no regeneration).
// Writes models/block/altimeter_module_1x1.json and altimeter_module_1x1_alert.json (same geometry, LED lit), plus
// textures/block/altimeter_module.png and altimeter_module_alert.png.
//   node blockbench/altimeter-module-1x1/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const result = exportBlockModel({
  projectUrl: new URL('altimeter_module_1x1.bbmodel', root), assetsUrl, model: 'altimeter_module_1x1',
  variants: { _alert: { altimeter_module: 'altimeter_module_alert' } },
});
console.log(`Exported altimeter_module_1x1: ${result.cubes} cubes.`);
