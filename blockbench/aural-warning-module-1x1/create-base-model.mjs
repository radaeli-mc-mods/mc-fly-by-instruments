// Bootstrap of the Aural Warning Module 1x1 v1 (proposal A "Cabin Grille", approved 2026-12-11, see proposals/).
// Two sources, one 16 x 16 atlas, like the Attitude Indicator wedge and plate (guide §9.2):
//   aural_warning_module_1x1.bbmodel       floor tables: brass box standing on the far half, grille facing the pilot;
//   aural_warning_module_1x1_flat.bbmodel  wall and ceiling tables: the same box lying down, grille facing out.
// Both carry the idle atlas and the speaking atlas, which only lights the 2 px LED on the front strip of the base.
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint. Z low (north) is the panel's
// far side; the box sits on the north 3 rows so the LED strip on the south row stays in view (an off-centre piece,
// as the throat of the buzzer horn variant). Light from the north-west, outer edges in the dark end of each ramp.
// Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

const MAPS = {
  baseSide: checkMap('base side', ['zyyx'], 4, 1),
  // Front (south) row: the LED, dark lens when idle.
  baseTop: checkMap('base top', ['wxxw', 'xyyx', 'xyyx', '4MN2'], 4, 4),
  baseBottom: checkMap('base bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // Two dark slots around a brass slat: standing on the floor model, lying on the flat one.
  grille: checkMap('grille', ['xyyx', '6556', 'wxxw'], 4, 3),
  boxBack: checkMap('box back', ['5443', '4332', '3221'], 4, 3),
  boxSide: checkMap('box side', ['654', '543', '432'], 3, 3),
  boxTop: checkMap('box top', ['6776', '5665', '4554'], 4, 3),
  plateSideNS: checkMap('plate side n/s', ['6665', '4332'], 4, 2),
  plateSideEW: checkMap('plate side e/w', ['654', '432'], 3, 2),
};
// Speaking: the LED in light brass (caution amber of guide §9.4).
const SPEAKING = { baseTop: checkMap('base top speaking', ['wxxw', 'xyyx', 'xyyx', '4782'], 4, 4) };
const UV = {
  baseSide: [0, 0, 4, 1], baseTop: [4, 0, 8, 4], baseBottom: [8, 0, 12, 4],
  grille: [0, 4, 4, 7], boxBack: [4, 4, 8, 7], boxSide: [8, 4, 11, 7], boxTop: [12, 4, 16, 7],
  plateSideNS: [0, 7, 4, 9], plateSideEW: [4, 7, 7, 9],
};

function atlas(speaking) {
  const target = canvas(16, 16, 'w');
  for (const [key, map] of Object.entries({ ...MAPS, ...(speaking ? SPEAKING : {}) })) blit(target, map, UV[key][0], UV[key][1]);
  return target;
}

const f = (region, mirrored = false) => {
  let [u0, v0, u1, v1] = UV[region];
  if (mirrored) [u0, u1] = [u1, u0];
  return face(px(16, [u0, v0, u1, v1]), 0);
};
const base = () => cube('base', [6, 0, 6], [10, 1, 10], {
  north: f('baseSide'), south: f('baseSide'), east: f('baseSide'), west: f('baseSide'),
  up: f('baseTop'), down: f('baseBottom'),
}, 1);
const MODELS = {
  aural_warning_module_1x1: () => [base(), cube('box', [6, 1, 6], [10, 4, 9], {
    // West: u runs north -> south; east is mirrored to keep the lit edge at the top-left.
    south: f('grille'), north: f('boxBack'), west: f('boxSide'), east: f('boxSide', true), up: f('boxTop'),
  }, 2)],
  aural_warning_module_1x1_flat: () => [base(), cube('plate', [6, 1, 6], [10, 3, 9], {
    up: f('grille'), north: f('plateSideNS'), south: f('plateSideNS'), west: f('plateSideEW'), east: f('plateSideEW', true),
  }, 2)],
};

for (const [name, build] of Object.entries(MODELS)) {
  const elements = build();
  const textures = [
    texture('aural_warning_module', 16, { source: atlas(false), particle: true }),
    texture('aural_warning_module_speaking', 16, { source: atlas(true) }),
  ];
  writeProject(new URL(`${name}.bbmodel`, import.meta.url), {
    name, elements, groups: [group('aural_warning', [8, 0, 8], elements)], textures,
  });
  console.log(`Wrote ${name}.bbmodel: ${elements.length} cubes, ${textures.length} textures.`);
}
