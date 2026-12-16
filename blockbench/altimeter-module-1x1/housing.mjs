// Shared housing of the Altimeter Module and the Vertical Speed Indicator 1x1 (proposal A "Vidro do Attitude",
// chosen 2026-12-15, see proposals/). One model for floor, wall and ceiling tables: a dark-metal base 4x4x1 and a
// glass block 4x4x1 whose top is the whole 4x4 lens; the brass rim is the band of the glass block's sides (like the
// dial 1x1). The renderer draws the screen over the lens (guide §9.4). The two modules differ only in the base's
// south face: the altimeter carries the 2 px altitude-alert LED (dark lens off, light brass on, caution amber §9.4).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8. Light from the north-west, outer edges in the
// dark end of each ramp. Used by both create-base-model.mjs scripts; refine in Blockbench afterwards.
// Floor tables draw the desk wedge (deskElements) from the same atlas; wall and ceiling tables the flat model.
import { face, cube, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

const MAPS = {
  // Sides of the base. West: u runs north -> south; north/east are drawn mirrored so the lit end stays north-west.
  baseLit: checkMap('base lit side', ['zyyx'], 4, 1),
  baseShade: checkMap('base shaded side', ['yxxw'], 4, 1),
  // Brass rim of the glass block: light on the north and west sides, darker on the south and east.
  rimLit: checkMap('rim lit side', ['6554'], 4, 1),
  rimShade: checkMap('rim shaded side', ['5443'], 4, 1),
  // Dark lens: mid-tone border, light top-left, one blue glint (guide §8.3). The screen covers it when drawn.
  lens: checkMap('lens', ['VQON', 'QYNM', 'ONML', 'NMLL'], 4, 4),
  bottom: checkMap('bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
  // --- Desk wedge (floor tables): a dark-metal box behind an upright screen block (see deskElements). ---
  // Box sides, 3 deep x 3 tall: lit top row, darkest bottom; west u runs north -> south.
  boxLit: checkMap('box lit side', ['zzy', 'yyx', 'xxw'], 3, 3),
  boxShade: checkMap('box shaded side', ['yyx', 'xxw', 'xww'], 3, 3),
  boxBack: checkMap('box back', ['yyyx', 'xxxw', 'xxww'], 4, 3),
  // Box top (row 0 north): faces up, lit from the north-west.
  boxTop: checkMap('box top', ['zzzy', 'zyyx', 'yyxx'], 4, 3),
  // Upright screen block: brass rim on its sides and top (like the flat glass block), dark metal behind.
  screenLit: checkMap('screen lit side', ['6', '5', '5', '4'], 1, 4),
  screenShade: checkMap('screen shaded side', ['5', '4', '4', '3'], 1, 4),
  screenTop: checkMap('screen top', ['7665'], 4, 1),
  screenBack: checkMap('screen back', ['yyyx', 'xxxw', 'xxxw', 'xxxw'], 4, 4),
};
// South face of the base, towards the pilot: plain on the VSI, LED on the altimeter.
export const FRONT = {
  plain: checkMap('front plain', ['xxxw'], 4, 1),
  ledOff: checkMap('front LED off', ['xMNw'], 4, 1),
  ledOn: checkMap('front LED on', ['x78w'], 4, 1),
};
const UV = {
  baseLit: [0, 0, 4, 1], baseShade: [4, 0, 8, 1], front: [8, 0, 12, 1],
  rimLit: [0, 1, 4, 2], rimShade: [4, 1, 8, 2], lens: [0, 2, 4, 6], bottom: [4, 2, 8, 6],
  boxLit: [8, 1, 11, 4], boxShade: [11, 1, 14, 4], screenLit: [14, 1, 15, 5], screenShade: [15, 1, 16, 5],
  boxBack: [8, 4, 12, 7], boxTop: [12, 5, 16, 8], screenTop: [0, 6, 4, 7], screenBack: [4, 6, 8, 10],
};

/** The 16x16 atlas with this front strip. */
export function atlas(front) {
  const target = canvas(16, 16, 'w');
  for (const [key, map] of Object.entries({ ...MAPS, front })) blit(target, map, UV[key][0], UV[key][1]);
  return target;
}

const f = (region, mirrored = false) => {
  let [u0, v0, u1, v1] = UV[region];
  if (mirrored) [u0, u1] = [u1, u0];
  return face(px(16, [u0, v0, u1, v1]), 0);
};

/** Cube names are a contract with AltitudeInstrumentAssetsTest; the lens is glass.up at y 2. */
export const elements = () => [
  cube('base', [6, 0, 6], [10, 1, 10], {
    north: f('baseLit', true), west: f('baseLit'), east: f('baseShade', true), south: f('front'), down: f('bottom'),
  }, 1),
  cube('glass', [6, 1, 6], [10, 2, 10], {
    north: f('rimLit', true), west: f('rimLit'), east: f('rimShade', true), south: f('rimShade'), up: f('lens'),
  }, 2),
];

/**
 * Desk wedge for floor tables (2026-12-16): the 1x1 take on the Attitude Indicator's wedge, the screen standing up
 * toward the pilot (+Z). Base as the flat model (LED on its south face), a 4x3x3 dark-metal box behind and a solid
 * 4x4x1 screen block whose south face is the whole 4x4 lens; the brass rim runs round its sides and top. Top at 5.
 * No turned cube: a 22.5 degree lid does not fit a 4-unit carcass without gaps. Cube names are a contract with
 * AltitudeInstrumentAssetsTest; the lens is screen.south at z 10, centre y 3.
 */
export const deskElements = () => [
  cube('base', [6, 0, 6], [10, 1, 10], {
    north: f('baseLit', true), west: f('baseLit'), east: f('baseShade', true), south: f('front'), down: f('bottom'),
  }, 1),
  cube('box', [6, 1, 6], [10, 4, 9], {
    north: f('boxBack', true), west: f('boxLit'), east: f('boxShade', true), up: f('boxTop'),
  }, 1),
  cube('screen', [6, 1, 9], [10, 5, 10], {
    south: f('lens'), west: f('screenLit'), east: f('screenShade'), up: f('screenTop'), north: f('screenBack', true),
  }, 2),
];
