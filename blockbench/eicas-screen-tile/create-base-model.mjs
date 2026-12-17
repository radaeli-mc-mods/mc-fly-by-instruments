// Bootstrap of the EICAS Screen Tile (docs/eicas-plan.md §11, direction A "aro de latão contínuo", see proposals/).
// Two sources:
//   eicas_tile             the lone 1x1 tile the Modular Table draws (all mounts): one 4x4x2 cube, the top is the
//                          lens, brass band over the dark-metal base on the sides. Texture eicas_frame (32x32), the
//                          atlas the renderer also builds the fused 9-slice carcass from (frame.mjs).
//   eicas_screen_tile_item the item: lies flat like the pocket gauges (guide §9.5) but rectangular, an iron plate with a
//                          brass-rimmed screen painted with two bars and two CAS lines (red warning over amber caution),
//                          so it reads as a systems screen, not a gauge. Texture eicas_screen_tile_item (16x16).
// Refine in Blockbench afterwards; do NOT rerun over a refined source.
//   node blockbench/eicas-screen-tile/create-base-model.mjs
import { texture, face, cube, group, writeProject, px, canvas, blit, checkMap } from '../_tools/bbtools.mjs';
import { frameAtlas, tileFaces } from './frame.mjs';

// --- Tile ---------------------------------------------------------------------------------------------------------
{
  const f = tileFaces();
  const tile = cube('screen', [6, 0, 6], [10, 2, 10],
    Object.fromEntries(Object.entries(f).map(([side, uv]) => [side, face(px(32, uv), 0)])), 2);
  writeProject(new URL('eicas_tile.bbmodel', import.meta.url), {
    name: 'eicas_tile', elements: [tile], groups: [group('eicas_tile', [8, 0, 8], [tile])],
    textures: [texture('eicas_frame', 32, { source: frameAtlas(), particle: true })],
  });
  console.log('Wrote eicas_tile.bbmodel: 1 cube.');
}

// --- Item ---------------------------------------------------------------------------------------------------------
// 16x16 atlas, pixels = model units:
//   plate top (0, 0, 14, 10), industrial iron; only its 1 px border shows, so the screen top (1, 1, 12, 8) is painted
//   over the hidden inner area; the bottom reuses the plate top.
//   plate long sides (0, 10, 14, 1) lit / (0, 11, 14, 1) shade; plate ends (0, 12, 10, 1) / (0, 13, 10, 1);
//   screen sides (0, 14, 12, 1) lit / (0, 15, 12, 1) shade (the short ends use their first 8 texels).
const PLATE = [
  'vvvvvvvvvvvvvq',
  'v............o',
  'v............o',
  'v............o',
  'v............o',
  'v............o',
  'v............o',
  'v............o',
  'v............o',
  'qooooooooooooo',
];
// Screen 12 x 8: brass rim (lit north-west), lens 10 x 6 inside: two cream bars on the left (the second low, in
// caution amber), a red warning line over an amber caution line on the right, one blue glint top-left.
const SCREEN = [
  '766666666665',
  '6VQNNNNNNNN4',
  '6QMMJMTTTTM4',
  '6NMMJMMMMMM4',
  '6NJMJM7777M4',
  '6NJMJMMMMMM4',
  '6NJM8MMMMML4',
  '544444444443',
];
function itemAtlas() {
  const img = canvas(16, 16, 'p');
  blit(img, checkMap('plate', PLATE, 14, 10).map(r => r.replaceAll('.', 'p')), 0, 0);
  blit(img, checkMap('screen', SCREEN, 12, 8), 1, 1);
  blit(img, ['WWWWWWWWWWWWWW'], 0, 10); blit(img, ['oooooooooooooo'], 0, 11);
  blit(img, ['vvvvvvvvvv'], 0, 12); blit(img, ['nnnnnnnnnn'], 0, 13);
  blit(img, ['666666666666'], 0, 14); blit(img, ['444444444444'], 0, 15);
  return img;
}
{
  const f = (uv, mirrored = false) => {
    const [u0, v0, u1, v1] = uv;
    return face(px(16, mirrored ? [u1, v0, u0, v1] : uv), 0);
  };
  // Plate 14 x 1 x 10 at x 1..15, z 3..13; screen 12 x 1 x 8 at x 2..14, z 4..12 (centred, flat, face up).
  const plate = cube('plate', [1, 0, 3], [15, 1, 13], {
    up: f([0, 0, 14, 10]), down: f([0, 0, 14, 10]),
    north: f([0, 10, 14, 11], true), south: f([0, 11, 14, 12]),
    west: f([0, 12, 10, 13]), east: f([0, 13, 10, 14], true),
  }, 1);
  const screen = cube('screen', [2, 1, 4], [14, 2, 12], {
    up: f([1, 1, 13, 9]),
    north: f([0, 14, 12, 15], true), south: f([0, 15, 12, 16]),
    west: f([0, 14, 8, 15]), east: f([0, 15, 8, 16], true),
  }, 2);
  writeProject(new URL('eicas_screen_tile_item.bbmodel', import.meta.url), {
    name: 'eicas_screen_tile_item', elements: [plate, screen],
    groups: [group('eicas_screen_tile_item', [8, 0, 8], [plate, screen])],
    textures: [texture('eicas_screen_tile_item', 16, { source: itemAtlas(), particle: true })],
  });
  console.log('Wrote eicas_screen_tile_item.bbmodel: 2 cubes.');
}
