// Mechanical export of the saved Turn Coordinator 1x1 sources (no regeneration).
// Writes models/block/turn_coordinator_module_1x1.json and _desk.json, and
// textures/block/turn_coordinator_module.png (owned by the flat source; the desk must match it).
//   node blockbench/turn-coordinator-module-1x1/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const flat = exportBlockModel({
  projectUrl: new URL('turn_coordinator_module_1x1.bbmodel', root), assetsUrl, model: 'turn_coordinator_module_1x1',
});
const desk = exportBlockModel({
  projectUrl: new URL('turn_coordinator_module_1x1_desk.bbmodel', root), assetsUrl,
  model: 'turn_coordinator_module_1x1_desk', textures: 'verify',
});
console.log(`Exported turn_coordinator_module_1x1: ${flat.cubes} cubes; _desk: ${desk.cubes} cubes.`);
