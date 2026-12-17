// Bootstrap of the Turn Coordinator 1x1 (2026-12-17): the Altimeter Module housing (../altimeter-module-1x1/housing.mjs)
// with the plain south face of the VSI (no alert LED). The live dial is drawn by TurnCoordinatorDisplayLayout over
// the lens. Flat source (wall and ceiling tables) and desk wedge (floor tables) share one atlas. Refine in Blockbench
// afterwards; do NOT rerun over a refined source.
//   node blockbench/turn-coordinator-module-1x1/create-base-model.mjs
import { texture, group, writeProject } from '../_tools/bbtools.mjs';
import { atlas, elements, deskElements, FRONT } from '../altimeter-module-1x1/housing.mjs';

for (const [name, cubes] of [['turn_coordinator_module_1x1', elements()],
  ['turn_coordinator_module_1x1_desk', deskElements()]]) {
  writeProject(new URL(`${name}.bbmodel`, import.meta.url), {
    name, elements: cubes, groups: [group('turn_coordinator', [8, 0, 8], cubes)],
    textures: [texture('turn_coordinator_module', 16, { source: atlas(FRONT.plain), particle: true })],
  });
  console.log(`Wrote ${name}.bbmodel: ${cubes.length} cubes, 1 texture.`);
}
