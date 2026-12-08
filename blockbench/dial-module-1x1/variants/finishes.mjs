// Finish variants (brass, andesite, industrial) of the rotary selector: the dial carries its rim on the top
// row of each side, so only the sides (rim row + carcass row) and the bottom change. The parchment ring with
// its marks and dark no-travel gap (top face) and the pointer knob stay as in the default.
//   node blockbench/dial-module-1x1/variants/finishes.mjs
import { readTexture, writeTexture, body, rimRow, checkPalette, childModel, previewSheet } from '../../_tools/finish-tools.mjs';

const FINISH_IDS = ['brass', 'andesite', 'industrial'];
for (const finish of FINISH_IDS) {
  const img = readTexture('dial_module');
  rimRow(img, finish, 0, 0, 4);
  body(img, finish, [[0, 1, 4, 1], [8, 0, 4, 4]]);
  // The sides share one UV on all four faces: an even carcass row keeps the light rim row as one clean band.
  img[1][0] = img[1][1];
  if (finish === 'brass') {
    // QA beta 6: the default rim row is already brass, so a bright brass rim over a mid-brown row read as the
    // default from 2 blocks. Guide §9.6: the brass finish has a dark-brass rim (#724731; #592424 at the corner read as redstone) over a
    // brass carcass, the inverse of the default (brass line over dark metal).
    img[0].splice(0, 4, '#724731', '#724731', '#724731', '#724731');
    img[1].splice(0, 4, '#E4B763', '#E4B763', '#E4B763', '#CEA05A');
  }
  checkPalette(`${finish}/dial_module`, img);
  const id = writeTexture(finish, 'dial_module', img);
  for (const name of ['dial_module_1x1_housing', 'dial_module_1x1_knob', 'dial_module_1x1_item']) {
    childModel(finish, name, { 0: id, particle: id });
  }
}
console.log('Wrote dial finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'dial_module_1x1_housing', cell: [1, 1] },
  { model: 'dial_module_1x1_knob', cell: [1, 1] },
  { model: 'dial_module_1x1_item', cell: [2, 1] },
]);
console.log('Wrote blockbench/dial-module-1x1/variants/preview-finishes.png.');
