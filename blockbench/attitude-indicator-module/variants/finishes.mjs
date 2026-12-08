// Finish variants (brass, andesite) of the Attitude Indicator 2x2 (desk wedge, wall plate) and its pocket
// item. The painted-iron carcass is mapped tone for tone onto the finish ramp and its brass accents (lens
// lip, rivets, visor) onto the finish rim; the flat lid, screen back and housing back get a casing core of
// wood planks. The dark lens, the louvres and the item's painted horizon (functional) stay. The item's case
// sides sample a Create casing instead of create:block/industrial_iron_block. No industrial finish: the
// default is already iron.
//   node blockbench/attitude-indicator-module/variants/finishes.mjs
import { readTexture, writeTexture, iron, wood, checkPalette, childModel, previewSheet, FINISHES } from '../../_tools/finish-tools.mjs';

const FINISH_IDS = ['brass', 'andesite'];
for (const finish of FINISH_IDS) {
  const module = readTexture('attitude_indicator_module');
  iron(module, finish);
  wood(module, finish, [22, 1, 4, 7]); // sloped lid, inside its 1 px frame
  wood(module, finish, [11, 1, 8, 8]); // back of the screen
  wood(module, finish, [9, 11, 8, 4]); // back of the housing
  checkPalette(`${finish}/attitude_indicator_module`, module);
  const id = writeTexture(finish, 'attitude_indicator_module', module);
  const casing = FINISHES[finish].casing;
  childModel(finish, 'attitude_indicator_desk', { 0: id, particle: casing });
  childModel(finish, 'attitude_indicator_wall', { 0: id, particle: casing });

  const item = readTexture('attitude_indicator_item');
  iron(item, finish, [[13, 1, 8, 8]]); // keep the painted horizon and its brass aircraft
  checkPalette(`${finish}/attitude_indicator_item`, item);
  const itemId = writeTexture(finish, 'attitude_indicator_item', item);
  childModel(finish, 'attitude_indicator_item', { 0: itemId, 1: casing, particle: casing });
}
console.log('Wrote Attitude Indicator 2x2 finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'attitude_indicator_desk', cell: [0, 0], span: [2, 2] },
  { model: 'attitude_indicator_item', cell: [2, 0], span: [1, 1] },
], { close: 320 });
console.log('Wrote blockbench/attitude-indicator-module/variants/preview-finishes.png.');
