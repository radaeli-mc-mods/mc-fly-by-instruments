// Bootstrap of the Table Holder (v0.5.0-beta.6; ball joint since v0.6.0-beta.2): the pedestal a Modular Table bolts
// onto. Writes table_holder.bbmodel.
// Industrial iron + brass (guide §7, heavy Aeronautics parts; the Avionics Computer family): an iron foot that carries
// the data sockets (guide §8.3) and a brass seat, an iron sleeve, a brass ball, and above it the iron socket cup (collar) and
// mounting flange right under the table (iron under the table's brass rim keeps the two apart; a brass flange read as
// a thicker table). The collar and flange turn with a tilted panel about the ball's centre (12 px); the ball follows
// the panel; the sleeve leans about the foot's top and the brass rod telescopes out of it (see README).
// Modelled FACING = UP (the table sits in the block above, y = 16 is its bottom face); the blockstate turns it like an
// end rod. Every part is square and centred in the face plane, so the shapes are {min, max, low, high} like
// WireNodeBlock.box (see README). Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { canvas, blit, checkMap, texture, face, cube, group, writeProject } from '../_tools/bbtools.mjs';

// --- Parts (contract with TableHolderBlock, PanelTiltFrame and TableHolderAssetsTest) -------------------------------
// {inPlaneMin, inPlaneMax, heightMin, heightMax} in pixels, FACING = UP.
export const PARTS = {
  foot: [0, 16, 0, 8],     // iron foot, full width: the four side sockets and the bottom socket are flush on it
  sleeve: [6, 10, 7, 12],  // iron sleeve, 1 px into the foot (no coplanar base), its top inside the ball
  rod: [7, 9, 0, 12],      // brass telescopic rod, hidden at rest (only in the rod part model)
  ball: [5, 11, 10, 14],   // brass ball, centre at 12 px: the joint's pivot
  collar: [4, 12, 12, 15], // iron socket cup over the ball's top half: its rim at the ball's centre, so it grips
                           // the ball at any tilt (a shallower collar swung off the ball and left a gap)
  flange: [2, 14, 15, 16], // iron mounting flange, flush with the table's bottom face (y = 16)
};
// Part models the table renderer draws while the panel is tilted (the block model then keeps only the foot).
export const PART_MODELS = {
  table_holder_foot: ['foot'],
  table_holder_sleeve: ['sleeve'],
  table_holder_rod: ['rod'],
  table_holder_ball: ['ball'],
  table_holder_head: ['collar', 'flange'],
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

// Foot top (16 x 16): frame and rivets; in the middle the ball's seat, concentric squares: an iron rim, a brass cup
// ring (5..10) and the dark bore the sleeve stands in (6..9).
const SEAT = ['pqqqqqqo', 'q344432o', 'q4wwww2o', 'q4wwww2o', 'q4wwww2o', 'q4wwww2o', 'q322221o', 'oooooooo'];
const FOOT_TOP = checkMap('foot top', [
  row('n', 'n', 'n'),
  row('nW', 'v', 'pn'),
  row('nv6', 'q', '6on'),
  row('nvq', 'p', 'qon'),
  ...SEAT.map(centre => 'nvqp' + centre + 'oqon'),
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

// Flange top (12 x 12): iron mounting plate, brass bolts where the table bolts on, a recessed boss in the middle.
// Also the flange's underside (its outer rings show around the collar) and, through its middle 8 x 8, the collar's.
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

// Flange side (12 x 1): the thin plate's edge with the two brass bolt heads (the old flange band's bolt row).
const FLANGE_SIDE = checkMap('flange side', ['nv6qqqqqq6on'], 12, 1);
// Collar side (8 x 3, y 15 -> 12): the socket cup, iron, lit edge on top, a dark lip at the rim around the ball.
const COLLAR_SIDE = checkMap('collar side', ['nWvvvvpn', 'nvqqqqon', 'nnnnnnnn'], 8, 3);
// Ball side (6 x 4, y 14 -> 10): polished brass, lit top left, the highlight a little left of centre (round, not flat).
const BALL_SIDE = checkMap('ball side', ['345432', '478654', '466543', '234321'], 6, 4);
// Ball underside (6 x 6): brass ring around the dark bore the sleeve and the rod enter.
const BALL_BOTTOM = checkMap('ball bottom', ['233332', '3xxxx2', '3xwwx2', '3xwwx2', '3xxxx2', '222221'], 6, 6);
// Sleeve side (4 x 5, y 12 -> 7): iron tube, lit left; the top rows sit inside the ball, the last inside the foot.
const SLEEVE_SIDE = checkMap('sleeve side', ['qvqo', 'qvqo', 'qvqo', 'pqpn', 'nnnn'], 4, 5);
// Sleeve top (4 x 4): the tube's rim around the bore the rod slides in (seen once the rod telescopes out).
const SLEEVE_TOP = checkMap('sleeve top', ['qvvp', 'vwwp', 'vwwp', 'pppn'], 4, 4);
// Rod side (2 x 12, y 12 -> 0): polished brass, lit left; darker at the foot end.
const ROD_SIDE = checkMap('rod side', [...Array(10).fill('74'), '63', '42'], 2, 12);

// --- Atlas (32 x 32, 1 texel per unit) -----------------------------------------------------------------------------
export const AT = {
  footTop: [0, 0, 16, 16], footBottom: [0, 16, 16, 32], headTop: [16, 0, 28, 12], footSide: [16, 12, 32, 20],
  sleeveSide: [28, 0, 32, 5], sleeveTop: [28, 5, 32, 9],
  ballBottom: [16, 20, 22, 26], ballSide: [22, 20, 28, 24], collarSide: [22, 24, 30, 27], flangeSide: [16, 28, 28, 29],
  rodSide: [30, 20, 32, 32],
  // The collar's underside: the middle 8 x 8 of the flange plate.
  collarBottom: [18, 2, 26, 10],
};
const MAPS = { footTop: FOOT_TOP, footBottom: FOOT_BOTTOM, headTop: HEAD_TOP, footSide: FOOT_SIDE,
  sleeveSide: SLEEVE_SIDE, sleeveTop: SLEEVE_TOP, ballBottom: BALL_BOTTOM, ballSide: BALL_SIDE,
  collarSide: COLLAR_SIDE, flangeSide: FLANGE_SIDE, rodSide: ROD_SIDE };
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
const part = (name, faces, color) => cube(name, ...box(PARTS[name]), faces, color);
// Caps that sit inside another part are left disabled (no hidden or coplanar faces).
const fixed = [
  part('foot', { ...ring('footSide'), up: A('footTop'), down: A('footBottom') }, 1),
  part('sleeve', { ...ring('sleeveSide'), up: A('sleeveTop') }, 1),
  part('ball', { ...ring('ballSide'), down: A('ballBottom') }, 3),
  part('collar', { ...ring('collarSide'), down: A('collarBottom') }, 1),
  part('flange', { ...ring('flangeSide'), up: A('headTop'), down: A('headTop') }, 1),
];
const moving = [part('rod', ring('rodSide'), 3)];
const elements = [...fixed, ...moving];
writeProject(new URL('table_holder.bbmodel', import.meta.url), {
  name: 'table_holder', elements,
  groups: [group('holder', [8, 0, 8], fixed), group('telescopic_rod', [8, 8, 8], moving)], textures,
});
console.log(`Wrote table_holder.bbmodel: ${elements.length} cubes.`);
