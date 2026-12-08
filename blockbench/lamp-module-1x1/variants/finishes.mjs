// Finish variants (brass, andesite, industrial) of the lamp modules: only the socket changes.
// Glass and filament keep their shared sprites, so LampModuleRenderer still finds lens and emitter by
// sprite name. lamp_socket is shared with the 2x1 lamp (its script only writes models).
//   node blockbench/lamp-module-1x1/variants/finishes.mjs
import { readTexture, writeTexture, body, ring, checkPalette, childModel, previewSheet, FINISHES } from '../../_tools/finish-tools.mjs';
import { PALETTE } from '../../_tools/bbtools.mjs';

const col = key => (key.startsWith('#') ? key : PALETTE[key]).toUpperCase();

export const FINISH_IDS = ['brass', 'andesite', 'industrial'];
const STATES = ['off', 'on', 'amber_off', 'amber_on'];

/** lamp_socket atlas: 1x1 side/top/bottom at the top left, 2x1 strips below (see the default maps). */
export function socket(finish) {
  const img = readTexture('lamp_socket');
  body(img, finish, [[0, 0, 4, 1], [8, 0, 4, 4], [0, 4, 10, 1], [0, 10, 10, 4]]);
  ring(img, finish, [4, 0, 4, 4]); // 1x1 top: rim only, the checker under the glass stays dark metal
  ring(img, finish, [0, 6, 10, 4]); // 2x1 top
  // QA beta 6: the 1 px socket sides are the only place the finish shows under the glass, and the default top rim is
  // already brass. One even band in the finish's brightest tone (as the dial's rim row) reads at 2 blocks; the
  // ramp-mapped dark-metal row did not (brass looked like the default from the pilot's seat).
  const band = FINISHES[finish].inner?.hi ?? FINISHES[finish].rim.hi;
  for (const [x0, y0, w] of [[0, 0, 4], [0, 4, 10]]) for (let x = x0; x < x0 + w; x++) img[y0][x] = col(band);
  checkPalette(`${finish}/lamp_socket`, img);
  return img;
}

for (const finish of FINISH_IDS) {
  const id = writeTexture(finish, 'lamp_socket', socket(finish));
  for (const state of STATES) childModel(finish, `lamp_module_1x1_${state}`, { 0: id, particle: id });
}
console.log('Wrote lamp socket finishes and lamp_module_1x1 variant models.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'lamp_module_1x1_off', cell: [1, 1] },
  { model: 'lamp_module_1x1_on', cell: [2, 1], glow: 1 },
  { model: 'lamp_module_1x1_amber_off', cell: [1, 2] },
]);
console.log('Wrote blockbench/lamp-module-1x1/variants/preview-finishes.png.');
