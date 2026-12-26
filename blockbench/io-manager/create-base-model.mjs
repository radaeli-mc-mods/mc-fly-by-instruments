// Bootstrap of the I/O Manager (v1, beta 6). Writes io_manager.bbmodel.
// One full cube in the brass tier (guide §7): Create's brass casing on top, a front with a dark screen listing ports
// (blue bullet, parchment line) over four jacks, andesite sides with vent slots and a data socket on the back.
// Authored facing NORTH; the blockstate turns it. Refine in Blockbench; do NOT rerun over a refined source.
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';

// A casing frame (guide §8.3): darkest corners, a dark outer pixel, then a bevel light on top/left.
const frame = (outer, corner, light, dark, inner) => Array.from({ length: 16 }, (_, y) =>
  Array.from({ length: 16 }, (_, x) => {
    const edgeX = x === 0 || x === 15, edgeY = y === 0 || y === 15;
    if (edgeX && edgeY) return corner;
    if (edgeX || edgeY) return outer;
    if (y === 1 || x === 1) return light;
    if (y === 14 || x === 14) return dark;
    return inner;
  }).join(''));

const front = canvas(16, 16, 'w');
blit(front, frame('3', '2', '6', '4', '5'), 0, 0);
blit(front, checkMap('screen', [
  'wwwwwwwwwwww',
  'wLLLLLLLLLLw',
  'wLYLGGGGLLLw',
  'wLLLLLLLLLLw',
  'wLYLXXXXXLLw',
  'wLLLLLLLLLLw',
  'wLYLGGGLLLLw',
  'wLLLLLLLLLLw',
  'wwwwwwwwwwww',
], 12, 9), 2, 2);
blit(front, checkMap('jacks', [
  '33.33..33.33',
  'ww.ww..ww.ww',
], 12, 2), 2, 12);

const side = canvas(16, 16, 'C');
blit(side, frame('B', 'A', 'E', 'B', 'C'), 0, 0);
blit(side, checkMap('vents', ['wwwwwwww', 'EEEEEEEE', 'CCCCCCCC', 'wwwwwwww', 'EEEEEEEE', 'CCCCCCCC', 'wwwwwwww',
  'EEEEEEEE'], 8, 8), 4, 4);
blit(side, checkMap('rivets', ['6'], 1, 1), 2, 2);
blit(side, ['6'], 13, 2);
blit(side, ['6'], 2, 13);
blit(side, ['6'], 13, 13);

const back = canvas(16, 16, 'C');
blit(back, frame('B', 'A', 'E', 'B', 'C'), 0, 0);
blit(back, checkMap('socket', ['wwww', 'wnnw', 'wnnw', 'wwww'], 4, 4), 6, 6);
for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) blit(back, ['6'], x, y);

const bottom = canvas(16, 16, 'x');
blit(bottom, frame('w', 'w', 'y', 'w', 'x'), 0, 0);
for (const [x, y] of [[3, 3], [12, 3], [3, 12], [12, 12]]) blit(bottom, ['4'], x, y);

const UV = { front: [0, 0, 16, 16], side: [16, 0, 32, 16], back: [0, 16, 16, 32], bottom: [16, 16, 32, 32] };
const atlas = canvas(32, 32, 'w');
for (const [key, image] of Object.entries({ front, side, back, bottom })) {
  image.forEach((row, y) => row.forEach((color, x) => { atlas[UV[key][1] + y][UV[key][0] + x] = color; }));
}

const textures = [
  texture('io_manager', 32, { source: atlas, particle: true }),
  // Referenced by id only; a local copy outside git lets Blockbench show it.
  texture('brass_casing', 16, { namespace: 'create',
    relativePath: '../../reference/create-textures/brass_casing.png' }),
];
const uv = region => px(32, UV[region]);
const elements = [
  cube('body', [0, 0, 0], [16, 16, 16], {
    north: face(uv('front'), 0), south: face(uv('back'), 0), east: face(uv('side'), 0), west: face(uv('side'), 0),
    up: face(px(16, [0, 0, 16, 16]), 1), down: face(uv('bottom'), 0),
  }, 1),
];
const groups = [group('io_manager', [8, 0, 8], elements)];
writeProject(new URL('io_manager.bbmodel', import.meta.url), { name: 'io_manager', elements, groups, textures });
console.log(`Wrote io_manager.bbmodel: ${elements.length} cube, ${textures.length} textures.`);
