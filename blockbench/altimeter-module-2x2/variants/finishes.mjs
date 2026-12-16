// Finish variants (brass, andesite) of the Altimeter Module 2x2 and the Vertical Speed Indicator 2x2 (desk wedge, wall
// plate; the item uses the plate). Same rule as the Attitude Indicator / Navigation Display 2x2: painted iron onto the
// finish ramp, brass accents onto the finish rim, wood planks in the lid, screen back and housing back. The dark lens
// (with its brass index) and the alert LED (off and lit) are functional and stay. No industrial finish: the default is
// already iron.
//   node blockbench/altimeter-module-2x2/variants/finishes.mjs
import { readTexture, writeTexture, iron, wood, checkPalette, childModel, previewSheet, FINISHES } from '../../_tools/finish-tools.mjs';
import { LED_RECT } from '../housing.mjs';

const FINISH_IDS = ['brass', 'andesite'];
const MODULES = [
  { texture: 'altimeter_2x2_module', models: ['altimeter_2x2_desk', 'altimeter_2x2_wall'] },
  { texture: 'altimeter_2x2_module_alert', models: ['altimeter_2x2_desk_alert', 'altimeter_2x2_wall_alert'] },
  { texture: 'vertical_speed_indicator_2x2_module',
    models: ['vertical_speed_indicator_2x2_desk', 'vertical_speed_indicator_2x2_wall'] },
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
}
console.log('Wrote Altimeter / VSI 2x2 finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'altimeter_2x2_desk_alert', cell: [0, 0], span: [2, 2] },
  { model: 'vertical_speed_indicator_2x2_wall', cell: [2, 0], span: [1, 1] },
], { close: 256 });
console.log('Wrote blockbench/altimeter-module-2x2/variants/preview-finishes.png.');
