// Finish variants (brass, andesite, industrial) of the toggle switch: the carcass and its rim change; the
// redstone strips, the pivot slot and the lever (iron stem, brass paddle) stay as in the default.
//   node blockbench/switch-module-1x1/variants/finishes.mjs
import { readTexture, writeTexture, body, ring, checkPalette, childModel, previewSheet } from '../../_tools/finish-tools.mjs';

const FINISH_IDS = ['brass', 'andesite', 'industrial'];
const atlas = (finish, name) => {
  const img = readTexture(name);
  body(img, finish, [[0, 0, 4, 2], [8, 0, 4, 4], [0, 8, 4, 2]]); // east/west, bottom, north/south strip
  ring(img, finish, [4, 0, 4, 4]); // top rim; its redstone pixels are kept
  checkPalette(`${finish}/${name}`, img);
  return writeTexture(finish, name, img);
};
for (const finish of FINISH_IDS) {
  const off = atlas(finish, 'switch_module'), on = atlas(finish, 'switch_module_on');
  childModel(finish, 'switch_module_1x1_off', { 0: off, particle: off });
  childModel(finish, 'switch_module_1x1_on', { 0: on, particle: on });
  childModel(finish, 'switch_module_1x1_lever', { 0: off, particle: off });
  childModel(finish, 'switch_module_1x1_indicator', { 1: on, particle: off });
  childModel(finish, 'switch_module_1x1_item', { 0: off, particle: off });
}
console.log('Wrote switch finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'switch_module_1x1_off', cell: [1, 1] },
  { model: 'switch_module_1x1_lever', cell: [1, 1] },
  { model: 'switch_module_1x1_on', cell: [2, 1] },
  { model: 'switch_module_1x1_lever', cell: [2, 1] },
]);
console.log('Wrote blockbench/switch-module-1x1/variants/preview-finishes.png.');
