// Bootstrap of the Altimeter Module 1x1 v1 (proposal A "Vidro do Attitude", approved 2026-12-15, see proposals/).
// One source for every table mount, two textures: the alert atlas only lights the 2 px LED on the base's south face.
// Geometry and the shared pixel maps live in housing.mjs (the Vertical Speed Indicator uses the same housing).
// Refine in Blockbench afterwards; do NOT rerun over a refined source.
//   node blockbench/altimeter-module-1x1/create-base-model.mjs
import { texture, group, writeProject } from '../_tools/bbtools.mjs';
import { atlas, elements, FRONT } from './housing.mjs';

const name = 'altimeter_module_1x1';
const cubes = elements();
writeProject(new URL(`${name}.bbmodel`, import.meta.url), {
  name, elements: cubes, groups: [group('altimeter', [8, 0, 8], cubes)],
  textures: [
    texture('altimeter_module', 16, { source: atlas(FRONT.ledOff), particle: true }),
    texture('altimeter_module_alert', 16, { source: atlas(FRONT.ledOn) }),
  ],
});
console.log(`Wrote ${name}.bbmodel: ${cubes.length} cubes, 2 textures.`);
