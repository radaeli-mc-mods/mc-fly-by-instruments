// Finish variants (brass, andesite, industrial) of the buzzer: the carcass and its rim change, the
// grille cap (the functional piece, painted holes in dark metal) stays.
//   node blockbench/buzzer-module-1x1/variants/finishes.mjs
import { readTexture, writeTexture, body, ring, checkPalette, childModel, previewSheet } from '../../_tools/finish-tools.mjs';

const FINISH_IDS = ['brass', 'andesite', 'industrial'];
for (const finish of FINISH_IDS) {
  const img = readTexture('buzzer_module');
  body(img, finish, [[0, 0, 4, 2], [8, 0, 4, 4]]); // sides, bottom
  ring(img, finish, [4, 0, 4, 4]); // top rim around the cap
  checkPalette(`${finish}/buzzer_module`, img);
  const id = writeTexture(finish, 'buzzer_module', img);
  childModel(finish, 'buzzer_module_1x1', { 0: id, particle: id });
}
console.log('Wrote buzzer finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'buzzer_module_1x1', cell: [1, 1] },
  { model: 'lamp_module_1x1_off', cell: [2, 1] },
]);
console.log('Wrote blockbench/buzzer-module-1x1/variants/preview-finishes.png.');
