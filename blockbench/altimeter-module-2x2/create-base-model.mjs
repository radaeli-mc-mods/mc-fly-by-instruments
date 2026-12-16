// Bootstrap of the Altimeter Module 2x2 (2026-12-16): altimeter_2x2_desk.bbmodel (wedge, tables that face up) and
// altimeter_2x2_wall.bbmodel (plate, wall and ceiling tables, and the item). Geometry and paint in housing.mjs.
// Two module textures: the alert atlas only lights the LED. Refine in Blockbench afterwards; do NOT rerun over a
// refined source.
//   node blockbench/altimeter-module-2x2/create-base-model.mjs
import { texture, writeProject } from '../_tools/bbtools.mjs';
import { atlas, desk, wall, ironParticle, LENS, FRONT } from './housing.mjs';

const textures = () => [
  texture('altimeter_2x2_module', 32, { source: atlas(LENS.altimeter, FRONT.ledOff) }),
  ironParticle(),
  texture('altimeter_2x2_module_alert', 32, { source: atlas(LENS.altimeter, FRONT.ledOn) }),
];
for (const [name, build] of [['altimeter_2x2_desk', desk], ['altimeter_2x2_wall', wall]]) {
  const { elements, groups } = build();
  writeProject(new URL(`${name}.bbmodel`, import.meta.url), { name, elements, groups, textures: textures() });
  console.log(`Wrote ${name}.bbmodel: ${elements.length} cubes.`);
}
