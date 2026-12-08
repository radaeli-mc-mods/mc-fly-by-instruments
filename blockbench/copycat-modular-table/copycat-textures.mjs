// Pixel maps of the empty Copycat Modular Table (v0.5.0-beta.6). Our own in-palette take on Create's copycat base
// (create:block/copycat_base: grey frame with an X), in the andesite ramp, opaque: an empty copycat reads as "apply
// a material here", and the table must not be see-through under its modules.
// The partition contract (README.md) splits the front face into a 12 x 12 centre, four 2 px edge strips and four
// 2 x 2 corners, consistent with the 2 px rim of the base table's compact CTM layout. So that empty parts join
// seamlessly:
//   - the filler (X lattice) is a function of the pixel only, period 16, like the base table's wood;
//   - the rim strips have no end caps (each rim row/column is one colour along its length);
//   - the corners are 2 x 2 brackets ("cantoneiras", guide §3) that read well whether their edges are joined or not.
import { canvas, blit, checkMap } from '../_tools/bbtools.mjs';

// X lattice: light diagonals (E) with a lit (D) and a shaded (B) neighbour, on mid andesite (C).
// Diagonals x = y and x + y = 15 (mod 16): an X per block that becomes a diamond lattice across joined tables.
export const filler = (x, y) => {
  const d = (((x - y) % 16) + 16) % 16, s = (x + y) % 16;
  if (d === 0 || s === 15) return 'E';
  if (d === 15 || s === 0) return 'B';
  if (d === 1 || s === 14) return 'D';
  return 'C';
};

const BRACKET = { nw: ['FD', 'DB'], ne: ['FD', 'DB'], sw: ['FD', 'DB'], se: ['FD', 'DB'] };
// Rim: a raised 1 px lip (lit D on the top/left strips, shaded B on the bottom/right ones) and a dark groove (A)
// that sets the filler apart; the brackets are lighter 2 x 2 plates.
function rim(x, y) {
  const cx = x < 2 ? x : x > 13 ? x - 14 : -1, cy = y < 2 ? y : y > 13 ? y - 14 : -1;
  if (cx >= 0 && cy >= 0) return BRACKET[(y < 2 ? 'n' : 's') + (x < 2 ? 'w' : 'e')][cy][cx];
  if (y === 0 || x === 0) return 'D';
  if (y === 15 || x === 15) return 'B';
  if (y === 1 || x === 1 || y === 14 || x === 14) return 'A';
  return null;
}

const map = pick => Array.from({ length: 16 }, (_, y) => Array.from({ length: 16 }, (_, x) => pick(x, y)).join(''));
/** Front face of the empty table (item look and static model): rim + filler. */
export const FRONT = checkMap('copycat front', map((x, y) => rim(x, y) ?? filler(x, y)), 16, 16);
/** Empty top part (fallback for TOP regions joined past the rim, and the static bottom): the filler alone. */
export const TOP = checkMap('copycat top', map(filler), 16, 16);
/** Side band, repeated every 4 rows; the static model uses rows 12-15 (default UV of a y 0..4 element). */
const BAND = ['EEEEEEEEEEEEEEEE', 'CCCFCCCCCCCFCCCC', 'CCCCCCCCCCCCCCCC', 'AAAAAAAAAAAAAAAA'];
export const SIDE = checkMap('copycat side', [0, 1, 2, 3].flatMap(() => BAND), 16, 16);

export const image = m => { const img = canvas(16, 16, 'C'); blit(img, m, 0, 0); return img; };
