// Review renders of the Copycat Modular Table (flat-lit, no AO, no shaders). The partition below is a JS port of the
// README contract for CopycatTableModel, so the renders double as a check of the contract.
//   node blockbench/copycat-modular-table/render-preview.mjs
// preview.png         empty tables: a lone table (the item look) and a joined L of five (fallback rim and top)
// preview-materials.png the same L with rim = industrial iron block and top = stripped oak (stand-ins for any block)
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';
import { NS } from '../_tools/bbtools.mjs';

const FRONT = `${NS}:block/copycat_modular_table`, FILLER = `${NS}:block/copycat_modular_table_top`;
const SIDE = `${NS}:block/copycat_modular_table_side`;

/**
 * The README partition, facing UP, model space (u = x, v = z on the front face).
 * rim/top: material sprite ids, or null for the empty fallback (rim: the static quad's own sprite; top: FILLER).
 */
export function copycatTable(at, joined, { rim = null, top = null } = {}) {
  const j = (dx, dz) => joined(at[0] + dx, at[2] + dz);
  const N = j(0, -1), S = j(0, 1), W = j(-1, 0), E = j(1, 0);
  const regions = [
    [[2, 2, 14, 14], true],                          // centre: always TOP
    [[2, 0, 14, 2], N], [[2, 14, 14, 16], S],         // north / south edge strips
    [[0, 2, 2, 14], W], [[14, 2, 16, 14], E],         // west / east edge strips
    [[0, 0, 2, 2], N && W && j(-1, -1)], [[14, 0, 16, 2], N && E && j(1, -1)],   // corners: TOP only when both
    [[0, 14, 2, 16], S && W && j(-1, 1)], [[14, 14, 16, 16], S && E && j(1, 1)], // edges and the diagonal join
  ];
  const textures = { front: FRONT, filler: FILLER, side: SIDE, rim: rim ?? FRONT, top: top ?? FILLER,
    rimSide: rim ?? SIDE, bottom: rim ?? FILLER };
  const elements = regions.map(([[u0, v0, u1, v1], isTop]) => ({
    from: [u0, 0, v0], to: [u1, 4, v1],
    faces: { up: { uv: [u0, v0, u1, v1], texture: isTop ? '#top' : '#rim' } },
  }));
  // Sides: rim material at the static UV (rows 12-16), dropped toward a joined table. Bottom: rim, full face.
  const sides = { north: !N, south: !S, west: !W, east: !E };
  const faces = { down: { uv: [0, 0, 16, 16], texture: '#bottom' } };
  for (const [side, shown] of Object.entries(sides)) if (shown) faces[side] = { uv: [0, 12, 16, 16], texture: '#rimSide' };
  elements.push({ from: [0, 0, 0], to: [16, 4, 16], faces });
  return modelQuads({ json: { textures, elements }, at });
}

const LAYOUT = ['###', '#..', '#..']; // an L of five joined tables (rows = z, columns = x)
const has = (x, z) => LAYOUT[z]?.[x] === '#';
const layout = options => LAYOUT.flatMap((row, z) => [...row].flatMap((c, x) => (c === '#'
  ? copycatTable([x, 0, z], has, options) : [])));

const save = (name, quads, view = {}) => {
  const img = render(quads, { yaw: 45, pitch: 35, scale: 128, ...view });
  writeFileSync(new URL(name, import.meta.url), toPng(img));
  console.log(`Wrote blockbench/copycat-modular-table/${name} (${img[0].length} x ${img.length}).`);
};

save('preview.png', [...modelQuads({ model: 'copycat_modular_table', at: [-2, 0, 0] }), ...layout()], { scale: 112 });
save('preview-materials.png', [
  ...copycatTable([-2, 0, 0], () => false, { rim: 'create:block/industrial_iron_block' }),
  ...layout({ rim: 'create:block/industrial_iron_block', top: 'minecraft:block/stripped_oak_log' }),
], { scale: 112 });
save('preview-top.png', layout(), { yaw: 0, pitch: 90, scale: 128 });
