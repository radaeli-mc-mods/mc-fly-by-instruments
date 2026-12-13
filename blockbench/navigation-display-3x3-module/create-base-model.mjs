// Bootstrap of the Navigation Display (twin of the Attitude Indicator: same carcass, only the lens paint
// differs; proposal A of blockbench/navigation-display-module/proposals).
// 3x3 module (v1, same paint as the 2x2 v3). Writes
// navigation_display_3x3_desk.bbmodel (wedge, tables that face up) and navigation_display_3x3_wall.bbmodel (flat plate,
// wall and ceiling tables), sharing one 64 x 64 atlas. Same material line as the 2x2 (guide §9.3): painted industrial
// iron (ramp n..W, lit bevel on top and left, dark rim, brass rivets and a louvre on the sides only) and polished brass
// for the bezel, the visor and the plate rim. Size variants are models of their own, never stretched (guide §9.5):
// the regions are the 2x2 ones redrawn at the bigger sizes.
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8, 14 x 14 carcass (guide §9.2, 3-cell axis).
//
// The wedge keeps the 2x2 height of 12, so the top of the screen meets the top of the block and nothing reaches into
// the block above (the old v1 3x3 stood 16 tall). The extra room goes into WIDTH: the screen is 14 wide and 12 tall
// with a 12 x 10 lens (1 px frame), the wide display of the 3x3 (NavDisplayLayout.Frame.WIDE).
//
// Wedge profile (+Z is the pilot side), 5 cubes, nothing coplanar, nothing see-through:
//   - `base`: 14 x 2 x 12 plinth under the housing (the screen stands on the table itself);
//   - `housing`: 14 x 5 x 12 box behind the screen;
//   - `housing_slope`, the lid: 12 wide (1-unit ledge each side), 4 thick, turned 22.5 degrees about X around the back
//     top edge (z 1, y 7); it reaches y ~11.97 at the back of the screen (z 13), under the screen top (12). Its
//     underside and back stay in the housing, its front end is buried in the screen;
//   - `screen`: solid 14 x 12 x 2 block, frame + lens painted on the front (face at z 15);
//   - `visor`: brass lip 1 unit proud over the top of the frame.
// Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { texture, face, cube, group, writeProject, canvas, blit, checkMap, px } from '../_tools/bbtools.mjs';

const rep = (key, n) => key.repeat(n);
const SIZE = 64;
// --- Atlas (64 x 64, pixels = model units) -----------------------------------------------------
// Dark lens 12 x 10: medium rim, blue glint at the top left, deepest at the bottom right.
// Dark lens 12 x 10 with the ND's mark: a faint compass ring (Q), the brass lubber line at the top, a dim aircraft
// in the centre; blue glint at the top left, deepest at the bottom right as on the Attitude Indicator.
const lens = [
  rep('O', 12),
  'OYVMQ55QMMMO',
  'OVMQMMMMQMMO',
  'OMQMMMMMMQMO',
  'OMQMMVVMMQMO',
  'OMQMMMMMMQMO',
  'OMMQMMMMQMLO',
  'OMMMQQQQMLLO',
  'OMMMMMMMLLLO',
  rep('O', 12),
];
// Polished brass frame 14 x 12 around the lens: brightest top and left, warm shade bottom and right.
const screenFace = [
  rep('8', 13) + '7',
  ...lens.map(row => '7' + row + '4'),
  '5' + rep('3', 12) + '2',
];
// The plate's top: the same lens in a 14 x 14 frame, 2 px above and below it (the lens is wider than tall).
const plateFace = [
  rep('8', 13) + '7',
  '8' + rep('7', 12) + '4',
  ...lens.map(row => '7' + row + '4'),
  '5' + rep('4', 12) + '3',
  '5' + rep('3', 12) + '2',
];
// Painted iron side panel, 5 rows: lit top edge, rivets (6) at the ends of the louvre (dark slot over a lit lip),
// dark seam at the bottom where the plinth's lit edge starts.
const panel = width => [
  rep('W', width - 1) + 'v',
  'v6' + rep('q', width - 4) + '6o',
  'vq' + rep('w', width - 4) + 'qo',
  'v6' + rep('v', width - 4) + '6o',
  rep('n', width),
];
const MAPS = {
  screenFace,                                                             // wedge front
  plateFace,                                                              // plate top
  // Iron back (row 0 is the top edge); only its top rows and the side columns show over the lid.
  screenBack: ['o' + rep('W', 12) + 'o', ...Array.from({ length: 11 }, () => 'v' + rep('q', 12) + 'p')],
  // Lid top, back (row 0) to front: plain iron, lit back lip and bevel only; the last row is buried in the screen.
  lidTop: ['n' + rep('W', 10) + 'n', ...Array.from({ length: 11 }, () => 'nv' + rep('q', 8) + 'pn'), 'n' + rep('p', 10) + 'n'],
  // Screen sides: iron behind, the brass lip in front. West u runs back -> front, east u front -> back.
  screenWest: ['W8', ...Array.from({ length: 10 }, () => 'v7'), 'o5'],
  screenEast: ['6q', ...Array.from({ length: 10 }, () => '4o'), '3n'],
  housingSide: panel(12),
  // The back stays plain (bevel only).
  housingBack: [rep('W', 13) + 'v', ...Array.from({ length: 3 }, () => 'vq' + rep('q', 10) + 'qo'), rep('n', 14)],
  lidSide: [rep('W', 13), rep('v', 13), rep('q', 13), rep('p', 13)],
  screenTop: ['o' + rep('W', 12) + 'v', rep('7', 13) + '6'],              // back row iron, front row brass
  baseFront: ['W' + rep('v', 12) + 'p', rep('n', 14)],
  baseSide: ['W' + rep('v', 10) + 'p', rep('n', 12)],
  // Only the 1-unit ledges beside the lid show: lit on both sides (they face up).
  housingTop: Array.from({ length: 12 }, () => 'W' + rep('o', 12) + 'v'),
  baseDown: [rep('n', 14), ...Array.from({ length: 10 }, () => 'n' + rep('o', 12) + 'n'), rep('n', 14)],
  plateDown: [rep('n', 14), ...Array.from({ length: 12 }, () => 'n' + rep('o', 12) + 'n'), rep('n', 14)],
  visorFront: [rep('7', 13) + '5'],
  visorTop: [rep('8', 13) + '7'],
  visorUnder: ['3' + rep('2', 12) + '1'],
  visorWest: ['7'],
  visorEast: ['4'],
  plateLit: [rep('7', 13) + '5'],
  plateShaded: ['5' + rep('4', 12) + '3'],
};
export const UV = {
  screenFace: [0, 0, 14, 12], screenBack: [14, 0, 28, 12], lidTop: [28, 0, 40, 13],
  screenWest: [40, 0, 42, 12], screenEast: [42, 0, 44, 12], plateFace: [44, 0, 58, 14],
  housingSide: [0, 14, 12, 19], housingBack: [12, 14, 26, 19], lidSide: [26, 14, 39, 18],
  screenTop: [0, 19, 14, 21], baseFront: [14, 19, 28, 21], baseSide: [28, 19, 40, 21],
  housingTop: [0, 22, 14, 34], baseDown: [14, 22, 28, 34], plateDown: [28, 22, 42, 36],
  visorFront: [44, 14, 58, 15], visorTop: [44, 15, 58, 16], visorUnder: [44, 16, 58, 17],
  visorWest: [58, 14, 59, 15], visorEast: [59, 14, 60, 15],
  plateLit: [44, 17, 58, 18], plateShaded: [44, 18, 58, 19],
};
function atlas() {
  const img = canvas(SIZE, SIZE, 'n');
  for (const [name, map] of Object.entries(MAPS)) {
    const [u0, v0, u1, v1] = UV[name];
    blit(img, checkMap(name, map, u1 - u0, v1 - v0), u0, v0);
  }
  return img;
}

