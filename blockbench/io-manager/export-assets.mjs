// Mechanical export of the saved io_manager.bbmodel (no regeneration).
//   node blockbench/io-manager/export-assets.mjs
// Writes models/block/io_manager.json and io_manager.png. The blockstate only turns the front.
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const result = exportBlockModel({
  projectUrl: new URL('io_manager.bbmodel', root),
  assetsUrl: new URL(`../../src/main/resources/assets/${NS}/`, root),
  model: 'io_manager',
});
console.log(`Exported io_manager: ${result.cubes} cube; ${result.textures.join(', ')}.`);
