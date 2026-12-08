// Bootstrap of the button 1x1 shape variant `mushroom` (guide §9.6): an emergency mushroom button.
// A low 4x4x1 dark-metal plate with a brass rim, and the cap group: a 2x2x2 dark-metal neck under a wide 4x4x1
// redstone cap, dark at rest (_cap_off) and lit when pressed (_cap_on); the renderer sinks the cap group 1 unit.
// Pressed, the cap still floats 1 unit above the plate (no coplanar faces) and the neck slides into the plate.
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint, 4 high (guide §9.2).
// Writes button_module_1x1_mushroom.bbmodel. Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../../_tools/bbtools.mjs';
import { ownTexture } from '../../../_tools/shape-variants.mjs';

const VARIANT = 'mushroom';
// --- Two 16 x 16 atlases, 1 texel = 1 unit (only the cap regions change when pressed); light from the north-west
const MAPS = {
  plateSide: checkMap('plate side', ['zyyx'], 4, 1),
  plateTop: checkMap('plate top', ['6554', '5wx3', '5xw3', '4332'], 4, 4),
  plateBottom: checkMap('plate bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  neckSide: checkMap('neck side', ['zy', 'yx'], 2, 2),
  // Cap: a domed top (lit north-west rim, deep centre, dark south-east rim) and a 1-high edge.
  capTopOff: checkMap('cap top off', ['sssr', 'stsr', 'ssrr', 'rrrr'], 4, 4),
  capTopOn: checkMap('cap top on', ['TTTS', 'TUTS', 'TTSS', 'SSSR'], 4, 4),
  capSideOff: checkMap('cap side off', ['ssrr'], 4, 1),
  capSideOn: checkMap('cap side on', ['TTSS'], 4, 1),
  // Underside of the cap around the neck, in shadow.
  capBottomOff: checkMap('cap bottom off', ['rrrr', 'rrrr', 'rrrr', 'rrrr'], 4, 4),
  capBottomOn: checkMap('cap bottom on', ['RRRR', 'RRRR', 'RRRR', 'RRRR'], 4, 4),
};
const UV = {
  plateSide: [0, 0, 4, 1], plateTop: [4, 0, 8, 4], plateBottom: [8, 0, 12, 4],
  neckSide: [0, 4, 2, 6], capTop: [4, 4, 8, 8], capSide: [0, 6, 4, 7], capBottom: [8, 4, 12, 8],
};
function atlas(pressed) {
  const img = canvas(16, 16, 'w');
  for (const [region, [x, y]] of Object.entries(UV)) {
    const key = region.startsWith('cap') ? `${region}${pressed ? 'On' : 'Off'}` : region;
    blit(img, MAPS[key], x, y);
  }
  return img;
}
const textures = [
  ownTexture(VARIANT, 'button_module', atlas(false), { particle: true }),
  ownTexture(VARIANT, 'button_module_on', atlas(true)),
];
const uv = region => px(16, UV[region]);
const sides = region => Object.fromEntries(['north', 'south', 'east', 'west'].map(s => [s, face(uv(region), 0)]));

const housing = [
  cube('housing', [6, 0, 6], [10, 1, 10], { ...sides('plateSide'), up: face(uv('plateTop'), 0), down: face(uv('plateBottom'), 0) }, 1),
];
const cap = [
  // Neck: no top (under the cap) and no bottom (slides into the plate when pressed).
  cube('button_neck', [7, 1, 7], [9, 3, 9], sides('neckSide'), 2),
  cube('button_cap', [6, 3, 6], [10, 4, 10], { ...sides('capSide'), up: face(uv('capTop'), 0), down: face(uv('capBottom'), 0) }, 4),
];
const groups = [group('housing', [8, 0, 8], housing, 1), group('cap', [8, 2, 8], cap, 4)];
writeProject(new URL('button_module_1x1_mushroom.bbmodel', import.meta.url),
  { name: 'button_module_1x1_mushroom', elements: [...housing, ...cap], groups, textures });
console.log(`Wrote button_module_1x1_mushroom.bbmodel: ${housing.length + cap.length} cubes, ${textures.length} textures.`);
