// Mechanical export of the saved system_probe.bbmodel (no regeneration).
// Writes models/block/system_probe.json and system_probe.png.
import { exportBlockModel, NS } from '../_tools/bbtools.mjs';

const root = new URL('./', import.meta.url);
const result = exportBlockModel({
  projectUrl: new URL('system_probe.bbmodel', root),
  assetsUrl: new URL(`../../src/main/resources/assets/${NS}/`, root),
  model: 'system_probe',
});
console.log(`Exported system_probe: ${result.cubes} cubes; ${result.textures.join(', ')}.`);
