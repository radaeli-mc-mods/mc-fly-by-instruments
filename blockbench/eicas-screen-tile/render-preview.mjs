// Review renders of the EICAS Screen Tile (flat-lit, no AO; the lens shows its painted dark glass, the display is
// drawn in game by EicasScreenRenderer, see display-preview.png for it): the item seen from the top at 1:1 and big,
// and the lone tile beside fused screens on a floor table (the carcass built the way EicasFrameMesh builds it).
//   node blockbench/eicas-screen-tile/render-preview.mjs
import { writeFileSync } from 'node:fs';
import { modelQuads, FACE, texture, render, toPng } from '../_tools/render-scene.mjs';
import { fusedFaces, carcass, inset } from './frame.mjs';

const SURFACE = 4 / 16, CELL = 16 / 3;
const save = (name, quads, view) => {
  writeFileSync(new URL(name, import.meta.url), toPng(render(quads, view)));
  console.log(`Wrote blockbench/eicas-screen-tile/${name}.`);
};
const item = modelQuads({ model: 'eicas_screen_tile_item' });
save('item-top.png', item, { yaw: 180, pitch: 90, scale: 16 * 16, margin: 0 });
save('item-small.png', item, { yaw: 180, pitch: 90, scale: 16, margin: 0 });
save('item-3q.png', item, { yaw: 205, pitch: 35, scale: 512 });

const atlas = texture('aeronautics_fly_by_instruments:block/eicas_frame');
function fused(col, row, w, h) {
  const ox = col * CELL + inset(w), oz = row * CELL + inset(h);
  return fusedFaces(w, h).map(f => {
    const [u0, v0, u1, v1] = f.uv.map(v => v / 32);
    return { corners: FACE[f.side](f.from, f.to).map(([x, y, z]) => [(ox + x) / 16, SURFACE + y / 16, (oz + z) / 16]),
      uvs: [[u0, v0], [u1, v0], [u1, v1], [u0, v1]], texture: atlas };
  });
}
const tile = (col, row) => modelQuads({ model: 'eicas_tile', offset: [(col + 0.5) * CELL / 16 - 0.5, SURFACE, (row + 0.5) * CELL / 16 - 0.5] });
save('preview.png', [
  ...modelQuads({ model: 'modular_table_base' }),
  ...fused(0, 0, 2, 2), ...fused(2, 0, 1, 2), ...tile(0, 2), ...tile(1, 2), ...tile(2, 2),
], { yaw: 205, pitch: 40, scale: 640 });
