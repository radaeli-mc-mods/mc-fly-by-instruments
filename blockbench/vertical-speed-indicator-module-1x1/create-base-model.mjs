// Bootstrap of the Vertical Speed Indicator 1x1 v1 (proposal A "Vidro do Attitude", approved 2026-12-15, see
// ../altimeter-module-1x1/proposals/). Same housing as the Altimeter Module (../altimeter-module-1x1/housing.mjs)
// with a plain south face: the VSI has no alert LED. One source for every table mount.
// Refine in Blockbench afterwards; do NOT rerun over a refined source.
//   node blockbench/vertical-speed-indicator-module-1x1/create-base-model.mjs
import { texture, group, writeProject } from '../_tools/bbtools.mjs';
import { atlas, elements, FRONT } from '../altimeter-module-1x1/housing.mjs';

const name = 'vertical_speed_indicator_module_1x1';
const cubes = elements();
writeProject(new URL(`${name}.bbmodel`, import.meta.url), {
  name, elements: cubes, groups: [group('vertical_speed_indicator', [8, 0, 8], cubes)],
  textures: [texture('vertical_speed_indicator_module', 16, { source: atlas(FRONT.plain), particle: true })],
});
console.log(`Wrote ${name}.bbmodel: ${cubes.length} cubes, 1 texture.`);
