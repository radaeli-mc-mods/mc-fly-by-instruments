// Bootstrap of the lamp 2x1 shape variant `annunciator` (guide §9.6): a flat "master caution" lens, no text.
// A 10x4x3 frame of four dark-metal bars with a brass rim around an 8x2 window; in the window, the filament is a
// backlight panel 1 below the flat glass lens, which sits flush with the frame top. Glass and filament only have
// their top faces (their sides would lie on the frame's inner faces), so no two faces share a plane.
// Same sprite convention as the nixie lamp (LampModuleRenderer sorts quads by the sprite file name), red and amber
// from one map. Modelled along X like the default 2x1; the renderer turns it for 1x2.
// Writes lamp_module_2x1_annunciator.bbmodel. Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../../_tools/bbtools.mjs';
import { ownTexture } from '../../../_tools/shape-variants.mjs';

const VARIANT = 'annunciator';

// --- Frame (socket sprite): rows north -> south / top -> bottom; light from the north-west -------------------
const FRAME = {
  // Outer long face of the north and south bars (10x3): brass lip on top, dark metal below.
  longSide: checkMap('frame long side', ['5444444443', 'zzzzzzzzzy', 'xxxxxxxxxw'], 10, 3),
  // Outer end face across the module (4x3, z 6..10): sliced for the north bar, the end bar and the south bar.
  endSide: checkMap('frame end side', ['5443', 'zzyy', 'xxxw'], 4, 3),
  // The frame top as one 10x4 ring; the 8x2 middle is the window (unused here, painted dark).
  top: checkMap('frame top', ['6666666665', '5wwwwwwww3', '5wwwwwwww3', '4333333332'], 10, 4),
  // Inner faces of the window, seen through the lens: dark, a shade lighter at the lip.
  innerLong: checkMap('frame inner long', ['yyyyyyyyyy', 'xxxxxxxxxx', 'wwwwwwwwww'], 10, 3),
  innerEnd: checkMap('frame inner end', ['yy', 'xx', 'ww'], 2, 3),
  bottom: checkMap('frame bottom', ['wxxxxxxxxw', 'xyyyyyyyyx', 'xyyyyyyyyx', 'wxxxxxxxxw'], 10, 4),
};
const FRAME_UV = {
  longSide: [0, 0, 10, 3], endSide: [10, 0, 14, 3], top: [0, 3, 10, 7], innerLong: [0, 7, 10, 10],
  innerEnd: [10, 3, 12, 6], bottom: [0, 10, 10, 14],
};

// --- Lens: flat, frosted (uniform alpha), a glint along the lit north edge ------------------------------------
const GLASS = {
  top: checkMap('lens', ['UUUUUUUT', 'TTTTTTTS'], 8, 2),
  topAlpha: checkMap('lens alpha', ['hhhhhhhm', 'mmmmmmmm'], 8, 2),
};
const GLASS_UV = { top: [0, 0, 8, 2] };
const ALPHA = { h: 0xb0, m: 0x80 }; // QA beta 6: the nixie's own values (guide §9.4), was 0xC0/0xA0

// --- Backlight panel: dark-metal mesh when off, redstone checker when on -------------------------------------
const FILAMENT = {
  off: checkMap('backlight off', ['zxzxzxzx', 'xzxzxzxz'], 8, 2),
  on: checkMap('backlight on', ['UTUTUTUT', 'TUTUTUTU'], 8, 2),
};
const FILAMENT_UV = [0, 0, 8, 2];

// Amber = the same maps with the redstone keys swapped for the light brass tones (guide §9.4).
const AMBER = { R: '5', S: '6', T: '7', U: '8' };
const tint = (map, color) => (color === 'amber' ? map.map(row => [...row].map(k => AMBER[k] ?? k).join('')) : map);

