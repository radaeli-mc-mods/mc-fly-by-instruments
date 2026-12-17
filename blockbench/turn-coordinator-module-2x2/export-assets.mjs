// Mechanical export of the saved Turn Coordinator 2x2 sources (no regeneration).
// Writes models/block/turn_coordinator_2x2_desk.json, _wall.json and
// textures/block/turn_coordinator_2x2_module.png (owned by the desk source).
//   node blockbench/turn-coordinator-module-2x2/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const desk = exportBlockModel({
  projectUrl: new URL('turn_coordinator_2x2_desk.bbmodel', root), assetsUrl,
  model: 'turn_coordinator_2x2_desk', rotatable: { housing_slope: -22.5 },
});
const wall = exportBlockModel({
  projectUrl: new URL('turn_coordinator_2x2_wall.bbmodel', root), assetsUrl,
  model: 'turn_coordinator_2x2_wall', textures: 'verify',
});
console.log(`Exported turn_coordinator_2x2_desk: ${desk.cubes} cubes; _wall: ${wall.cubes} cubes.`);
