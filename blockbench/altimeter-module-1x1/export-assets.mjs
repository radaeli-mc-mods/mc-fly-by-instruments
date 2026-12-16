// Mechanical export of the saved Altimeter Module sources (no regeneration).
// Writes models/block/altimeter_module_1x1(.json, _alert.json) and altimeter_module_1x1_desk(.json, _alert.json)
// (same geometry, LED lit), plus textures/block/altimeter_module.png and altimeter_module_alert.png (owned by the
// flat source; the desk source must carry the same pixels).
//   node blockbench/altimeter-module-1x1/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const variants = { _alert: { altimeter_module: 'altimeter_module_alert' } };
const flat = exportBlockModel({
  projectUrl: new URL('altimeter_module_1x1.bbmodel', root), assetsUrl, model: 'altimeter_module_1x1', variants,
});
const desk = exportBlockModel({
  projectUrl: new URL('altimeter_module_1x1_desk.bbmodel', root), assetsUrl, model: 'altimeter_module_1x1_desk',
  variants, textures: 'verify',
});
console.log(`Exported altimeter_module_1x1: ${flat.cubes} cubes; altimeter_module_1x1_desk: ${desk.cubes} cubes.`);
