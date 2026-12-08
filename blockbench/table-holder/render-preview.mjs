// Review renders of the Table Holder (flat-lit, no AO, no shaders): see README.md.
//   node blockbench/table-holder/render-preview.mjs
// preview.png            the holder alone: floor (facing up), wall (facing north) and ceiling (facing down)
// preview-table.png      under a floor table, a Wire Connector seated on its east socket, wire to a support
// preview-cantilever.png T-T-T over AIR-H-AIR, connector on the holder's south socket, from below-ish
import { writeFileSync } from 'node:fs';
import { modelQuads, logQuads, render, toPng } from '../_tools/render-scene.mjs';
import { wireQuads } from '../_tools/wire-scene.mjs';

const NODE = { up: {}, down: { x: 180 }, north: { x: 90 }, south: { x: 90, y: 180 }, west: { x: 90, y: 270 }, east: { x: 90, y: 90 } };
const NORMAL = { up: [0, 1, 0], down: [0, -1, 0], north: [0, 0, -1], south: [0, 0, 1], west: [-1, 0, 0], east: [1, 0, 0] };
const holder = (at, facing = 'up') => modelQuads({ model: 'table_holder', at, ...NODE[facing] });
const node = (model, at, facing, extra = {}) => modelQuads({ model, at, ...NODE[facing], ...extra });
const deck = at => logQuads(at, 'minecraft:block/stripped_oak_log', 'minecraft:block/stripped_oak_log_top', 'x');

/** Socket of a holder (README contract), host-local block units: the side sockets sit 4 px above the foot. */
function socket(holderFacing, face) {
  const n = NORMAL[holderFacing], f = NORMAL[face];
  const centre = f.map(v => 0.5 + 0.5 * v);
  if (face === holderFacing || n.some((v, i) => v !== 0 && v === -f[i])) return centre;
  const axis = n.findIndex(v => v !== 0);
  centre[axis] = n[axis] > 0 ? 4 / 16 : 1 - 4 / 16; // height 4 above the foot's base, along the facing axis
  return centre;
}
/** Offset that seats a connector on that socket (WireAttachPoints.socketOffset). */
const seat = (holderFacing, face) => socket(holderFacing, face).map((v, i) => v - (0.5 + 0.5 * NORMAL[face][i]));

// Connected tables in a row along X: quarters on the joined side use the horizontal tile; joined sides drop.
function tableRow(y, xs, z = 0, rotation = {}) {
  const quads = [];
  for (const x of xs) {
    const west = xs.includes(x - 1), east = xs.includes(x + 1);
    const half = (from, to, joined) => ({
      name: 'half', from: [from, 0, 0], to: [to, 4, 16], faces: {
        up: { uv: [from, 0, to, 16], texture: joined ? '#h' : '#f' },
        down: { uv: [from, 0, to, 16], texture: '#w' },
        north: { uv: [16 - to, 0, 16 - from, 4], texture: '#s' },
        south: { uv: [from, 0, to, 4], texture: '#s' },
        ...(from === 0 && !west ? { west: { uv: [0, 0, 16, 4], texture: '#s' } } : {}),
        ...(to === 16 && !east ? { east: { uv: [0, 0, 16, 4], texture: '#s' } } : {}),
      },
    });
    const json = {
      textures: { f: 'aeronautics_fly_by_instruments:block/modular_table_top',
        h: 'aeronautics_fly_by_instruments:block/modular_table_top_horizontal',
        w: 'aeronautics_fly_by_instruments:block/modular_table_top_wood',
        s: 'aeronautics_fly_by_instruments:block/modular_table_side' },
      elements: [half(0, 8, west), half(8, 16, east)],
    };
    quads.push(...modelQuads({ json, at: [x, y, z], ...rotation }));
  }
  return quads;
}

const save = (name, quads, view = {}) => {
  const img = render(quads, { yaw: 45, pitch: 30, scale: 128, ...view });
  writeFileSync(new URL(name, import.meta.url), toPng(img));
  console.log(`Wrote blockbench/table-holder/${name} (${img[0].length} x ${img.length}).`);
};

save('preview.png', [...holder([0, 0, 0], 'up'), ...holder([1.5, 0, 0], 'north'), ...holder([3, 0, 0], 'down')],
  { scale: 112 });

{
  const quads = [];
  for (let x = -1; x < 3; x++) for (let z = -1; z < 2; z++) quads.push(...deck([x, -1, z]));
  quads.push(...holder([0, 0, 0], 'up'), ...modelQuads({ model: 'modular_table_base', at: [0, 1, 0] }));
  const offset = seat('up', 'east');
  quads.push(...node('wire_connector', [1, 0, 0], 'east', { offset }));
  quads.push(...node('wire_support', [2, 0, 0], 'up'));
  quads.push(...wireQuads([{ at: [1, 0, 0], facing: 'east', connector: true, offset }, { at: [2, 0, 0], facing: 'up' }]));
  save('preview-table.png', quads, { scale: 112 });
  save('preview-table-front.png', quads, { yaw: 80, pitch: 12, scale: 112 });
}

{
  // T-T-T over AIR-H-AIR: one holder under the middle table, a connector on its north socket.
  const quads = [...tableRow(1, [-1, 0, 1]), ...holder([0, 0, 0], 'up')];
  for (let x = -1; x < 2; x++) for (let z = -2; z < 1; z++) quads.push(...deck([x, -1, z]));
  const offset = seat('up', 'north');
  quads.push(...node('wire_connector', [0, 0, -1], 'north', { offset }));
  quads.push(...node('wire_support', [0, 0, -2], 'up'));
  quads.push(...wireQuads([{ at: [0, 0, -1], facing: 'north', connector: true, offset }, { at: [0, 0, -2], facing: 'up' }]));
  save('preview-cantilever.png', quads, { yaw: 40, pitch: 25, scale: 96 });
  // Wall panel: the same row mounted on a wall (tables facing north), the holder behind the middle one.
  const wall = [...tableRow(1, [-1, 0, 1], -1, { x: 90 }), ...holder([0, 1, 0], 'north')];
  save('preview-wall.png', wall, { yaw: 120, pitch: 20, scale: 96 });
}