const frame = () => {
  const img = canvas(16, 16, 'w');
  for (const key of Object.keys(FRAME)) blit(img, FRAME[key], FRAME_UV[key][0], FRAME_UV[key][1]);
  return img;
};
const glass = color => {
  const img = canvas(16, 16, color === 'amber' ? '5' : 'R');
  const alpha = Array.from({ length: 16 }, () => Array(16).fill(ALPHA.m));
  blit(img, tint(GLASS.top, color), GLASS_UV.top[0], GLASS_UV.top[1]);
  GLASS.topAlpha.forEach((row, y) => [...row].forEach((k, x) => { alpha[GLASS_UV.top[1] + y][GLASS_UV.top[0] + x] = ALPHA[k]; }));
  // '#rrggbbaa' = translucent pixel; only glass may use it (guide §9.4).
  return img.map((row, y) => row.map((hex, x) => hex + alpha[y][x].toString(16).padStart(2, '0')));
};
const filament = (lit, color = 'red') => {
  const img = canvas(16, 16, lit ? (color === 'amber' ? '7' : 'T') : 'x');
  blit(img, lit ? tint(FILAMENT.on, color) : FILAMENT.off, FILAMENT_UV[0], FILAMENT_UV[1]);
  return img;
};

const textures = [
  ownTexture(VARIANT, 'lamp_socket', frame(), { particle: true }),           // 0
  ownTexture(VARIANT, 'lamp_glass_red', glass('red')),                       // 1
  ownTexture(VARIANT, 'lamp_filament_off', filament(false)),                 // 2
  ownTexture(VARIANT, 'lamp_filament_on', filament(true)),                   // 3 (state only)
  ownTexture(VARIANT, 'lamp_glass_amber', glass('amber')),                   // 4 (amber states only)
  ownTexture(VARIANT, 'lamp_filament_on_amber', filament(true, 'amber')),    // 5 (amber state only)
];
const uv = (region, du = 0, w = null) => px(16, w === null ? region : [region[0] + du, region[1], region[0] + du + w, region[3]]);
const F = FRAME_UV;
const elements = [
  // Long bars, full length; the end bars sit between them.
  cube('frame_north', [3, 0, 6], [13, 3, 7], {
    north: face(uv(F.longSide), 0), south: face(uv(F.innerLong), 0),
    west: face(uv(F.endSide, 0, 1), 0), east: face(uv(F.endSide, 3, 1), 0),
    up: face(px(16, [0, 3, 10, 4]), 0), down: face(px(16, [0, 10, 10, 11]), 0),
  }, 1),
  cube('frame_south', [3, 0, 9], [13, 3, 10], {
    south: face(uv(F.longSide), 0), north: face(uv(F.innerLong), 0),
    west: face(uv(F.endSide, 3, 1), 0), east: face(uv(F.endSide, 0, 1), 0),
    up: face(px(16, [0, 6, 10, 7]), 0), down: face(px(16, [0, 13, 10, 14]), 0),
  }, 1),
  cube('frame_west', [3, 0, 7], [4, 3, 9], {
    west: face(uv(F.endSide, 1, 2), 0), east: face(uv(F.innerEnd), 0),
    up: face(px(16, [0, 4, 1, 6]), 0), down: face(px(16, [0, 11, 1, 13]), 0),
  }, 1),
  cube('frame_east', [12, 0, 7], [13, 3, 9], {
    east: face(uv(F.endSide, 1, 2), 0), west: face(uv(F.innerEnd), 0),
    up: face(px(16, [9, 4, 10, 6]), 0), down: face(px(16, [9, 11, 10, 13]), 0),
  }, 1),
  // Backlight panel: top face 1 below the lens; its bottom closes the module on the table.
  cube('filament', [4, 0, 7], [12, 2, 9], { up: face(px(16, FILAMENT_UV), 2), down: face(px(16, [1, 11, 9, 13]), 0) }, 6),
  // Flat lens flush with the frame top.
  cube('glass', [4, 2, 7], [12, 3, 9], { up: face(px(16, GLASS_UV.top), 1) }, 3),
];
const groups = [group('frame', [8, 0, 8], elements.slice(0, 4)), group('lens', [8, 2, 8], elements.slice(4), 3)];
writeProject(new URL('lamp_module_2x1_annunciator.bbmodel', import.meta.url),
  { name: 'lamp_module_2x1_annunciator', elements, groups, textures });
console.log(`Wrote lamp_module_2x1_annunciator.bbmodel: ${elements.length} cubes, ${textures.length} textures.`);
