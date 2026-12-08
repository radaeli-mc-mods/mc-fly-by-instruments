// Bootstrap of the Copycat Modular Table (v0.5.0-beta.6). Writes copycat_modular_table.bbmodel.
// Same 16 x 4 x 16 slab as modular_table_base (PanelCoordinates.SURFACE = 4), modelled facing UP. The empty look is
// Create's own copycat texture, create:block/copycat_base, referenced by id (never copied: Create's assets are All
// Rights Reserved), laid out as Create's copycat panel (create:block/copycat_base/panel) lays out a thin copycat: two
// bands, the one next to the front showing the texture's top edge (rows 0-2) and the one next to the back its bottom
// edge (rows 14-16), so the copycat frame wraps over the slab. CopycatTableModel re-textures the same two bands from
// the material (or from Create's copycat base block when a part is bare): see README.md.
// Blockbench shows the texture from the local copy in reference/create-textures/ (outside git).
import { texture, face, cube, group, writeProject, px } from '../_tools/bbtools.mjs';

const textures = [
  texture('copycat_base', 16, { namespace: 'create', particle: true,
    relativePath: '../../reference/create-textures/copycat_base.png' }), // 0
];
const uv = region => px(16, region);
const band = rows => face(uv([0, rows[0], 16, rows[1]]), 0);
const elements = [
  cube('back_band', [0, 0, 0], [16, 2, 16], {
    north: band([14, 16]), south: band([14, 16]), east: band([14, 16]), west: band([14, 16]),
    down: face(uv([0, 0, 16, 16]), 0),
  }, 1),
  cube('front_band', [0, 2, 0], [16, 4, 16], {
    north: band([0, 2]), south: band([0, 2]), east: band([0, 2]), west: band([0, 2]),
    up: face(uv([0, 0, 16, 16]), 0),
  }, 1),
];
writeProject(new URL('copycat_modular_table.bbmodel', import.meta.url), {
  name: 'copycat_modular_table', elements, groups: [group('base', [8, 0, 8], elements)], textures,
});
console.log(`Wrote copycat_modular_table.bbmodel: ${elements.length} cubes, ${textures.length} texture.`);
