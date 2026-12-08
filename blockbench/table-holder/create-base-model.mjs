// Bootstrap of the Table Holder (v0.5.0-beta.6): the pedestal a Modular Table bolts onto. Writes table_holder.bbmodel.
// Industrial iron + brass (guide §7, heavy Aeronautics parts; the Avionics Computer family): an iron foot that carries
// the data sockets (guide §8.3), a brass neck and a dark iron mounting flange right under the table (iron under the
// table's brass rim keeps the two apart; a brass flange read as a thicker table).
// Modelled FACING = UP (the table sits in the block above, y = 16 is its bottom face); the blockstate turns it like an
// end rod. Every part is square and centred in the face plane, so the shapes are {min, max, low, high} like
// WireNodeBlock.box (see README). Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { canvas, blit, checkMap, texture, face, cube, group, writeProject } from '../_tools/bbtools.mjs';

// --- Parts (contract with TableHolderBlock and TableHolderAssetsTest) ----------------------------------------------
// {inPlaneMin, inPlaneMax, heightMin, heightMax} in pixels, FACING = UP.
export const PARTS = {
  foot: [0, 16, 0, 8],   // iron foot, full width: the four side sockets and the bottom socket are flush on it
  neck: [4, 12, 8, 13],  // brass post
  head: [2, 14, 13, 16], // iron mounting flange, flush with the table's bottom face (y = 16)
};

// --- Pixel maps ---------------------------------------------------------------------------------------------------
// row(left, fill, right, width): one hand-written row with a repeated middle.
const row = (left, fill, right, width = 16) => left + fill.repeat(width - left.length - right.length) + right;
// Guide §8.3 data socket: 4x4 dark ring (lit top/left z, shaded x) with a 2x2 core, inside a 1 px bezel = 6x6.
const SOCKET = ['yyyyyy', 'yzzzxy', 'yzwwxy', 'yzwwxy', 'yxxxxy', 'yyyyyy'];
const withSocket = (map, x0, y0) => map.map((r, y) => (y >= y0 && y < y0 + 6 ? r.slice(0, x0) + SOCKET[y - y0] + r.slice(x0 + 6) : r));

// Foot side (16 x 8, y 8 -> 0): iron casing frame (Avionics Computer body), brass rivets, socket centred at y = 4.
const FOOT_SIDE = checkMap('foot side', withSocket([
  row('nW', 'v', 'pn'),
  row('nv', 'q', 'on'),
  row('nv6', 'q', '6on'),
  row('nv', 'q', 'on'),
  row('nv', 'q', 'on'),
  row('nv6', 'q', '6on'),
  row('np', 'o', 'pn'),
  row('n', 'n', 'n'),
], 5, 1), 16, 8);

// Foot top (16 x 16): frame and rivets; a weld bead around the neck footprint (4..11), lit on the far side.
const FOOT_TOP = checkMap('foot top', [
  row('n', 'n', 'n'),
  row('nW', 'v', 'pn'),
  row('nv6', 'q', '6on'),
  row('nvq', 'p', 'qon'),
  ...Array(8).fill('nvqp' + 'n'.repeat(8) + 'oqon'),
  row('nvqp', 'o', 'oqon'),
  row('nv6', 'q', '6on'),
  row('np', 'o', 'pn'),
  row('n', 'n', 'n'),
], 16, 16);

// Foot bottom (16 x 16): the same frame with the socket in the middle (the face opposite to the table).
const FOOT_BOTTOM = checkMap('foot bottom', withSocket([
  row('n', 'n', 'n'),
  row('nW', 'v', 'pn'),
  row('nv6', 'q', '6on'),
  ...Array(10).fill(row('nv', 'q', 'on')),
  row('nv6', 'q', '6on'),
  row('np', 'o', 'pn'),
  row('n', 'n', 'n'),
], 5, 5), 16, 16);

// Neck side (8 x 5, y 13 -> 8): brass post, in the shadow of the flange, bevelled edges, lit left.
const NECK_SIDE = checkMap('neck side', [
  '12222221',
  '37866642',
  '37666642',
  '37666642',
  '23444432',
], 8, 5);

// Head side (12 x 3, y 16 -> 13): iron flange band (the Avionics Computer plinth) with two brass bolts.
const HEAD_SIDE = checkMap('head side', [
  row('nW', 'v', 'pn', 12),
  row('nv6', 'q', '6on', 12),
  row('n', 'n', 'n', 12),
], 12, 3);

// Head top (12 x 12): iron mounting plate, brass bolts where the table bolts on, a recessed boss in the middle.
// Its outer two rings are also the underside ring seen around the neck.
const HEAD_TOP = checkMap('head top', [
  row('n', 'n', 'n', 12),
  row('nW', 'v', 'pn', 12),
  row('nv6', 'q', '6on', 12),
  row('nv', 'q', 'on', 12),
  'nvqqooooqqon',
  'nvqqoppvqqon',
  'nvqqoppvqqon',
  'nvqqovvvqqon',
  row('nv', 'q', 'on', 12),
  row('nv6', 'q', '6on', 12),
  row('np', 'o', 'pn', 12),
  row('n', 'n', 'n', 12),
], 12, 12);

// --- Atlas (32 x 32, 1 texel per unit) -----------------------------------------------------------------------------
export const AT = {
  footTop: [0, 0, 16, 16], footBottom: [0, 16, 16, 32], headTop: [16, 0, 28, 12],
  footSide: [16, 12, 32, 20], neckSide: [16, 20, 24, 25], headSide: [16, 25, 28, 28],
};
const MAPS = { footTop: FOOT_TOP, footBottom: FOOT_BOTTOM, headTop: HEAD_TOP, footSide: FOOT_SIDE,
  neckSide: NECK_SIDE, headSide: HEAD_SIDE };
function atlas() {
  const img = canvas(32, 32, 'n');
  for (const [name, map] of Object.entries(MAPS)) blit(img, map, AT[name][0], AT[name][1]);
  return img;
}

// --- Geometry (FACING = UP) ----------------------------------------------------------------------------------------
const textures = [texture('table_holder', 32, { source: atlas(), particle: true })];
const A = name => face(AT[name], 0);
const ring = name => ({ north: A(name), south: A(name), east: A(name), west: A(name) });
const box = ([min, max, low, high]) => [[min, low, min], [max, high, max]];
const [footFrom, footTo] = box(PARTS.foot), [neckFrom, neckTo] = box(PARTS.neck), [headFrom, headTo] = box(PARTS.head);
const elements = [
  cube('foot', footFrom, footTo, { ...ring('footSide'), up: A('footTop'), down: A('footBottom') }, 1),
  // The neck's caps touch the foot and the flange: left disabled (no coplanar faces).
  cube('neck', neckFrom, neckTo, ring('neckSide'), 3),
  // The flange underside shows only its outer ring around the neck: the plate's own outer rings.
  cube('head', headFrom, headTo, { ...ring('headSide'), up: A('headTop'), down: A('headTop') }, 1),
];
writeProject(new URL('table_holder.bbmodel', import.meta.url), {
  name: 'table_holder', elements, groups: [group('holder', [8, 0, 8], elements)], textures,
});
console.log(`Wrote table_holder.bbmodel: ${elements.length} cubes.`);
