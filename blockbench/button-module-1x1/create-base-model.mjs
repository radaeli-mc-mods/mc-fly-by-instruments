// Bootstrap of the v2.1 pushbutton module 1x1. Writes button_module_1x1.bbmodel.
// Square dark-metal housing with a 1 px brass bezel and a 2x2x2 redstone button cap that
// depresses by 1 unit and lights up when pressed (guide §9.2–9.4).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 4 x 4 footprint.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

const MAPS = {
  housingSide: checkMap('housing side', ['zzyx', 'xxxw'], 4, 2),
  housingTop: checkMap('housing top', ['6554', '5ww3', '5ww3', '4332'], 4, 4),
  housingBottom: checkMap('housing bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // Unpressed: dark redstone off-state; pressed: bright redstone on-state.
  capSideOff: checkMap('cap side off', ['ts', 'sr'], 2, 2),
  capTopOff: checkMap('cap top off', ['ts', 'sr'], 2, 2),
  capSideOn: checkMap('cap side on', ['UT', 'TS'], 2, 2),
  capTopOn: checkMap('cap top on', ['UT', 'TS'], 2, 2),
};

const UV = {
  housingSide: [0, 0, 4, 2],
  housingTop: [4, 0, 8, 4],
  housingBottom: [8, 0, 12, 4],
  capSide: [0, 4, 2, 6],
  capTop: [2, 4, 4, 6],
};

function buildAtlas(pressed) {
  const img = canvas(16, 16, 'w');
  blit(img, MAPS.housingSide, UV.housingSide[0], UV.housingSide[1]);
  blit(img, MAPS.housingTop, UV.housingTop[0], UV.housingTop[1]);
  blit(img, MAPS.housingBottom, UV.housingBottom[0], UV.housingBottom[1]);
  blit(img, pressed ? MAPS.capSideOn : MAPS.capSideOff, UV.capSide[0], UV.capSide[1]);
  blit(img, pressed ? MAPS.capTopOn : MAPS.capTopOff, UV.capTop[0], UV.capTop[1]);
  return img;
}

const textures = [
  texture('button_module', 16, { source: buildAtlas(false), particle: true }),
  texture('button_module_on', 16, { source: buildAtlas(true) }),
];

const uv = region => px(16, UV[region]);
const sides = region => Object.fromEntries(['north', 'south', 'east', 'west'].map(s => [s, face(uv(region), 0)]));

const housing = [
  cube('housing', [6, 0, 6], [10, 2, 10], {
    ...sides('housingSide'),
    up: face(uv('housingTop'), 0),
    down: face(uv('housingBottom'), 0),
  }, 1),
];

const cap = [
  // No down face: slides 1 unit into the housing when pressed.
  cube('button_cap', [7, 2, 7], [9, 4, 9], {
    ...sides('capSide'),
    up: face(uv('capTop'), 0),
  }, 4),
];

const groups = [
  group('housing', [8, 0, 8], housing, 1),
  group('cap', [8, 2, 8], cap, 4),
];

writeProject(new URL('button_module_1x1.bbmodel', import.meta.url), {
  name: 'button_module_1x1',
  elements: [...housing, ...cap],
  groups,
  textures,
});
console.log(`Wrote button_module_1x1.bbmodel: ${housing.length + cap.length} cubes, ${textures.length} textures.`);
