// Finish variants of the 2x1 lamp: the same lamp_socket finishes as the 1x1 (one shared atlas, written by
// blockbench/lamp-module-1x1/variants/finishes.mjs, which this script runs first).
//   node blockbench/lamp-module-2x1/variants/finishes.mjs
import { FINISH_IDS } from '../../lamp-module-1x1/variants/finishes.mjs';
import { childModel, previewSheet } from '../../_tools/finish-tools.mjs';
import { NS } from '../../_tools/bbtools.mjs';

for (const finish of FINISH_IDS) {
  const id = `${NS}:block/variants/${finish}/lamp_socket`;
  for (const state of ['off', 'on', 'amber_off', 'amber_on']) childModel(finish, `lamp_module_2x1_${state}`, { 0: id, particle: id });
}
console.log('Wrote lamp_module_2x1 variant models.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'lamp_module_2x1_off', cell: [0, 0], span: [2, 1] },
  { model: 'lamp_module_2x1_amber_on', cell: [0, 1], span: [2, 1], glow: 1 },
], { close: 512 });
console.log('Wrote blockbench/lamp-module-2x1/variants/preview-finishes.png.');
