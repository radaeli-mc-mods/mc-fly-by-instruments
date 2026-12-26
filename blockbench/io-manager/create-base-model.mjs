// Bootstrap of the I/O Manager (v2, beta 6). Writes io_manager.bbmodel.
// One full cube in a single material, andesite, with brass only as the frame of the screen that lists the ports (blue
// bullet, parchment line). Sides and back are three rows of terminals, so no face reads as the Network Bridge, whose
// sides are smooth panels; the back adds the data socket and the top is a sunken lid. Authored facing NORTH; the
// blockstate turns it. Refine in Blockbench; do NOT rerun over a refined source.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

// A casing frame (guide §8.3) over plain andesite: darkest corners, a dark outer pixel, a bevel lit on top and left.
const panel = () => Array.from({ length: 16 }, (_, y) => Array.from({ length: 16 }, (_, x) => {
  const edgeX = x === 0 || x === 15, edgeY = y === 0 || y === 15;
  if (edgeX && edgeY) return 'A';
  if (edgeX || edgeY) return 'B';
  if (y === 1 || x === 1) return y === 14 || x === 14 ? 'D' : 'F';
  if (y === 14 || x === 14) return 'B';
  return 'C';
}).join(''));

const nailed = image => {
  for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) blit(image, ['A'], x, y);
  return image;
};

const framed = () => {
  const image = canvas(16, 16, 'C');
  blit(image, panel(), 0, 0);
  return image;
};

// Front: the brass frame (12 x 11) is the only brass on the block; 8 x 7 screen inside it.
const front = framed();
blit(front, checkMap('screen frame', [
  '277777777772',
  '766666666665',
  '761111111145',
  '761LLLLLL145',
  '761LLLLLL145',
  '761LLLLLL145',
  '761LLLLLL145',
  '761LLLLLL145',
  '761LLLLLL145',
  '754444444443',
  '253333333332',
], 12, 11), 2, 2);
blit(front, checkMap('screen', [
  'wwwwwwww',
  'wYLGGGLw',
  'wLLLLLLw',
  'wYLXXXXw',
  'wLLLLLLw',
  'wYLGGLLw',
  'wwwwwwww',
], 8, 7), 4, 4);

// Sides: three rows of terminals, the I/O of the name.
const row = ['AAAAAAAAAAAA', 'FFFFFFFFFFFE', 'CwwCwwCwwCCE', 'BBBBBBBBBBBB'];
const side = framed();
blit(side, checkMap('terminal rows', [...row, ...row, ...row], 12, 12), 2, 2);

// Back: the same rows, with the data socket in a plate over the middle one.
const back = side.map(line => [...line]);
blit(back, checkMap('socket', ['FFFFFF', 'FwwwwA', 'Fw00wA', 'Fw00wA', 'FwwwwA', 'AAAAAA'], 6, 6), 5, 5);

// Top and bottom: a sunken lid.
const top = framed();
blit(top, Array.from({ length: 10 }, (_, y) => Array.from({ length: 10 }, (_, x) => (y === 0 || x === 0 ? 'A'
  : y === 9 || x === 9 ? 'F' : y === 1 || x === 1 ? 'B' : 'C')).join('')), 3, 3);
nailed(top);

const UV = { front: [0, 0, 16, 16], side: [16, 0, 32, 16], back: [0, 16, 16, 32], top: [16, 16, 32, 32] };
const atlas = canvas(32, 32, 'w');
for (const [key, image] of Object.entries({ front, side, back, top })) {
  image.forEach((line, y) => line.forEach((color, x) => { atlas[UV[key][1] + y][UV[key][0] + x] = color; }));
}

const textures = [texture('io_manager', 32, { source: atlas, particle: true })];
const uv = region => px(32, UV[region]);
const elements = [
  cube('body', [0, 0, 0], [16, 16, 16], {
    north: face(uv('front'), 0), south: face(uv('back'), 0), east: face(uv('side'), 0), west: face(uv('side'), 0),
    up: face(uv('top'), 0), down: face(uv('top'), 0),
  }, 1),
];
const groups = [group('io_manager', [8, 0, 8], elements)];
writeProject(new URL('io_manager.bbmodel', import.meta.url), { name: 'io_manager', elements, groups, textures });
console.log(`Wrote io_manager.bbmodel: ${elements.length} cube, ${textures.length} texture.`);
