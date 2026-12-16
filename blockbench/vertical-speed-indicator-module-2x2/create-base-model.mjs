// Bootstrap of the Vertical Speed Indicator 2x2 (2026-12-16): the Altimeter Module 2x2 housing
// (../altimeter-module-2x2/housing.mjs) with the VSI lens and a plain front (no alert LED). Writes
// vertical_speed_indicator_2x2_desk.bbmodel (wedge) and vertical_speed_indicator_2x2_wall.bbmodel (plate, and item).
// Refine in Blockbench afterwards; do NOT rerun over a refined source.
//   node blockbench/vertical-speed-indicator-module-2x2/create-base-model.mjs
import { texture, writeProject } from '../_tools/bbtools.mjs';
import { atlas, desk, wall, ironParticle, LENS, FRONT } from '../altimeter-module-2x2/housing.mjs';

const textures = () => [
  texture('vertical_speed_indicator_2x2_module', 32, { source: atlas(LENS.vsi, FRONT.plain) }),
  ironParticle(),
];
for (const [name, build] of [['vertical_speed_indicator_2x2_desk', desk], ['vertical_speed_indicator_2x2_wall', wall]]) {
  const { elements, groups } = build();
  writeProject(new URL(`${name}.bbmodel`, import.meta.url), { name, elements, groups, textures: textures() });
  console.log(`Wrote ${name}.bbmodel: ${elements.length} cubes.`);
}
