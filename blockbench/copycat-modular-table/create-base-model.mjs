// Bootstrap of the Copycat Modular Table (v0.5.0-beta.6). Writes copycat_modular_table.bbmodel.
// Same 16 x 4 x 16 slab as modular_table_base (PanelCoordinates.SURFACE = 4), modelled facing UP. This is only the
// EMPTY look (rim and top without material) and the geometry the client model (CopycatTableModel) re-textures:
// see README.md for the face partition. Pixel maps live in copycat-textures.mjs.
// Refine in Blockbench; do NOT rerun over a refined source.
import { texture, face, cube, group, writeProject, px } from '../_tools/bbtools.mjs';
import { FRONT, TOP, SIDE, image } from './copycat-textures.mjs';

const textures = [
  texture('copycat_modular_table', 16, { source: image(FRONT), particle: true }), // 0: front (rim + filler)
  texture('copycat_modular_table_top', 16, { source: image(TOP) }),               // 1: filler (empty TOP, bottom)
  texture('copycat_modular_table_side', 16, { source: image(SIDE) }),             // 2: side band
];
const uv = region => px(16, region);
const side = face(uv([0, 12, 16, 16]), 2);
const elements = [
  cube('table', [0, 0, 0], [16, 4, 16], {
    north: side, south: side, east: side, west: side,
    up: face(uv([0, 0, 16, 16]), 0), down: face(uv([0, 0, 16, 16]), 1),
  }, 1),
];
writeProject(new URL('copycat_modular_table.bbmodel', import.meta.url), {
  name: 'copycat_modular_table', elements, groups: [group('base', [8, 0, 8], elements)], textures,
});
console.log(`Wrote copycat_modular_table.bbmodel: ${elements.length} cube, ${textures.length} textures.`);
