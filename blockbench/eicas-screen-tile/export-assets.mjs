// Mechanical export of the saved EICAS Screen Tile sources (no regeneration).
// Writes models/block/eicas_tile.json and textures/block/eicas_frame.png (the lone tile, and the atlas the renderer
// builds the fused 9-slice carcass from: EicasFrameMesh), models/block/eicas_screen_tile_item.json and
// textures/block/eicas_screen_tile_item.png. models/item/eicas_screen_tile.json inherits the item model and hands the
// table its tile through custom_model_data 1.
//   node blockbench/eicas-screen-tile/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
for (const model of ['eicas_tile', 'eicas_screen_tile_item']) {
  const result = exportBlockModel({ projectUrl: new URL(`${model}.bbmodel`, root), assetsUrl, model });
  console.log(`Exported ${model}: ${result.cubes} cubes; ${result.textures.join(', ')}.`);
}