// Create's assets are All Rights Reserved: industrial iron is referenced by id, only as the particle texture.
const textures = () => [
  texture('navigation_display_3x3_module', SIZE, { source: atlas() }),               // 0
  texture('industrial_iron_block', 16, { namespace: 'create', particle: true,
    relativePath: '../../reference/create-textures/industrial_iron_block.png' }),      // 1 (particle only)
];
// The project shares one 32-unit UV space: a 64 px atlas has its UVs halved.
const A = name => face(px(SIZE, UV[name]), 0);

// --- Wedge (tables that face up) ---------------------------------------------------------------
{
  const slope = cube('housing_slope', [2, 3, 1], [14, 7, 14], { up: A('lidTop'), east: A('lidSide'), west: A('lidSide') });
  slope.rotation = [-22.5, 0, 0];
  slope.origin = [8, 7, 1];                       // the back top edge: the lid rises toward the screen
  const elements = [
    // The plinth's front meets the screen: no south face.
    cube('base', [1, 0, 1], [15, 2, 13], { north: A('baseFront'), east: A('baseSide'), west: A('baseSide'),
      down: A('baseDown') }),
    cube('housing', [1, 2, 1], [15, 7, 13], { north: A('housingBack'), east: A('housingSide'), west: A('housingSide'),
      up: A('housingTop') }),
    slope,
    cube('screen', [1, 0, 13], [15, 12, 15], { south: A('screenFace'), up: A('screenTop'), west: A('screenWest'),
      east: A('screenEast'), north: A('screenBack') }, 3),
    cube('visor', [1, 11, 15], [15, 12, 16], { south: A('visorFront'), up: A('visorTop'), down: A('visorUnder'),
      west: A('visorWest'), east: A('visorEast') }, 3),
  ];
  const groups = [
    group('housing', [8, 0, 8], elements.slice(0, 3)),
    group('display', [8, 6, 15], elements.slice(3, 5), 3),
  ];
  writeProject(new URL('navigation_display_3x3_desk.bbmodel', import.meta.url),
    { name: 'navigation_display_3x3_desk', elements, groups, textures: textures() });
  console.log(`Wrote navigation_display_3x3_desk.bbmodel: ${elements.length} cubes.`);
}

// --- Plate (wall and ceiling tables) -----------------------------------------------------------
{
  const ring = { north: A('baseFront'), south: A('baseFront'), east: A('baseFront'), west: A('baseFront') };
  const elements = [
    cube('housing', [1, 0, 1], [15, 2, 15], { ...ring, down: A('plateDown') }),
    cube('screen', [1, 2, 1], [15, 3, 15], { up: A('plateFace'), north: A('plateLit'), west: A('plateLit'),
      south: A('plateShaded'), east: A('plateShaded') }, 3),
  ];
  const groups = [group('housing', [8, 0, 8], elements.slice(0, 1)), group('display', [8, 2, 8], elements.slice(1), 3)];
  writeProject(new URL('navigation_display_3x3_wall.bbmodel', import.meta.url),
    { name: 'navigation_display_3x3_wall', elements, groups, textures: textures() });
  console.log(`Wrote navigation_display_3x3_wall.bbmodel: ${elements.length} cubes.`);
}
