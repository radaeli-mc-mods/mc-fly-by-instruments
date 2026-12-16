// Mechanical export of the saved Altimeter Module 2x2 sources (no regeneration).
// Writes models/block/altimeter_2x2_desk(.json, _alert.json), altimeter_2x2_wall(.json, _alert.json) and
// textures/block/altimeter_2x2_module(_alert).png (owned by the desk source; the wall must carry the same pixels).
// Only housing_slope may turn: 22.5 degrees about X (guide §3).
//   node blockbench/altimeter-module-2x2/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const variants = { _alert: { altimeter_2x2_module: 'altimeter_2x2_module_alert' } };
const desk = exportBlockModel({
  projectUrl: new URL('altimeter_2x2_desk.bbmodel', root), assetsUrl, model: 'altimeter_2x2_desk',
  rotatable: { housing_slope: -22.5 }, variants,
});
const wall = exportBlockModel({
  projectUrl: new URL('altimeter_2x2_wall.bbmodel', root), assetsUrl, model: 'altimeter_2x2_wall',
  textures: 'verify', variants,
});
console.log(`Exported altimeter_2x2_desk: ${desk.cubes} cubes; altimeter_2x2_wall: ${wall.cubes} cubes.`);
