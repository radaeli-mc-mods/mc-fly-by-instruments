// Mechanical export of the saved altitude instrument item sources (no regeneration).
// Writes models/block/<model>.json for altimeter_item, altimeter_2x2_item, vertical_speed_indicator_item and
// vertical_speed_indicator_2x2_item, turn_coordinator_item and turn_coordinator_2x2_item, and
// textures/block/altimeter_item.png, vertical_speed_indicator_item.png and turn_coordinator_item.png
// (owned by the round 1x1 source; the square 2x2 source must carry the same pixels).
// models/item/<module>.json inherits these and hands the table renderer its housings through custom_model_data.
//   node blockbench/altitude-instrument-items/export-assets.mjs
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
for (const [model, textures] of [['altimeter_item', 'write'], ['altimeter_2x2_item', 'verify'],
  ['vertical_speed_indicator_item', 'write'], ['vertical_speed_indicator_2x2_item', 'verify'],
  ['turn_coordinator_item', 'write'], ['turn_coordinator_2x2_item', 'verify'],
  ['attitude_indicator_3x3_item', 'write'], ['navigation_display_item', 'write'], ['navigation_display_3x3_item', 'verify']]) {
  const result = exportBlockModel({ projectUrl: new URL(`${model}.bbmodel`, root), assetsUrl, model, textures });
  console.log(`Exported ${model}: ${result.cubes} cubes; ${result.textures.join(', ')}.`);
}
