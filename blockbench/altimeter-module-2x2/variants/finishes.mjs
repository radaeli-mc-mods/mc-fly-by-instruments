// Finish variants (brass, andesite) of the Altimeter Module 2x2, the Vertical Speed Indicator 2x2 and the Turn
// Coordinator 2x2 (desk wedge, wall
// plate) and their 2x2 pocket-gauge items (../../altitude-instrument-items). Same rule as the Attitude Indicator / Navigation Display 2x2: painted iron onto the
// finish ramp, brass accents onto the finish rim, wood planks in the lid, screen back and housing back. The dark lens
// (with its brass index) and the alert LED (off and lit) are functional and stay. No industrial finish: the default is
// already iron.
//   node blockbench/altimeter-module-2x2/variants/finishes.mjs
import { readTexture, writeTexture, iron, wood, checkPalette, childModel, previewSheet, FINISHES } from '../../_tools/finish-tools.mjs';
import { LED_RECT } from '../housing.mjs';
import { LENS } from '../../altitude-instrument-items/create-base-model.mjs';

const FINISH_IDS = ['brass', 'andesite'];
const MODULES = [
  { texture: 'altimeter_2x2_module', models: ['altimeter_2x2_desk', 'altimeter_2x2_wall'] },
  { texture: 'altimeter_2x2_module_alert', models: ['altimeter_2x2_desk_alert', 'altimeter_2x2_wall_alert'] },
  { texture: 'vertical_speed_indicator_2x2_module',
    models: ['vertical_speed_indicator_2x2_desk', 'vertical_speed_indicator_2x2_wall'] },
  { texture: 'turn_coordinator_2x2_module', models: ['turn_coordinator_2x2_desk', 'turn_coordinator_2x2_wall'] },
];
for (const finish of FINISH_IDS) {
  for (const { texture, models } of MODULES) {
    const img = readTexture(texture);
    iron(img, finish, [[1, 1, 8, 8], LED_RECT]);
    wood(img, finish, [22, 1, 4, 7]); // sloped lid, inside its 1 px frame
    wood(img, finish, [11, 1, 8, 8]); // back of the screen
    wood(img, finish, [9, 11, 8, 4]); // back of the housing
    checkPalette(`${finish}/${texture}`, img);
    const id = writeTexture(finish, texture, img);
    for (const model of models) childModel(finish, model, { 0: id, particle: FINISHES[finish].casing });
  }
  // Items: the iron case and brass bezel onto the finish; the painted dial (lens) stays. Only the square 2x2 item has
  // finishes; the round 1x1 item shares the atlas but has no variants.
  for (const [texture, model] of [['altimeter_item', 'altimeter_2x2_item'],
    ['vertical_speed_indicator_item', 'vertical_speed_indicator_2x2_item'],
    ['turn_coordinator_item', 'turn_coordinator_2x2_item'],
    // Same pocket-gauge atlas: the square Attitude Indicator 3x3 and the round Navigation Display icons (2026-12-17).
    ['attitude_indicator_3x3_item', 'attitude_indicator_3x3_item'], ['navigation_display_item', 'navigation_display_item'],
    ['navigation_display_item', 'navigation_display_3x3_item']]) {
    const img = readTexture(texture);
    iron(img, finish, [LENS.round, LENS.square]);
    checkPalette(`${finish}/${texture}`, img);
    const id = writeTexture(finish, texture, img);
    const casing = FINISHES[finish].casing;
    childModel(finish, model, { 0: id, 1: casing, particle: casing });
  }
}
console.log('Wrote Altimeter / VSI 2x2 finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'altimeter_2x2_desk_alert', cell: [0, 0], span: [2, 2] },
  { model: 'vertical_speed_indicator_2x2_wall', cell: [2, 0], span: [1, 1] },
  { model: 'altimeter_2x2_item', cell: [3, 0], span: [1, 1] },
  { model: 'vertical_speed_indicator_2x2_item', cell: [4, 0], span: [1, 1] },
], { close: 256 });
console.log('Wrote blockbench/altimeter-module-2x2/variants/preview-finishes.png.');
