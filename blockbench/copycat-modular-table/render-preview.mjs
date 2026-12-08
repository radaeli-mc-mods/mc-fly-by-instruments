// Review renders of the Copycat Modular Table (flat-lit, no AO, no shaders). The partition below is a JS port of the
// README contract for CopycatTableModel, so the renders double as a check of the contract.
//   node blockbench/copycat-modular-table/render-preview.mjs
// preview.png         empty tables (Create's copycat base): a lone table (the item look) and a joined L of five
// preview-materials.png the same L with rim = industrial iron block and top = stripped oak (stand-ins for any block)
import { writeFileSync } from 'node:fs';
import { modelQuads, render, toPng } from '../_tools/render-scene.mjs';

// A bare part wears Create's copycat base block (cube_all create:block/copycat_base).
const BARE = 'create:block/copycat_base';

/**
 * The README partition, facing UP, model space (u = x, v = z on the front face).
 * rim/top: material sprite ids, or null for a bare part (Create's copycat base).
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
  const textures = { rim: rim ?? BARE, top: top ?? BARE };
  const elements = regions.map(([[u0, v0, u1, v1], isTop]) => ({
    from: [u0, 0, v0], to: [u1, 4, v1],
    faces: { up: { uv: [u0, v0, u1, v1], texture: isTop ? '#top' : '#rim' } },
  }));
  // Sides: rim material in two bands as Create's copycat panel (front band rows 0-2, back band rows 14-16), dropped
  // toward a joined table. Bottom: rim, full face.
  const sides = { north: !N, south: !S, west: !W, east: !E };
  const back = { down: { uv: [0, 0, 16, 16], texture: '#rim' } }, front = {};
  for (const [side, shown] of Object.entries(sides)) if (shown) {
    back[side] = { uv: [0, 14, 16, 16], texture: '#rim' };
    front[side] = { uv: [0, 0, 16, 2], texture: '#rim' };
  }
  elements.push({ from: [0, 0, 0], to: [16, 2, 16], faces: back }, { from: [0, 2, 0], to: [16, 4, 16], faces: front });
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
