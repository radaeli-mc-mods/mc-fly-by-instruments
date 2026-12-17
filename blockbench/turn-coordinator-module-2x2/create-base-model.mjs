// Bootstrap of the Turn Coordinator 2x2 (2026-12-17): the Altimeter Module 2x2 housing
// (../altimeter-module-2x2/housing.mjs) with the turn lens (LENS.turn: level wings and the inclinometer tube) and a
// plain front (no alert LED). Writes turn_coordinator_2x2_desk.bbmodel (wedge) and turn_coordinator_2x2_wall.bbmodel
// (plate). Refine in Blockbench afterwards; do NOT rerun over a refined source.
//   node blockbench/turn-coordinator-module-2x2/create-base-model.mjs
import { texture, writeProject } from '../_tools/bbtools.mjs';
import { atlas, desk, wall, ironParticle, LENS, FRONT } from '../altimeter-module-2x2/housing.mjs';

const textures = () => [
  texture('turn_coordinator_2x2_module', 32, { source: atlas(LENS.turn, FRONT.plain) }),
  ironParticle(),
];
for (const [name, build] of [['turn_coordinator_2x2_desk', desk], ['turn_coordinator_2x2_wall', wall]]) {
  const { elements, groups } = build();
  writeProject(new URL(`${name}.bbmodel`, import.meta.url), { name, elements, groups, textures: textures() });
  console.log(`Wrote ${name}.bbmodel: ${elements.length} cubes.`);
}
