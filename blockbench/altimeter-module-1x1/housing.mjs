// Shared housing of the Altimeter Module and the Vertical Speed Indicator 1x1 (proposal A "Vidro do Attitude",
// chosen 2026-12-15, see proposals/). One model for floor, wall and ceiling tables: a dark-metal base 4x4x1 and a
// glass block 4x4x1 whose top is the whole 4x4 lens; the brass rim is the band of the glass block's sides (like the
// dial 1x1). The renderer draws the screen over the lens (guide §9.4). The two modules differ only in the base's
// south face: the altimeter carries the 2 px altitude-alert LED (dark lens off, light brass on, caution amber §9.4).
// Modelled with the table facing up: rests on Y 0, centred on X/Z 8. Light from the north-west, outer edges in the
// dark end of each ramp. Used by both create-base-model.mjs scripts; refine in Blockbench afterwards.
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
