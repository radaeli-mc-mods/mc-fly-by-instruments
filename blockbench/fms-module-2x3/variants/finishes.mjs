// Finish variants (brass, andesite) of the FMS 2x3. The default carcass samples create:block/industrial_iron_block
// (texture #1, UVs [3,1,13,15] on top and rows 14-15 on the sides); a finish swaps #1 for its own 16x16
// fms_housing laid out on the same UVs: the Create casing motif (outer rim, bright inner line, wood core) on
// the top face, the rim tone on the 2 px sides. The fms_module atlas (screen with its brass bezel, knobs and
// keys: the functional piece) is the default one. No industrial finish: the default is already iron.
//   node blockbench/fms-module-2x3/variants/finishes.mjs
import { blank, casingPanel, writeTexture, checkPalette, childModel, previewSheet, FINISHES } from '../../_tools/finish-tools.mjs';
import { PALETTE } from '../../_tools/bbtools.mjs';

const FINISH_IDS = ['brass', 'andesite'];
for (const finish of FINISH_IDS) {
  const rim = FINISHES[finish].rim;
  const img = blank(16, 16, rim.dark);
  casingPanel(img, finish, [3, 1, 10, 14]); // top face: 10 x 14, the same texels the model samples
  // Sides (north/south x3-12, east/west x1-14, rows 14-15): one even band in the rim mid tone
  // (the outer frame colour of the Create casing). QA beta 6: brass uses its frame brass (#CEA05A), not the dark
  // outline tone, or the 2 px sides read as wood from the table distance.
  const side = finish === 'brass' ? FINISHES.brass.inner.lo : rim.mid;
  for (let x = 1; x <= 14; x++) for (const y of [14, 15]) {
    if (y === 14 && x >= 3 && x <= 12) continue;
    img[y][x] = (side.startsWith('#') ? side : PALETTE[side]).toUpperCase();
  }
  checkPalette(`${finish}/fms_housing`, img);
  const id = writeTexture(finish, 'fms_housing', img);
  childModel(finish, 'fms_module_2x3', { 1: id, particle: id });
}
console.log('Wrote FMS finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'fms_module_2x3', cell: [0, 0], span: [2, 3] },
], { close: 384 });
console.log('Wrote blockbench/fms-module-2x3/variants/preview-finishes.png.');
