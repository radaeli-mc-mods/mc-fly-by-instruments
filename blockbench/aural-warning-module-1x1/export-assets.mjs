// Mechanical export of the saved Aural Warning Module sources (no regeneration).
// Writes models/block/aural_warning_module_1x1{,_speaking}.json (floor tables) and
// aural_warning_module_1x1_flat{,_speaking}.json (wall and ceiling tables), plus textures/block/aural_warning_module.png
// and aural_warning_module_speaking.png, owned by the floor source (the flat source must carry the same pixels).
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const assetsUrl = new URL(`../../src/main/resources/assets/${NS}/`, root);
const speaking = { _speaking: { aural_warning_module: 'aural_warning_module_speaking' } };
const floor = exportBlockModel({
  projectUrl: new URL('aural_warning_module_1x1.bbmodel', root), assetsUrl, model: 'aural_warning_module_1x1',
  variants: speaking,
});
const flat = exportBlockModel({
  projectUrl: new URL('aural_warning_module_1x1_flat.bbmodel', root), assetsUrl, model: 'aural_warning_module_1x1_flat',
  variants: speaking, textures: 'verify',
});
console.log(`Exported aural_warning_module_1x1: ${floor.cubes} cubes; aural_warning_module_1x1_flat: ${flat.cubes} cubes.`);
