// Section banner of the creative tab (docs/visual-design-guide.md, creative tab banners): 162 x 18 (one row of 9 slots),
// 8 frames stacked vertically. Original pixel art in the guide palette (bbtools PALETTE), nothing copied from Create
// or Simulated.
//   - industrial iron frame, 2 px (dark outline + lit top / shaded bottom);
//   - a 1 px brass trim inside it, lit on top and left;
//   - dark wood boards (two planks, staggered joints, 1 px grain lines) and a darker title plate in the middle;
//   - brass rivets in the four corners.
// Animation (played while the mouse is over the banner): frame 0 is idle, frames 1-7 sweep a brass glint along the
// trim and the rivets from left to right.
//   node blockbench/creative-section-banner/create-banner.mjs
import { writeFileSync } from 'node:fs';
import { PALETTE, png } from '../_tools/bbtools.mjs';

const W = 162, H = 18, FRAMES = 8;
const root = new URL('./', import.meta.url);
const out = new URL(`../../src/main/resources/assets/aeronautics_fly_by_instruments/textures/gui/creative_section_banner.png`, root);

// Grain pattern per plank row: '.' = board colour, 'g' = grain line, ' ' = break. Repeated along x, offset per row.
const GRAIN = '..gggggg....ggg..........gggggggg...gg.......';
const PLATE = { x0: 22, x1: 139, y0: 4, y1: 13 };   // title plate (inclusive), centred on 80.5; 116 px inside fits
// the longest title ("Instrumentos de Voo", 104 px in the default font)
const RIVETS = [[4, 4], [156, 4], [4, 12], [156, 12]]; // top-left pixel of each 2 x 2 rivet

function base() {
  const k = Array.from({ length: H }, () => Array(W).fill('d'));
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const edge = Math.min(x, y, W - 1 - x, H - 1 - y);
    if (edge === 0) { k[y][x] = 'n'; continue; }                                 // outline
    if (edge === 1) { k[y][x] = (y === 1 || x === 1) ? 'q' : 'o'; continue; }    // iron: lit top / left
    if (edge === 2) { k[y][x] = (y === 2 || x === 2) ? '5' : '3'; continue; }    // brass trim
    // Boards: planks y 3..8 and 9..14, seam on y 9 (dark), joints staggered.
    if (y === 9) { k[y][x] = 'a'; continue; }
    const plank = y < 9 ? 0 : 1;
    const joint = plank === 0 ? [11, 150] : [16, 145];   // outside the title plate
    if (joint.includes(x)) { k[y][x] = 'a'; continue; }
    if (joint.includes(x - 1)) { k[y][x] = 'f'; continue; }                     // lit edge after a joint
    const g = GRAIN[(x + y * 7) % GRAIN.length];
    k[y][x] = y === 3 || y === 10 ? 'f' : g === 'g' ? 'c' : (y % 2 ? 'd' : 'e');
  }
  // Title plate: darker wood with a dark border, lit top edge.
  for (let y = PLATE.y0; y <= PLATE.y1; y++) for (let x = PLATE.x0; x <= PLATE.x1; x++) {
    const border = x === PLATE.x0 || x === PLATE.x1 || y === PLATE.y0 || y === PLATE.y1;
    k[y][x] = border ? (y === PLATE.y1 || x === PLATE.x1 ? 'c' : 'a') : 'b';
  }
  for (const [rx, ry] of RIVETS) {
    k[ry][rx] = '6'; k[ry][rx + 1] = '4'; k[ry + 1][rx] = '4'; k[ry + 1][rx + 1] = '2';
  }
  return k;
}

const BRASS_UP = { 3: '6', 5: '7', 4: '6', 6: '8', 2: '5' };
function frame(f) {
  const k = base();
  if (f === 0) return k;
  // A diagonal glint 6 px wide, moving 25 px a frame from the left end (frame 1) to the right end (frame 7).
  const centre = 6 + (f - 1) * 25;
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const d = x + (H - y) * 0.5 - centre;
    if (d < -3 || d > 3) continue;
    const key = k[y][x];
    if (key in BRASS_UP) k[y][x] = Math.abs(d) < 1.5 && (key === '5' || key === '6') ? '8' : BRASS_UP[key];
    else if (key === 'q') k[y][x] = 'W';
  }
  return k;
}

const img = [];
for (let f = 0; f < FRAMES; f++) for (const row of frame(f)) img.push(row.map(key => PALETTE[key]));
writeFileSync(out, png(img));
// Preview: frames side by side at 4x.
const S = 4, prev = [];
for (let y = 0; y < FRAMES * H * S; y++) {
  const f = Math.floor(y / (H * S)), sy = Math.floor((y % (H * S)) / S);
  prev.push(Array.from({ length: W * S }, (_, x) => img[f * H + sy][Math.floor(x / S)]));
}
writeFileSync(new URL('preview.png', root), png(prev));
console.log(`Wrote creative_section_banner.png (${W} x ${H * FRAMES}, ${FRAMES} frames) and preview.png.`);
