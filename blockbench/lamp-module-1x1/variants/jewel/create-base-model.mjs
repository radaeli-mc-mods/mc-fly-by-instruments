// Bootstrap of the lamp 1x1 shape variant `jewel` (guide §9.6): a low pilot-light jewel for shallow panels.
// 4x4x2 dark-metal housing with a brass bezel, a 2x2x2 domed glass jewel on top and the filament as a 2x2 disc
// inside the jewel (only its top face, halfway up), so glass and filament never share a plane.
// Same sprite convention as the nixie lamp: socket, glass and filament are separate textures, named like the
// default ones (LampModuleRenderer sorts quads by the sprite file name), red and amber from one map.
// Writes lamp_module_1x1_jewel.bbmodel. Refine in Blockbench afterwards; do NOT rerun over a refined source.
import { face, cube, group, writeProject, px, canvas, blit, checkMap } from '../../../_tools/bbtools.mjs';
import { ownTexture } from '../../../_tools/shape-variants.mjs';

const VARIANT = 'jewel';

// --- Socket: housing with a brass bezel lit from the north-west; the 2x2 seat shows through the jewel ---------
const SOCKET = {
  side: checkMap('socket side', ['zzyx', 'xxxw'], 4, 2),
  top: checkMap('socket top', ['6554', '5zy3', '5yx3', '4332'], 4, 4),
  bottom: checkMap('socket bottom', ['wxxw', 'xyyx', 'xyyx', 'wxxw'], 4, 4),
};
const SOCKET_UV = { side: [0, 0, 4, 2], top: [4, 0, 8, 4], bottom: [8, 0, 12, 4] };

// --- Glass: the nixie alpha ramp (guide §9.4: low and uniform; 0x80 body, 0xB0 glint on the lit north-west corner,
// 0x48 at the far top corner so the filament disc shows through); the dome reads from the shading.
const GLASS = {
  side: checkMap('glass side', ['UT', 'TS'], 2, 2),
  sideAlpha: checkMap('glass side alpha', ['hm', 'mm'], 2, 2),
  top: checkMap('glass top', ['UT', 'TR'], 2, 2),
  topAlpha: checkMap('glass top alpha', ['hm', 'ml'], 2, 2),
};
const GLASS_UV = { side: [0, 0, 2, 2], top: [2, 0, 4, 2] };
const ALPHA = { h: 0xb0, m: 0x80, l: 0x48 }; // the nixie's own three values (lamp_glass_red.png)

// --- Filament disc: dark-metal mesh when off, redstone checker when on (train signal lamp) ---------------------
const FILAMENT = { off: checkMap('filament off', ['zy', 'yx'], 2, 2), on: checkMap('filament on', ['UT', 'TU'], 2, 2) };
const FILAMENT_UV = [0, 0, 2, 2];

// Amber = the same maps with the redstone keys swapped for the light brass tones (guide §9.4).
const AMBER = { R: '5', S: '6', T: '7', U: '8' };
const tint = (map, color) => (color === 'amber' ? map.map(row => [...row].map(k => AMBER[k] ?? k).join('')) : map);

const socket = () => {
  const img = canvas(16, 16, 'w');
  for (const key of Object.keys(SOCKET)) blit(img, SOCKET[key], SOCKET_UV[key][0], SOCKET_UV[key][1]);
  return img;
};
const glass = color => {
  const img = canvas(16, 16, color === 'amber' ? '5' : 'R');
  const alpha = Array.from({ length: 16 }, () => Array(16).fill(ALPHA.m));
  for (const key of ['side', 'top']) {
    const [x0, y0] = GLASS_UV[key];
    blit(img, tint(GLASS[key], color), x0, y0);
    GLASS[`${key}Alpha`].forEach((row, y) => [...row].forEach((k, x) => { alpha[y0 + y][x0 + x] = ALPHA[k]; }));
  }
  // '#rrggbbaa' = translucent pixel; only glass may use it (guide §9.4).
  return img.map((row, y) => row.map((hex, x) => hex + alpha[y][x].toString(16).padStart(2, '0')));
};
const filament = (lit, color = 'red') => {
  const img = canvas(16, 16, lit ? (color === 'amber' ? '7' : 'T') : 'x');
  blit(img, lit ? tint(FILAMENT.on, color) : FILAMENT.off, FILAMENT_UV[0], FILAMENT_UV[1]);
  return img;
};

const textures = [
  ownTexture(VARIANT, 'lamp_socket', socket(), { particle: true }),          // 0
  ownTexture(VARIANT, 'lamp_glass_red', glass('red')),                       // 1
  ownTexture(VARIANT, 'lamp_filament_off', filament(false)),                 // 2
  ownTexture(VARIANT, 'lamp_filament_on', filament(true)),                   // 3 (state only)
  ownTexture(VARIANT, 'lamp_glass_amber', glass('amber')),                   // 4 (amber states only)
  ownTexture(VARIANT, 'lamp_filament_on_amber', filament(true, 'amber')),    // 5 (amber state only)
];
const uv = region => px(16, region);
const sides = (region, tex) => Object.fromEntries(['north', 'south', 'east', 'west'].map(s => [s, face(uv(region), tex)]));
const elements = [
  cube('socket', [6, 0, 6], [10, 2, 10],
    { ...sides(SOCKET_UV.side, 0), up: face(uv(SOCKET_UV.top), 0), down: face(uv(SOCKET_UV.bottom), 0) }, 1),
  // No down face: it would sit on the socket top, which shows through the jewel.
  cube('glass', [7, 2, 7], [9, 4, 9], { ...sides(GLASS_UV.side, 1), up: face(uv(GLASS_UV.top), 1) }, 3),
  // Only the top face: a glowing disc halfway up the jewel, clear of every glass face.
  cube('filament', [7, 2, 7], [9, 3, 9], { up: face(uv(FILAMENT_UV), 2) }, 6),
];
const groups = [group('socket', [8, 0, 8], elements.slice(0, 1)), group('jewel', [8, 2, 8], elements.slice(1), 3)];
writeProject(new URL('lamp_module_1x1_jewel.bbmodel', import.meta.url),
  { name: 'lamp_module_1x1_jewel', elements, groups, textures });
console.log(`Wrote lamp_module_1x1_jewel.bbmodel: ${elements.length} cubes, ${textures.length} textures.`);
