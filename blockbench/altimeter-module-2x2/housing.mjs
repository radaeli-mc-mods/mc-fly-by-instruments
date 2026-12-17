// Shared housing of the Altimeter Module 2x2, the Vertical Speed Indicator 2x2 (2026-12-16) and the Turn Coordinator 2x2
// (2026-12-17): the Attitude
// Indicator / Navigation Display 2x2 carcass (v3 paint, copied from navigation-display-module/create-base-model.mjs)
// with its own lens paint and, on the altimeter, the 2 px altitude-alert LED on the south face of the plinth (wedge)
// or of the housing (plate): dark lens off, light brass on (caution amber, guide §9.4), lit only by a texture swap.
// One 32 x 32 atlas per module, shared by the wedge (floor tables) and the plate (wall and ceiling tables).
// Material line of the Avionics Computer (guide §9.3): painted industrial iron and polished brass. The screen is ONE
// cube with the 1 px frame painted around a dark 8 x 8 lens (the renderer paints the display over it).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 10 x 10 carcass (guide §9.2, 2-cell axis).
// Wedge profile (+Z is the pilot side): base 10x2x10, housing 10x6x8, housing_slope (lid turned 22.5 degrees about
// X, guide §3 exception), screen 10x10x2, visor. Plate: housing 10x2x10 + screen 10x1x10.
// Refine in Blockbench afterwards; do NOT rerun the bootstraps over a refined source.
import { texture, face, cube, group, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

const rep = (key, n) => key.repeat(n);
// Dark round dial 8 x 8: a faint ring (Q/N), a dim hub, blue glint at the top left, deepest at the bottom right.
// The renderer draws the live dial over it; this is what the lens shows in the inventory and before the first frame.
export const LENS = {
  altimeter: [
    'OOOOOOOO',
    'OYNQQNMO',
    'ONQMM5NO',
    'OQMMMMQO',
    'OQMMVMQO',
    'ONQMMQLO',
    'OMNQQNLO',
    'OOOOOOOO',
  ],
  // VSI: the same ring with the zero index at 9 o'clock in brass.
  vsi: [
    'OOOOOOOO',
    'OYNQQNMO',
    'ONQMMQNO',
    'O5MMMMQO',
    'OQMMVMQO',
    'ONQMMQLO',
    'OMNQQNLO',
    'OOOOOOOO',
  ],
  // Turn Coordinator: brass wings across the middle (the miniature aircraft, level) and the inclinometer tube below,
  // the ball dark in its centre.
  turn: [
    'OOOOOOOO',
    'OYNQQNMO',
    'ONMMMMNO',
    'O556655O',
    'OQMVVMQO',
    'ONVLLVNO',
    'OMNQQNLO',
    'OOOOOOOO',
  ],
};
// South face of the plinth (wedge) or housing (plate), 10 x 2: lit top edge, dark seam; the LED sits on the lit row.
export const FRONT = {
  plain: ['W' + rep('v', 8) + 'p', rep('n', 10)],
  ledOff: ['W' + rep('v', 5) + 'MN' + 'vp', rep('n', 10)],
  ledOn: ['W' + rep('v', 5) + '78' + 'vp', rep('n', 10)],
};
/** Atlas rect of the LED (x, y, w, h): finishes must keep it. */
export const LED_RECT = [26, 21, 2, 1];
const screenFace = lens => [
  rep('8', 9) + '7',
  ...lens.map(row => '7' + row + '4'),
  '5' + rep('3', 8) + '2',
];
const panel = width => [
  rep('W', width - 1) + 'v',
  'v6' + rep('q', width - 4) + '6o',
  'vq' + rep('w', width - 4) + 'qo',
  'vq' + rep('v', width - 4) + 'qo',
  'v6' + rep('q', width - 4) + '6o',
  rep('n', width),
];
const MAPS = {
  screenBack: ['o' + rep('W', 8) + 'o', ...Array.from({ length: 9 }, () => 'v' + rep('q', 8) + 'p')],
  lidTop: ['n' + rep('W', 6) + 'n', ...Array.from({ length: 7 }, () => 'nvqqqqpn'), 'nppppppn'],
  screenWest: ['W8', ...Array.from({ length: 8 }, () => 'v7'), 'o5'],
  screenEast: ['6q', ...Array.from({ length: 8 }, () => '4o'), '3n'],
  housingSide: panel(8),
  housingBack: ['W' + rep('W', 8) + 'v', ...Array.from({ length: 4 }, () => 'vq' + rep('q', 6) + 'qo'), rep('n', 10)],
  lidSide: [rep('W', 9), rep('v', 9), rep('q', 9), rep('p', 9)],
  screenTop: ['o' + rep('W', 8) + 'v', rep('7', 9) + '6'],
  baseSide: ['W' + rep('v', 8) + 'p', rep('n', 10)],
  housingTop: Array.from({ length: 8 }, () => 'W' + rep('o', 8) + 'v'),
  baseDown: [rep('n', 10), ...Array.from({ length: 8 }, () => 'n' + rep('o', 8) + 'n'), rep('n', 10)],
  visorFront: [rep('7', 9) + '5'],
  visorTop: [rep('8', 9) + '7'],
  visorUnder: ['3' + rep('2', 8) + '1'],
  visorWest: ['7'],
  visorEast: ['4'],
  plateLit: [rep('7', 9) + '5'],
  plateShaded: ['5' + rep('4', 8) + '3'],
};
export const UV = {
  screenFace: [0, 0, 10, 10], screenBack: [10, 0, 20, 10], lidTop: [20, 0, 28, 9],
  screenWest: [28, 0, 30, 10], screenEast: [30, 0, 32, 10],
  housingSide: [0, 10, 8, 16], housingBack: [8, 10, 18, 16], lidSide: [18, 10, 27, 14], screenTop: [18, 14, 28, 16],
  baseSide: [0, 16, 10, 18], housingTop: [0, 18, 10, 26], baseDown: [10, 16, 20, 26],
  visorFront: [20, 16, 30, 17], visorTop: [20, 17, 30, 18], visorUnder: [20, 18, 30, 19],
  visorWest: [30, 16, 31, 17], visorEast: [31, 16, 32, 17],
  plateLit: [20, 19, 30, 20], plateShaded: [20, 20, 30, 21], front: [20, 21, 30, 23],
};
/** The 32 x 32 atlas with this lens and front strip. */
export function atlas(lens, front) {
  const img = canvas(32, 32, 'n');
  for (const [name, map] of Object.entries({ ...MAPS, screenFace: screenFace(lens), front })) {
    const [u0, v0, u1, v1] = UV[name];
    blit(img, checkMap(name, map, u1 - u0, v1 - v0), u0, v0);
  }
  return img;
}

/** Create's assets are All Rights Reserved: industrial iron is referenced by id, only as the particle texture. */
export const ironParticle = () => texture('industrial_iron_block', 16, { namespace: 'create', particle: true,
  relativePath: '../../reference/create-textures/industrial_iron_block.png' });

const A = name => face(UV[name], 0);
const sides = (side, south) => ({ north: A(side), south: A(south), east: A(side), west: A(side) });

/** Wedge for tables that face up; lens = screen.south at z 13, centre y 7 (AttitudeDisplayRenderer.Lens.SQUARE). */
export function desk() {
  const slope = cube('housing_slope', [4, 4, 3], [12, 8, 12], { up: A('lidTop'), east: A('lidSide'), west: A('lidSide') });
  slope.rotation = [-22.5, 0, 0];
  slope.origin = [8, 8, 3];
  const elements = [
    cube('base', [3, 0, 3], [13, 2, 13], { ...sides('baseSide', 'front'), down: A('baseDown') }),
    cube('housing', [3, 2, 3], [13, 8, 11], { north: A('housingBack'), east: A('housingSide'), west: A('housingSide'),
      up: A('housingTop') }),
    slope,
    cube('screen', [3, 2, 11], [13, 12, 13], { south: A('screenFace'), up: A('screenTop'), west: A('screenWest'),
      east: A('screenEast'), north: A('screenBack') }, 3),
    cube('visor', [3, 11, 13], [13, 12, 14], { south: A('visorFront'), up: A('visorTop'), down: A('visorUnder'),
      west: A('visorWest'), east: A('visorEast') }, 3),
  ];
  return { elements, groups: [group('housing', [8, 0, 8], elements.slice(0, 3)),
    group('display', [8, 7, 13], elements.slice(3, 5), 3)] };
}

/** Plate for wall and ceiling tables; lens = screen.up at y 3, centred on X/Z 8. */
export function wall() {
  const elements = [
    cube('housing', [3, 0, 3], [13, 2, 13], { ...sides('baseSide', 'front'), down: A('baseDown') }),
    cube('screen', [3, 2, 3], [13, 3, 13], { up: A('screenFace'), north: A('plateLit'), west: A('plateLit'),
      south: A('plateShaded'), east: A('plateShaded') }, 3),
  ];
  return { elements, groups: [group('housing', [8, 0, 8], elements.slice(0, 1)),
    group('display', [8, 2, 8], elements.slice(1), 3)] };
}
