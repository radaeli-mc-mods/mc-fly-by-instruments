// Finish variants (brass, andesite, industrial) of the 2x1 gauge: the carcass and the rim around the dark
// lens change; the lens (where the renderer draws the bar) stays. Industrial adds two 1 px rivets on each
// long side.
//   node blockbench/gauge-module-2x1/variants/finishes.mjs
import { readTexture, writeTexture, body, ring, rivets, checkPalette, childModel, previewSheet } from '../../_tools/finish-tools.mjs';

const FINISH_IDS = ['brass', 'andesite', 'industrial'];
for (const finish of FINISH_IDS) {
  const img = readTexture('gauge_module');
  body(img, finish, [[0, 8, 10, 2], [10, 0, 4, 2], [0, 4, 10, 4]]); // long sides, ends, bottom
  ring(img, finish, [0, 0, 10, 4]); // top rim around the 8x2 lens
  rivets(img, finish, [[1, 9], [8, 9]]);
  checkPalette(`${finish}/gauge_module`, img);
  const id = writeTexture(finish, 'gauge_module', img);
  childModel(finish, 'gauge_module_2x1', { 0: id, particle: id });
}
console.log('Wrote gauge finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'gauge_module_2x1', cell: [0, 1], span: [2, 1] },
  { model: 'gauge_module_2x1', cell: [0, 2], span: [2, 1] },
], { close: 512 });
console.log('Wrote blockbench/gauge-module-2x1/variants/preview-finishes.png.');
