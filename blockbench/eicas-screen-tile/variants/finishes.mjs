// Finish variants (brass, andesite) of the EICAS Screen Tile (docs/eicas-plan.md §11; guide §9.6). The eicas_frame
// atlas serves the lone tile and the fused 9-slice carcass, so one texture per finish repaints both: the dark-metal
// base and bottom onto the finish body ramp, the brass ring of the fused top and the brass band of the sides onto the
// finish rim (light north-west). The lens tiles are functional and stay. No industrial finish: it follows the
// displays (Attitude, ND), not the Gauge (plan §11, design pendings).
// The item: the iron plate and the brass screen rim onto the finish; the painted screen (bars and CAS lines) stays.
//   node blockbench/eicas-screen-tile/variants/finishes.mjs
import { readTexture, writeTexture, body, ring, iron, checkPalette, childModel, previewSheet, FINISHES } from '../../_tools/finish-tools.mjs';
import { PALETTE } from '../../_tools/bbtools.mjs';
import { UV } from '../frame.mjs';

const FINISH_IDS = ['brass', 'andesite'];
const col = key => (key.startsWith('#') ? key : PALETTE[key]).toUpperCase();

for (const finish of FINISH_IDS) {
  const f = FINISHES[finish];
  const img = readTexture('eicas_frame');
  const [bu, bv, bw, bh] = UV.bottom, [su, sv, sw] = UV.sideLit, [tu, tv] = UV.sideShade;
  body(img, finish, [[bu, bv, bw, bh], [su, sv + 1, sw, 1], [tu, tv + 1, sw, 1]]);
  ring(img, finish, [0, 0, 10, 10]);
  // Side bands: uniform, lightest tone on the lit sides (guide §9.6, 1 px band), low tone on the shaded sides.
  for (let x = 0; x < sw; x++) { img[sv][su + x] = col(f.inner?.hi ?? f.rim.hi); img[tv][tu + x] = col(f.rim.lo); }
  checkPalette(`${finish}/eicas_frame`, img);
  const id = writeTexture(finish, 'eicas_frame', img);
  childModel(finish, 'eicas_tile', { 0: id, particle: id });

  const item = readTexture('eicas_screen_tile_item');
  iron(item, finish, [[2, 2, 10, 6]]);
  checkPalette(`${finish}/eicas_screen_tile_item`, item);
  const itemId = writeTexture(finish, 'eicas_screen_tile_item', item);
  childModel(finish, 'eicas_screen_tile_item', { 0: itemId, particle: itemId });
}
console.log('Wrote EICAS Screen Tile finishes.');

previewSheet(new URL('preview-finishes.png', import.meta.url), ['default', ...FINISH_IDS], () => [
  { model: 'eicas_tile', cell: [0, 0] },
  { model: 'eicas_tile', cell: [1, 0] },
  { model: 'eicas_screen_tile_item', cell: [0, 1], span: [2, 2] },
], { close: 384 });
console.log('Wrote blockbench/eicas-screen-tile/variants/preview-finishes.png.');
