// Bootstrap of the Altimeter Module 1x1 (proposal A "Vidro do Attitude", approved 2026-12-15, see proposals/).
// Two sources sharing one atlas: altimeter_module_1x1 (flat, wall and ceiling tables, and the item) and
// altimeter_module_1x1_desk (upright wedge for floor tables, 2026-12-16). Two textures each: the alert atlas only
// lights the 2 px LED on the base's south face. Geometry and pixel maps live in housing.mjs (the Vertical Speed
// Indicator uses the same housing). Refine in Blockbench afterwards; do NOT rerun over a refined source.
//   node blockbench/altimeter-module-1x1/create-base-model.mjs
import { texture, group, writeProject } from '../_tools/bbtools.mjs';
import { atlas, elements, deskElements, FRONT } from './housing.mjs';

for (const [name, cubes] of [['altimeter_module_1x1', elements()], ['altimeter_module_1x1_desk', deskElements()]]) {
  writeProject(new URL(`${name}.bbmodel`, import.meta.url), {
    name, elements: cubes, groups: [group('altimeter', [8, 0, 8], cubes)],
    textures: [
      texture('altimeter_module', 16, { source: atlas(FRONT.ledOff), particle: true }),
      texture('altimeter_module_alert', 16, { source: atlas(FRONT.ledOn) }),
    ],
  });
  console.log(`Wrote ${name}.bbmodel: ${cubes.length} cubes, 2 textures.`);
}
