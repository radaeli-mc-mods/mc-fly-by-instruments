// Finish variants (brass, andesite) of the Navigation Display 2x2 (desk wedge, wall plate; the item uses the
// wall plate). Same rule as the Attitude Indicator 2x2: painted iron onto the finish ramp, brass accents onto the finish rim,
// wood planks in the flat lid, screen back and housing back. The dark lens (with its brass lubber mark) and the louvres stay. No
// industrial finish: the default is already iron.
//   node blockbench/navigation-display-module/variants/finishes.mjs
import { readTexture, writeTexture, iron, wood, checkPalette, childModel, previewSheet, FINISHES } from '../../_tools/finish-tools.mjs';

const FINISH_IDS = ['brass', 'andesite'];
for (const finish of FINISH_IDS) {
  const img = readTexture('navigation_display_module');
  iron(img, finish, [[1, 1, 8, 8]]); // keep the lens (the brass lubber mark is functional)
  wood(img, finish, [22, 1, 4, 7]); // sloped lid, inside its 1 px frame
  wood(img, finish, [11, 1, 8, 8]); // back of the screen
  wood(img, finish, [9, 11, 8, 4]); // back of the housing
  checkPalette(`${finish}/navigation_display_module`, img);
  const id = writeTexture(finish, 'navigation_display_module', img);
  const casing = FINISHES[finish].casing;
  childModel(finish, 'navigation_display_desk', { 0: id, particle: casing });
  childModel(finish, 'navigation_display_wall', { 0: id, particle: casing });
}
console.log('Wrote Navigation Display 2x2 finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'navigation_display_desk', cell: [0, 0], span: [2, 2] },
], { close: 256 });
console.log('Wrote blockbench/navigation-display-module/variants/preview-finishes.png.');
