// Finish variants (brass, andesite, industrial) of the push button: the carcass and its rim change; the
// redstone cap (off and pressed/on) stays as in the default.
//   node blockbench/button-module-1x1/variants/finishes.mjs
import { readTexture, writeTexture, body, ring, checkPalette, childModel, previewSheet } from '../../_tools/finish-tools.mjs';

const FINISH_IDS = ['brass', 'andesite', 'industrial'];
const atlas = (finish, name) => {
  const img = readTexture(name);
  body(img, finish, [[0, 0, 4, 2], [8, 0, 4, 4]]);
  ring(img, finish, [4, 0, 4, 4]);
  checkPalette(`${finish}/${name}`, img);
  return writeTexture(finish, name, img);
};
for (const finish of FINISH_IDS) {
  const off = atlas(finish, 'button_module'), on = atlas(finish, 'button_module_on');
  childModel(finish, 'button_module_1x1_housing', { 0: off, particle: off });
  childModel(finish, 'button_module_1x1_cap_off', { 0: off, particle: off });
  childModel(finish, 'button_module_1x1_cap_on', { 0: on, particle: on });
  childModel(finish, 'button_module_1x1_item', { 0: off, particle: off });
}
console.log('Wrote button finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'button_module_1x1_housing', cell: [1, 1] },
  { model: 'button_module_1x1_cap_off', cell: [1, 1] },
  { model: 'button_module_1x1_housing', cell: [2, 1] },
  { model: 'button_module_1x1_cap_on', cell: [2, 1] },
], { close: 512 });
console.log('Wrote blockbench/button-module-1x1/variants/preview-finishes.png.');
